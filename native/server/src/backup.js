import { spawn } from 'node:child_process'
import { createCipheriv, createDecipheriv, createHash, randomBytes } from 'node:crypto'
import { chmod, mkdir, readdir, readFile, rename, rm, stat, writeFile } from 'node:fs/promises'
import { gunzipSync, gzipSync } from 'node:zlib'

const PART = 32 * 1024 * 1024

export const run = (command, args, { input, env } = {}) => new Promise((done, fail) => {
  const child = spawn(command, args, { env: { ...process.env, ...env }, stdio: [input ? 'pipe' : 'ignore', 'pipe', 'pipe'] })
  let said = ''
  let trouble = ''
  child.stdout.on('data', (data) => { said += data })
  child.stderr.on('data', (data) => { trouble = (trouble + data).slice(-2000) })
  child.on('error', fail)
  child.on('close', (code) => (code ? fail(new Error(`${command} ${code}: ${trouble}`)) : done(said)))
  if (input) input(child.stdin).catch(fail)
})

export function safe(secret) {
  const key = createHash('sha256').update(`backup:${secret}`).digest()
  return {
    lock(data, name) {
      const nonce = randomBytes(12)
      const cipher = createCipheriv('aes-256-gcm', key, nonce).setAAD(Buffer.from(name))
      return Buffer.concat([nonce, cipher.update(data), cipher.final(), cipher.getAuthTag()])
    },
    open(data, name) {
      const cipher = createDecipheriv('aes-256-gcm', key, data.subarray(0, 12)).setAAD(Buffer.from(name)).setAuthTag(data.subarray(-16))
      return Buffer.concat([cipher.update(data.subarray(12, -16)), cipher.final()])
    },
  }
}

