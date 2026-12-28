import { readFileSync } from 'node:fs'
import Fastify from 'fastify'
import { broken, list, log, none, report, signIn, sure } from './review/page.js'
import { answer } from './step.js'
import { hashed, keeper, opens, token } from './words.js'

const PAGE = 50
const LOG = 100
const file = (name) => readFileSync(new URL(`./review/${name}`, import.meta.url))
const FILES = { '/style.css': ['text/css; charset=utf-8', file('style.css')], '/medium.ttf': ['font/ttf', file('medium.ttf')], '/bold.ttf': ['font/ttf', file('bold.ttf')] }
const ID = '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
const one = { schema: { params: { type: 'object', properties: { id: { type: 'string', pattern: ID } } } } }

export function review({ db, key, bucket, site, photos, note = () => {} }) {
  const app = Fastify({ trustProxy: ['loopback', 'uniquelocal'], bodyLimit: 16 * 1024, requestTimeout: 30_000 })
  const safe = keeper(key)
  const secure = new URL(site).protocol === 'https:'
  const cookie = secure ? '__Host-desk' : 'desk'
  const bake = (word, life) => `${cookie}=${word}; Path=/; HttpOnly; SameSite=Strict; Max-Age=${life}${secure ? '; Secure' : ''}`
  const policy = `default-src 'none'; style-src 'self'; font-src 'self'; img-src ${new URL(photos).origin}; form-action 'self'; base-uri 'none'; frame-ancestors 'none'`

  app.addContentTypeParser('application/x-www-form-urlencoded', { parseAs: 'string' }, (request, body, done) => done(null, Object.fromEntries(new URLSearchParams(body))))
  app.decorateRequest('desk', null)

  app.addHook('onRequest', async (request, reply) => {
    reply.headers({
      'content-security-policy': policy, 'x-content-type-options': 'nosniff', 'referrer-policy': 'no-referrer', 'cache-control': 'no-store',
      'x-robots-tag': 'noindex', 'cross-origin-opener-policy': 'same-origin', 'permissions-policy': 'camera=(), microphone=(), geolocation=()',
    })
    if (request.method === 'POST' && request.headers.origin !== new URL(site).origin) return reply.code(403).type('text/plain').send('no')
    const word = new RegExp(`(?:^|;\\s*)${cookie}=([\\w-]{43})(?:;|$)`).exec(request.headers.cookie ?? '')?.[1]
    request.desk = word && hashed(word)
  })

  const show = (reply, page, code = 200) => reply.code(code).type('text/html; charset=utf-8').send(page)
  const away = (reply, to) => reply.code(303).header('location', to).send()
  const inside = (work) => async (request, reply) => {
    if (!request.desk) return away(reply, '/sign-in')
    const [me] = await db.ask('select * from app.staff_of($1)', [request.desk])
    return work(request, reply, me)
  }
  const pageOf = (request) => Math.min(Math.max(Math.trunc(Number(request.query.page)) || 0, 0), 10_000)
  const said = (request) => String(request.body?.note ?? '').trim().slice(0, 1000)
  const markOf = async (request) => {
    const [{ email }] = await db.ask('select app.review_email($1, $2) as email', [request.desk, request.params.id])
    return safe.mark(`barred:${email}`)
  }

  app.setErrorHandler((error, request, reply) => {
    if (error.code === 'VN401') return away(reply.header('set-cookie', bake('', 0)), '/sign-in')
    if (error.code === 'VN404' || error.validation) return show(reply, none(true), 404)
    if (error.code === 'VN409') return away(reply, `/report/${request.params.id}`)
    if (error.statusCode < 500) return reply.code(error.statusCode).type('text/plain').send('no')
    note(error)
    return show(reply, broken(), 500)
  })
  app.setNotFoundHandler((request, reply) => show(reply, none(!!request.desk), 404))

  for (const [path, [type, data]] of Object.entries(FILES)) {
    app.get(path, (request, reply) => reply.type(type).header('cache-control', 'public, max-age=86400').send(data))
  }
  app.get('/health', async () => { await db.ask('select 1'); return { ok: true } })

  app.get('/sign-in', (request, reply) => show(reply, signIn()))

  app.post('/sign-in', async (request, reply) => {
    const email = String(request.body?.email ?? '').trim().toLowerCase().slice(0, 254)
    const allowed = async (key, most) => (await db.ask("select app.count($1, '15 minutes', $2) as yes", [key, most]))[0].yes
    if (!await allowed(`desk:${request.ip}`, 20) || !await allowed(`desk:${email}`, 10)) return show(reply, signIn('Too many tries. Wait 15 minutes, then try again.', email), 429)
    const [who] = await db.ask('select * from app.staff_enter($1)', [email])
    const right = await opens(String(request.body?.password ?? '').slice(0, 200), who?.password)
    let done = false
    if (right) {
      const now = { secret: safe.open(who.secret), codes: who.codes, used: Number(who.used), wrong: who.wrong, turns: who.turns, until: Number(who.until_ms) }
      const { reply: result, change } = answer(who.id, now, request.body.code, Date.now())
      const next = { ...now, ...change }
      const [{ kept }] = change ? await db.ask('select app.staff_tried($1, $2, $3, $4, $5, $6, $7, $8, $9, $10) as kept',
        [who.id, who.codes, who.used, who.wrong, who.turns, next.codes, next.used, next.wrong, next.turns, next.until]) : [{ kept: false }]
      done = !!result.done && kept
    }
    if (!done) {
      await db.ask('select app.staff_wrong($1)', [email])
      return show(reply, signIn('The email, password or code is not right.', email), 401)
    }
    const word = token()
    await db.ask('select app.staff_open($1, $2)', [who.id, hashed(word)])
    return away(reply.header('set-cookie', bake(word, 12 * 3600)), '/')
  })

  app.post('/sign-out', async (request, reply) => {
    if (request.desk) await db.ask('select app.staff_close($1)', [request.desk])
    return away(reply.header('set-cookie', bake('', 0)), '/sign-in')
  })

  app.get('/', inside(async (request, reply, me) => {
    const done = request.query.done === '1'
    const page = pageOf(request)
    return show(reply, list(me, await db.ask('select * from app.review_list($1, $2, $3)', [request.desk, done, page * PAGE]), done, page, PAGE))
  }))

  app.get('/log', inside(async (request, reply, me) => {
    const page = pageOf(request)
    return show(reply, log(me, await db.ask('select * from app.review_log($1, $2)', [request.desk, page * LOG]), page, LOG))
  }))

  const read = async (request) => (await db.ask('select app.review_open($1, $2) as one', [request.desk, request.params.id]))[0].one

  app.get('/report/:id', one, inside(async (request, reply, me) => {
    const found = await read(request)
    if (!found) return show(reply, none(me), 404)
    return show(reply, report(me, found, found.about.photo && bucket.link(`${found.about.photo}/card`, 300)))
  }))

  app.post('/report/:id/close', one, inside(async (request, reply, me) => {
    const hold = request.body?.do === 'hold'
    if (!hold && request.body?.do !== 'nothing') return away(reply, `/report/${request.params.id}`)
    if (hold && request.body.sure !== 'yes') {
      const found = await read(request)
      return found ? show(reply, sure(me, found, said(request))) : show(reply, none(me), 404)
    }
    await db.ask('select app.review_close($1, $2, $3, $4, $5)', [request.desk, request.params.id, hold, said(request), await markOf(request)])
    return away(reply, '/')
  }))

  app.post('/report/:id/free', one, inside(async (request, reply) => {
    await db.ask('select app.review_free($1, $2, $3, $4)', [request.desk, request.params.id, said(request), await markOf(request)])
    return away(reply, `/report/${request.params.id}`)
  }))

  return app
}
