import Fastify from 'fastify'
import { accounts } from './accounts.js'
import { chats } from './chats.js'
import { No, refusal } from './errors.js'
import { live } from './live.js'
import { profiles } from './profiles.js'
import { hashed } from './words.js'

const OPEN = new Set(['/v1/auth/join', '/v1/auth/sign-in', '/v1/auth/forgot', '/v1/auth/reset', '/health', '/ready'])

export function build({ db, key, bucket, database, logger = false }) {
  const app = Fastify({
    logger: logger && {
      level: 'info',
      serializers: { req: (request) => ({ method: request.method, route: request.routeOptions?.url }), res: (reply) => ({ status: reply.statusCode }) },
    },
    trustProxy: ['loopback', 'uniquelocal'], bodyLimit: 32 * 1024, requestTimeout: 30_000, keepAliveTimeout: 65_000,
  })
  app.addContentTypeParser('application/octet-stream', { parseAs: 'buffer' }, (request, body, done) => done(null, body))
  app.addContentTypeParser('application/json', { parseAs: 'string' }, (request, body, done) => {
    if (body === '') return done(null, undefined)
    try { done(null, JSON.parse(body)) } catch { done(new No(400, 'json')) }
  })

  async function whose(header) {
    const word = /^Bearer ([\w-]{43})$/.exec(header ?? '')?.[1]
    if (!word) return null
    const hash = hashed(word)
    const [me] = await db.ask('select * from app.whose($1)', [hash])
    if (!me) return null
    if (Date.now() - Date.parse(me.seen_at) > 3_600_000) {
      await db.as(me.id, async (ask) => {
        await ask('update app.sessions set seen_at = now() where token = $1', [hash])
        await ask('update app.members set active_at = now() where id = $1', [me.id])
      })
    }
    return { ...me, hash }
  }

  async function limit(key, span, most) {
    const [{ count }] = await db.ask('select app.count($1, $2::interval, $3)', [key, span, most])
    if (!count) throw new No(429, 'slow')
  }

  app.decorateRequest('me', null)
  app.addHook('onRequest', async (request) => {
    if (OPEN.has(request.routeOptions.url)) return
    const me = await whose(request.headers.authorization)
    if (!me) throw new No(401, 'out')
    if (!me.passed && !request.routeOptions.config.half) throw new No(403, 'step')
    request.me = me
  })

  app.setErrorHandler((error, request, reply) => {
    const no = error instanceof No ? error : refusal(error)
    if (no) return reply.code(no.statusCode).send({ reason: no.reason })
    if (error.code === '42501') return reply.code(403).send({ reason: 'no' })
    if (error.validation || (error.statusCode >= 400 && error.statusCode < 500)) return reply.code(error.statusCode ?? 400).send({ reason: 'shape' })
    if (['23514', '22P02', '22001'].includes(error.code)) return reply.code(400).send({ reason: 'shape' })
    request.log.error({ code: error.code, message: error.message, stack: error.stack }, 'failed')
    reply.code(500).send({ reason: 'broken' })
  })
  app.setNotFoundHandler((request, reply) => reply.code(404).send({ reason: 'none' }))

  const wire = live({ url: database, server: app.server, whose, note: (error) => app.log.error({ message: error.message }, 'live') })
  const kit = {
    db, bucket, limit, key,
    out: (ids) => db.ask("select pg_notify('live', $1)", [JSON.stringify({ to: ids, gone: true })]),
  }
  accounts(app, kit)
  profiles(app, kit)
  chats(app, kit)

  app.get('/health', async () => ({ ok: true }))
  app.get('/ready', async (request, reply) => {
    try {
      await db.ask('select 1')
      if (wire.ready()) return { ok: true }
    } catch (error) {
      request.log.error({ message: error.message }, 'not ready')
    }
    return reply.code(503).send({ ok: false })
  })

  app.addHook('onReady', () => wire.start())
  app.addHook('preClose', () => wire.close())
  app.decorate('wire', wire)
  return app
}
