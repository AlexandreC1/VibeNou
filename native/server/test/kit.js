import { createServer } from 'node:http'
import pg from 'pg'
import { WebSocket } from 'ws'
import { build } from '../src/app.js'
import { bucket } from '../src/bucket.js'
import { connect } from '../src/db.js'
import { prepareGarage } from '../src/garage.js'
import { migrate } from '../src/migrate.js'
import { push } from '../src/push.js'
import { review } from '../src/review.js'
import { keeper } from '../src/words.js'
import { worker } from '../src/worker.js'

const env = process.env
const KEY = 'test-key'
export const wait = (time) => new Promise((go) => setTimeout(go, time))
export const until = async (work, time = 4000) => {
  const end = Date.now() + time
  for (;;) {
    const got = await work()
    if (got) return got
    if (Date.now() > end) throw new Error('waited too long')
    await wait(25)
  }
}

export async function world() {
  const name = `test_${process.pid}`
  const boss = new pg.Client({ connectionString: env.OWNER_URL })
  await boss.connect()
  await boss.query(`drop database if exists ${name} with (force)`)
  await boss.query(`create database ${name}`)
  const at = (role) => {
    const url = new URL(env.OWNER_URL)
    url.pathname = `/${name}`
    if (role) { url.username = role; url.password = 'pass' }
    return url.toString()
  }
  await migrate(at(), { vibenou_api: 'pass', vibenou_desk: 'pass', vibenou_review: 'pass' })
  if (env.GARAGE_ADMIN) {
    await prepareGarage({ admin: env.GARAGE_ADMIN, token: env.GARAGE_TOKEN, name: 'vibenou-photos', key: env.BUCKET_KEY, secret: env.BUCKET_SECRET, room: 1e9 })
  }
  const photos = bucket({ inside: env.BUCKET_URL, outside: env.BUCKET_URL, name: 'vibenou-photos', region: env.BUCKET_REGION, key: env.BUCKET_KEY, secret: env.BUCKET_SECRET })

  const copies = []
  for (let n = 0; n < 2; n++) {
    const db = connect(at('vibenou_api'), 5)
    const app = build({ db, key: KEY, bucket: photos, database: at('vibenou_api') })
    await app.listen({ port: 0, host: '127.0.0.1' })
    copies.push({ db, app, url: `http://127.0.0.1:${app.server.address().port}` })
  }

  const desks = connect(at('vibenou_review'), 3)
  const troubles = []
  const page = review({ db: desks, key: KEY, bucket: photos, site: 'http://review.test', photos: env.BUCKET_URL, note: (one) => troubles.push(one) })
  await page.listen({ port: 0, host: '127.0.0.1' })

  const letters = []
  const knocks = []
  const dead = new Set()
  const google = createServer((request, response) => {
    let body = ''
    request.on('data', (part) => { body += part })
    request.on('end', () => {
      const { message } = JSON.parse(body)
      if (dead.has(message.token)) {
        response.writeHead(404).end('{"error":{"details":[{"errorCode":"UNREGISTERED"}]}}')
      } else {
        knocks.push(message)
        response.end('{"name":"ok"}')
      }
    })
  })
  await new Promise((go) => google.listen(0, '127.0.0.1', go))
  const safe = keeper(KEY)
  const desk = connect(at('vibenou_desk'), 3)
  const hands = worker({
    db: desk, bucket: photos, push: push({ url: `http://127.0.0.1:${google.address().port}` }), note: (one) => troubles.push(one),
    mail: async (one) => { letters.push({ ...one, code: safe.open(one.code) }) },
  })
  const owner = new pg.Pool({ connectionString: at(), max: 3 })
  owner.on('error', () => {})

  const ask = async (method, path, { body, token, copy = 0, raw, ip = '10.0.0.1' } = {}) => {
    const answer = await fetch(copies[copy].url + (path.startsWith('/health') || path.startsWith('/ready') ? path : `/v1${path}`), {
      method,
      headers: { 'x-forwarded-for': ip, ...(token && { authorization: `Bearer ${token}` }), ...(raw ? { 'content-type': 'application/octet-stream' } : body && { 'content-type': 'application/json' }) },
      body: raw ?? (body && JSON.stringify(body)),
    })
    const text = await answer.text()
    return { status: answer.status, said: text && JSON.parse(text) }
  }

  let made = 0
  async function member(more = {}) {
    const n = ++made
    const email = more.email ?? `member${n}@example.com`
    const { said } = await ask('POST', '/auth/join', { ip: `10.1.0.${n}`, body: { email, password: 'a good password' } })
    if (more.confirmed !== false) await owner.query('update app.members set confirmed_at = now() where id = $1', [said.id])
    const me = (method, path, given = {}) => ask(method, path, { token: said.token, ...given })
    const born = more.born ?? '1995-03-02'
    if (more.profile !== false) {
      await me('PUT', '/me/profile', {
        body: { name: more.name ?? `Name${n}`, born, from: 'Jakmèl', livesIn: 'Petyonvil', gender: more.gender ?? 'female', seeking: more.seeking ?? null, photoHidden: more.photoHidden ?? true, interests: ['mizik'], moments: more.moments ?? [] },
      })
    }
    return { id: said.id, email, token: said.token, me, password: 'a good password' }
  }

  const meet = (...pairs) => Promise.all(pairs.map(([one, two]) =>
    owner.query("insert into app.met (member_id, other_id, day, place) values ($1, $2, '2026-01-01', 1) on conflict do nothing", [one.id, two.id])))

  const listen = (one, copy = 0) => new Promise((go, no) => {
    const socket = new WebSocket(`${copies[copy].url.replace('http', 'ws')}/v1/live`, { headers: { authorization: `Bearer ${one.token}` } })
    const heard = []
    socket.on('error', no)
    socket.on('close', (code) => heard.push({ closed: code }))
    socket.on('message', (data) => {
      const said = JSON.parse(data)
      if (said.open) go({ heard, close: () => socket.close() })
      else heard.push(said)
    })
  })

  return {
    ask, member, meet, listen, owner, letters, knocks, dead, troubles, copies, photos, desks, ownerUrl: at(), reviewUrl: `http://127.0.0.1:${page.server.address().port}`,
    work: async () => { while (await hands.round()) await wait(1) },
    async close() {
      for (const { app, db } of copies) { await app.close(); await db.close() }
      await page.close()
      await desks.close()
      await desk.close()
      await owner.end()
      google.close()
      await boss.query(`drop database ${name} with (force)`)
      await boss.end()
    },
  }
}

export const webp = (size) => {
  const bytes = Buffer.alloc(size, 7)
  bytes.write('RIFF', 0, 'latin1')
  bytes.write('WEBP', 8, 'latin1')
  return bytes
}
