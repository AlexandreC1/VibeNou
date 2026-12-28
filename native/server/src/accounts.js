import { No } from './errors.js'
import { answer, match, newCodes, newSecret } from './step.js'
import { digits, hashed, keeper, lockAway, opens, token } from './words.js'

const FRESH = 5 * 60_000
const LANGUAGES = ['ht', 'fr', 'en']
const email = { type: 'string', minLength: 3, maxLength: 254, pattern: '^[^\\s@]+@[^\\s@]+\\.[^\\s@.]+$' }
const password = { type: 'string', minLength: 1, maxLength: 200 }
const code = { type: 'string', pattern: '^[0-9]{6}$' }
const language = { type: 'string', enum: LANGUAGES }
const body = (required, properties) => ({ schema: { body: { type: 'object', additionalProperties: false, required, properties } } })

export function accounts(app, { db, limit, out, key }) {
  const safe = keeper(key)

  const open = (id, passed) => db.as(id, async (ask) => {
    const word = token()
    await ask('insert into app.sessions (token, member_id, passed) values ($1, $2, $3)', [hashed(word), id, passed])
    await ask('update app.members set active_at = now() where id = $1', [id])
    return word
  })

  const letter = (id, address, kind, tongue) => db.as(id, async (ask) => {
    const code = digits()
    await ask(`insert into app.codes (member_id, kind, hash, until) values ($1, $2, $3, now() + interval '10 minutes')
      on conflict (member_id, kind) do update set hash = excluded.hash, wrong = 0, until = excluded.until`, [id, kind, safe.mark(`${id}:${kind}:${code}`)])
    await ask("select app.post('mail', $1)", [{ to: address, kind, code: safe.seal(code), tongue }])
  })

  const right = async (id, kind, code) => (await db.ask('select app.answer($1, $2, $3) as yes', [id, kind, safe.mark(`${id}:${kind}:${code}`)]))[0].yes

  app.post('/v1/auth/join', body(['email', 'password'], { email, password: { ...password, minLength: 8 }, language }), async (request, reply) => {
    await limit(`join:${request.ip}`, '1 hour', 60)
    const address = request.body.email.toLowerCase()
    if ((await db.ask('select app.barred($1) as yes', [safe.mark(`barred:${address}`)]))[0].yes) throw new No(403, 'held')
    const kept = await lockAway(request.body.password)
    const id = crypto.randomUUID()
    try {
      await db.as(id, (ask) => ask('insert into app.members (id, email, password, language) values ($1, $2, $3, $4)',
        [id, address, kept, request.body.language ?? 'ht']))
    } catch (error) {
      if (error.code === '23505') throw new No(409, 'taken')
      throw error
    }
    reply.code(201)
    return { id, email: address, token: await open(id, true), step: false }
  })

  app.post('/v1/auth/sign-in', body(['email', 'password'], { email, password }), async (request) => {
    const address = request.body.email.toLowerCase()
    await limit(`enter:${request.ip}`, '15 minutes', 60)
    await limit(`enter:${address}`, '15 minutes', 10)
    const [who] = await db.ask('select * from app.enter($1)', [address])
    if (!await opens(request.body.password, who?.password)) throw new No(401, 'wrong')
    if (who.held) throw new No(403, 'held')
    return { id: who.id, email: address, token: await open(who.id, !who.lock), step: who.lock }
  })

  app.post('/v1/auth/sign-out', { config: { half: true } }, async (request) => {
    await db.as(request.me.id, (ask) => ask('delete from app.sessions where token = $1', [request.me.hash]))
    await out([request.me.id])
    return {}
  })

  app.post('/v1/auth/forgot', body(['email'], { email, language }), async (request) => {
    const address = request.body.email.toLowerCase()
    await limit(`forgot:${request.ip}`, '1 hour', 20)
    await limit(`forgot:${address}`, '1 hour', 4)
    const [who] = await db.ask('select id, held from app.enter($1)', [address])
    if (who && !who.held) await letter(who.id, address, 'reset', request.body.language ?? 'ht')
    return {}
  })

  app.post('/v1/auth/reset', body(['email', 'code', 'password'], { email, code, password: { ...password, minLength: 8 } }), async (request) => {
    const address = request.body.email.toLowerCase()
    await limit(`reset:${request.ip}`, '1 hour', 30)
    await limit(`reset:${address}`, '1 hour', 15)
    const kept = await lockAway(request.body.password)
    const [who] = await db.ask('select id, held from app.enter($1)', [address])
    if (!who || who.held || !await right(who.id, 'reset', request.body.code)) throw new No(400, 'code')
    await db.as(who.id, async (ask) => {
      await ask('update app.members set password = $2 where id = $1', [who.id, kept])
      await ask('delete from app.sessions where member_id = $1', [who.id])
    })
    await out([who.id])
    return {}
  })

  app.post('/v1/auth/code', body([], { language }), async (request) => {
    if (request.me.confirmed) return {}
    await limit(`code:${request.me.id}`, '1 hour', 5)
    await letter(request.me.id, request.me.email, 'confirm', request.body?.language ?? 'ht')
    return {}
  })

  app.post('/v1/auth/confirm', body(['code'], { code }), async (request) => {
    if (request.me.confirmed) return {}
    await limit(`confirm:${request.me.id}`, '1 hour', 30)
    if (!await right(request.me.id, 'confirm', request.body.code)) throw new No(400, 'code')
    return {}
  })

  const justNow = (me) => {
    if (Date.now() - Date.parse(me.proved_at) > FRESH) throw new No(409, 'prove')
  }

  const check = (me, code) => db.as(me.id, async (ask) => {
    const [lock] = await ask('select *, extract(epoch from until) * 1000 as until_ms from app.locks where member_id = $1 for update', [me.id])
    if (!lock?.is_on) throw new No(409, 'off')
    const { reply, change } = answer(me.id, { ...lock, secret: safe.open(lock.secret), until: Number(lock.until_ms ?? 0) }, code, Date.now())
    if (change) {
      const next = { ...lock, ...change, until: 'until' in change ? change.until : Number(lock.until_ms ?? 0) }
      await ask('update app.locks set codes = $2, used = $3, wrong = $4, turns = $5, until = to_timestamp($6::float8 / 1000) where member_id = $1',
        [me.id, next.codes, next.used, next.wrong, next.turns, next.until])
    }
    return reply
  })

  app.post('/v1/auth/again', body(['password'], { password, code: { type: 'string', maxLength: 40 } }), async (request) => {
    const { me } = request
    await limit(`enter:${me.email}`, '15 minutes', 10)
    const [who] = await db.ask('select * from app.enter($1)', [me.email])
    if (!await opens(request.body.password, who?.password)) throw new No(401, 'wrong')
    if (me.lock) {
      const reply = await check(me, request.body.code)
      if (!reply.done) return reply
    }
    await db.as(me.id, (ask) => ask('update app.sessions set proved_at = now() where token = $1', [me.hash]))
    return { done: true }
  })

  app.post('/v1/auth/step', {
    ...body(['do'], { do: { type: 'string', enum: ['start', 'confirm', 'pass', 'stop'] }, code: { type: 'string', maxLength: 40 } }),
    config: { half: true },
  }, async (request) => {
    const { me } = request
    const { do: what, code } = request.body
    if (what !== 'pass' && !me.passed) throw new No(403, 'step')
    if (what === 'start') {
      justNow(me)
      const secret = newSecret()
      await db.as(me.id, async (ask) => {
        const [made] = await ask(`insert into app.locks (member_id, secret) values ($1, $2)
          on conflict (member_id) do update set secret = excluded.secret where not app.locks.is_on returning member_id`, [me.id, safe.seal(secret, null)])
        if (!made) throw new No(409, 'on')
      })
      return { secret, link: `otpauth://totp/${encodeURIComponent(`VibeNou:${me.email}`)}?secret=${secret}&issuer=VibeNou` }
    }
    if (what === 'confirm') {
      return db.as(me.id, async (ask) => {
        const [lock] = await ask('select * from app.locks where member_id = $1 for update', [me.id])
        if (!lock || lock.is_on) throw new No(409, 'start')
        const used = match(safe.open(lock.secret), code, Date.now())
        if (used == null) return {}
        const { codes, kept } = newCodes(me.id)
        await ask('update app.locks set is_on = true, used = $2, codes = $3, wrong = 0, turns = 0, until = null where member_id = $1', [me.id, used, kept])
        await ask('delete from app.sessions where member_id = $1 and token <> $2', [me.id, me.hash])
        await ask("select pg_notify('live', $1)", [JSON.stringify({ to: [me.id], gone: true })])
        return { done: true, codes }
      })
    }
    const reply = await check(me, code)
    if (reply.done) {
      await db.as(me.id, (ask) => what === 'pass'
        ? ask('update app.sessions set passed = true where token = $1', [me.hash])
        : ask('delete from app.locks where member_id = $1', [me.id]))
    }
    return reply
  })

  app.post('/v1/me/leave', async (request) => {
    justNow(request.me)
    await db.as(request.me.id, (ask) => ask('select app.leave()'))
    await out([request.me.id])
    return { done: true }
  })
}
