import { statfs } from 'node:fs/promises'
import pg from 'pg'
import { backups } from './backup.js'
import { backupSettings } from './settings.js'

const env = process.env
const MINUTE = 60_000
const HOUR = 60 * MINUTE
const LIMIT = Number(env.DISK_LIMIT ?? 80)
const kept = env.BACKUP_URL ? backups(backupSettings()) : null
const db = new pg.Pool({ connectionString: env.OWNER_URL, max: 2 })
db.on('error', () => {})
const say = (level, data) => console.log(JSON.stringify({ level, time: Date.now(), ...data }))

async function warn(what, words, every = '12 hours') {
  say(50, { msg: what, words })
  await db.query('select app.warn($1, $2, $3::interval)', [what, words, every]).catch((error) => say(50, { msg: 'warning not kept', message: error.message }))
}

async function note(kind, ok, data) {
  await db.query('insert into app.checks (kind, ok, data) values ($1, $2, $3)', [kind, ok, data])
  say(ok ? 30 : 50, { msg: kind, ...data })
}

const last = async (kind) => {
  const { rows: [one] } = await db.query('select extract(epoch from max(at)) * 1000 as at from app.checks where kind = $1 and ok', [kind])
  return Number(one.at ?? 0)
}

async function disk() {
  const { blocks, bavail, bsize } = await statfs(env.DISK ?? '/spool')
  const used = Math.round((1 - bavail / blocks) * 100)
  if (used >= LIMIT) await warn('disk', `The server's disk is ${used} percent full, with ${(bavail * bsize / 1e9).toFixed(1)} GB left.`)
}

async function turn() {
  await disk()
  if (!kept) return warn('backup', 'No place for backups is set, so nothing is being copied off the server.', '7 days')
  try {
    await kept.shipLogs()
  } catch (error) {
    await warn('backup logs', `The latest changes could not be copied off the server: ${error.message}. ${Math.round(await kept.waiting() / 1e6)} MB are waiting.`, '3 hours')
    return
  }
  const hour = Number(new Intl.DateTimeFormat('en', { hour: 'numeric', hourCycle: 'h23', timeZone: 'America/Port-au-Prince' }).format(new Date()))
  const full = await last('backup')
  if (!full || (hour === 3 && Date.now() - full > 20 * HOUR) || Date.now() - full > 30 * HOUR) {
    try {
      const start = Date.now()
      const done = await kept.full()
      await kept.shipLogs()
      const dropped = await kept.prune()
      await note('backup', true, { ...done, took: Date.now() - start, dropped })
    } catch (error) {
      await note('backup', false, { message: error.message })
      await warn('backup', `The nightly backup failed: ${error.message}`, '6 hours')
    }
  }
  const proved = await last('restore')
  if (env.PROVE !== 'off' && (await last('backup')) && Date.now() - proved > 7 * 24 * HOUR && (hour === 4 || !proved)) {
    try {
      const got = await kept.prove(env.PROVE_PLACE ?? '/prove/data')
      const { rows: [now] } = await db.query('select count(*)::int as members from app.members')
      const ok = got.members >= now.members * 0.9
      await note('restore', ok, got)
      if (!ok) await warn('restore', `The restored copy holds ${got.members} members and the live database ${now.members}.`)
    } catch (error) {
      await note('restore', false, { message: error.message })
      await warn('restore', `The backup could not be restored: ${error.message.slice(0, 300)}`)
    }
  }
}

let running = true
for (const signal of ['SIGTERM', 'SIGINT']) process.on(signal, () => { running = false; setTimeout(() => process.exit(0), 5000).unref() })
if (process.argv[2] === 'once') {
  await turn()
  await db.end()
} else {
  while (running) {
    try {
      await turn()
      if (env.BEAT_URL) await fetch(env.BEAT_URL, { signal: AbortSignal.timeout(10_000) }).catch(() => {})
    } catch (error) {
      say(50, { msg: 'guard', message: error.message })
    }
    for (let n = 0; n < 60 && running; n++) await new Promise((go) => setTimeout(go, 1000))
  }
  await db.end()
}