export function backups({ store, secret, url, spool, days = 14 }) {
  const box = safe(secret)
  const put = (name, data) => store.put(name, box.lock(data, name), 'application/octet-stream')
  const get = async (name) => box.open(await store.get(name), name)

  async function shipLogs() {
    const names = (await readdir(spool)).filter((name) => /^[0-9A-F]{24}$|^[0-9A-F]{8}\.history$|\.backup$/.test(name)).sort()
    for (const name of names) {
      await put(`logs/${name}`, gzipSync(await readFile(`${spool}/${name}`), { level: 6 }))
      await rm(`${spool}/${name}`)
    }
    return names.length
  }

  async function full() {
    const stamp = new Date().toISOString().replace(/[:.]/g, '-')
    const from = (await run('psql', [url, '-Atqc', 'select pg_walfile_name(redo_lsn) from pg_control_checkpoint()'])).trim()
    const child = spawn('pg_basebackup', ['-d', url, '-D', '-', '-Ft', '-z', '-X', 'fetch', '-c', 'fast'], { stdio: ['ignore', 'pipe', 'pipe'] })
    let trouble = ''
    child.stderr.on('data', (data) => { trouble = (trouble + data).slice(-2000) })
    const closed = new Promise((done, fail) => { child.on('error', fail); child.on('close', done) })
    let held = []
    let size = 0
    let parts = 0
    let bytes = 0
    const flush = async () => {
      const data = Buffer.concat(held)
      held = []
      size = 0
      if (!data.length) return
      await put(`full/${stamp}/${String(parts++).padStart(5, '0')}`, data)
      bytes += data.length
    }
    for await (const data of child.stdout) {
      held.push(data)
      size += data.length
      if (size >= PART) await flush()
    }
    await flush()
    if (await closed) throw new Error(`pg_basebackup: ${trouble}`)
    await put(`full/${stamp}/done`, Buffer.from(JSON.stringify({ parts, bytes, from })))
    return { stamp, parts, bytes }
  }

  async function kept() {
    const all = await store.list('full/')
    return all.filter((one) => one.name.endsWith('/done')).map((one) => one.name.split('/')[1]).sort()
  }

  async function prune(now = Date.now()) {
    const whole = await kept()
    const time = (stamp) => Date.parse(stamp.replace(/T(\d\d)-(\d\d)-(\d\d)-(\d+)Z/, 'T$1:$2:$3.$4Z'))
    const old = new Set(whole.slice(0, -2).filter((stamp) => now - time(stamp) > days * 86_400_000))
    const first = whole.find((stamp) => !old.has(stamp))
    const all = await store.list('full/')
    const unfinished = (stamp) => !whole.includes(stamp) && now - time(stamp) > 86_400_000
    const names = all.map((one) => one.name).filter((name) => old.has(name.split('/')[1]) || unfinished(name.split('/')[1]))
    if (first) {
      const { from } = JSON.parse(await get(`full/${first}/done`))
      names.push(...(await store.list('logs/')).map((one) => one.name).filter((name) => /^[0-9A-F]{24}/.test(name.slice(5)) && name.slice(5, 29) < from))
    }
    for (const name of names) await store.drop(name)
    return names.length
  }

  async function restore(place, { until } = {}) {
    const stamp = (await kept()).at(-1)
    if (!stamp) throw new Error('there is no finished backup')
    const { parts } = JSON.parse(await get(`full/${stamp}/done`))
    await rm(place, { recursive: true, force: true })
    await mkdir(place, { recursive: true, mode: 0o700 })
    await run('tar', ['-xzf', '-', '-C', place], {
      input: async (pipe) => {
        for (let n = 0; n < parts; n++) {
          const data = await get(`full/${stamp}/${String(n).padStart(5, '0')}`)
          if (!pipe.write(data)) await new Promise((go) => pipe.once('drain', go))
        }
        pipe.end()
      },
    })
    await writeFile(`${place}/recovery.signal`, '')
    await writeFile(`${place}/postgresql.auto.conf`, [
      `restore_command = 'node ${new URL('./fetch-log.js', import.meta.url).pathname} %f %p'`, "recovery_target_timeline = 'latest'",
      ...(until ? [`recovery_target_time = '${until}'`, "recovery_target_action = 'promote'"] : []), "archive_mode = 'off'", '',
    ].join('\n'))
    await chmod(place, 0o700)
    return stamp
  }

  async function log(name, path) {
    const data = gunzipSync(await get(`logs/${name}`))
    await writeFile(`${path}.part`, data)
    await rename(`${path}.part`, path)
  }

  async function open(place, work) {
    const set = `-c listen_addresses='' -c unix_socket_directories=${place} -c port=5999 -c shared_buffers=128MB -c hot_standby=off`
    const ask = async (sql) => (await run('psql', ['-h', place, '-p', '5999', '-U', 'postgres', '-d', 'vibenou', '-Atqc', sql])).trim()
    try {
      await run('pg_ctl', ['-D', place, '-W', '-o', set, '-l', `${place}/log`, 'start'])
      for (let quiet = 0; quiet < 20;) {
        await new Promise((go) => setTimeout(go, 500))
        if (await ask('select 1').catch(() => '') === '1') return await work(ask)
        quiet = await run('pg_ctl', ['-D', place, 'status']).then(() => 0, () => quiet + 1)
      }
      throw new Error('the restored database did not start')
    } catch (error) {
      error.message += `\n${await readFile(`${place}/log`, 'utf8').then((text) => text.slice(-1500), () => '')}`
      throw error
    } finally {
      await run('pg_ctl', ['-D', place, '-m', 'immediate', 'stop']).catch(() => {})
      await rm(place, { recursive: true, force: true })
    }
  }

  async function prove(place, when) {
    const start = Date.now()
    const stamp = await restore(place, when)
    const fetched = Date.now() - start
    return open(place, async (ask) => {
      const [members, chats, messages, newest] = (await ask('select (select count(*) from app.members), (select count(*) from app.rooms), (select count(*) from app.messages), (select extract(epoch from max(last_at)) from app.rooms)')).split('|')
      return { stamp, members: Number(members), chats: Number(chats), messages: Number(messages), newest: Number(newest) * 1000, fetched, ready: Date.now() - start }
    })
  }

  const waiting = async () => {
    const names = await readdir(spool)
    const sizes = await Promise.all(names.map((name) => stat(`${spool}/${name}`).then((one) => one.size, () => 0)))
    return sizes.reduce((sum, one) => sum + one, 0)
  }

  return { shipLogs, full, prune, restore, prove, log, kept, waiting }
}
