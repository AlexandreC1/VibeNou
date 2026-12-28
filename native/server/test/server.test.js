import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'
import { codeAt } from '../src/step.js'
import { until, wait, webp, world } from './kit.js'

let w
before(async () => { w = await world() })
after(() => w.close())

const say = (from, to, text, more = {}) => from.me('POST', `/chats/${to.id}/messages`, { body: { id: randomUUID(), text, ...more.body }, copy: more.copy ?? 0 })
const lines = async (one, other, query = '') => (await one.me('GET', `/chats/${other.id}/messages${query}`)).said.lines
const pair = async (more) => {
  const [nadege, ralph] = [await w.member({ name: 'Nadège', ...more }), await w.member({ name: 'Ralph', gender: 'male' })]
  await w.meet([nadege, ralph], [ralph, nadege])
  return [nadege, ralph]
}
const picture = (one, card = webp(5000), small = webp(900)) => one.me('PUT', `/me/photo?small=${small.length}`, { raw: Buffer.concat([small, card]) })
const status = async (link) => (await fetch(link)).status

test('health and readiness', async () => {
  assert.equal((await w.ask('GET', '/health')).status, 200)
  assert.equal((await w.ask('GET', '/ready')).status, 200)
})

test('joining, a taken email, a wrong password, signing in and out', async () => {
  const one = await w.member({ email: 'Marie@Example.com' })
  assert.equal((await w.ask('POST', '/auth/join', { body: { email: 'marie@example.com', password: 'a good password' } })).status, 409)
  assert.equal((await w.ask('POST', '/auth/join', { body: { email: 'x@example.com', password: 'short' } })).status, 400)
  assert.equal((await w.ask('POST', '/auth/sign-in', { body: { email: 'marie@example.com', password: 'nope nope' } })).status, 401)
  assert.equal((await w.ask('POST', '/auth/sign-in', { body: { email: 'nobody@example.com', password: 'nope nope' } })).status, 401)
  const { said } = await w.ask('POST', '/auth/sign-in', { body: { email: 'MARIE@example.com', password: one.password }, copy: 1 })
  assert.equal((await w.ask('GET', '/me', { token: said.token })).status, 200)
  await w.ask('POST', '/auth/sign-out', { token: said.token })
  assert.equal((await w.ask('GET', '/me', { token: said.token })).status, 401)
  assert.equal((await one.me('GET', '/me')).status, 200)
  assert.equal((await w.ask('GET', '/me')).status, 401)
})

test('the email is confirmed with a code that stops working after five wrong tries', async () => {
  const one = await w.member({ confirmed: false })
  assert.equal((await one.me('GET', '/today')).status, 409)
  await one.me('POST', '/auth/code', { body: {} })
  await w.work()
  const { code } = w.letters.findLast((letter) => letter.to === one.email)
  const wrong = code === '000000' ? '111111' : '000000'
  for (let n = 0; n < 5; n++) assert.equal((await one.me('POST', '/auth/confirm', { body: { code: wrong } })).status, 400)
  assert.equal((await one.me('POST', '/auth/confirm', { body: { code } })).status, 400)
  await one.me('POST', '/auth/code', { body: {} })
  await w.work()
  const fresh = w.letters.findLast((letter) => letter.to === one.email).code
  assert.equal((await one.me('POST', '/auth/confirm', { body: { code: fresh } })).status, 200)
  assert.equal((await one.me('GET', '/me')).said.confirmed, true)
})

test('a forgotten password: same answer for everyone, the code changes it once, old phones are signed out', async () => {
  const one = await w.member()
  assert.deepEqual(await w.ask('POST', '/auth/forgot', { body: { email: 'nobody@example.com' } }), await w.ask('POST', '/auth/forgot', { body: { email: one.email } }))
  await w.work()
  const { code } = w.letters.findLast((letter) => letter.to === one.email)
  const reset = () => w.ask('POST', '/auth/reset', { body: { email: one.email, code, password: 'another password' } })
  assert.equal((await reset()).status, 200)
  assert.equal((await reset()).status, 400)
  assert.equal((await one.me('GET', '/me')).status, 401)
  assert.equal((await w.ask('POST', '/auth/sign-in', { body: { email: one.email, password: 'another password' } })).status, 200)
})

test('nobody under 18, a birthday changes the age, and the birth date stays private', async () => {
  const [nadege, ralph] = await pair()
  const day = new Date()
  const young = `${day.getUTCFullYear() - 18}-12-31`
  const profile = { name: 'X', born: young, gender: 'female', livesIn: 'Pòtoprens', photoHidden: true }
  const small = await w.member({ profile: false })
  assert.equal((await small.me('PUT', '/me/profile', { body: { ...profile, born: `${day.getUTCFullYear() - 17}-01-01` } })).said.reason, 'young')
  await w.owner.query("update app.members set born = (now() at time zone 'America/Port-au-Prince')::date - interval '30 years' + interval '1 day' where id = $1", [nadege.id])
  assert.equal((await ralph.me('GET', `/members/${nadege.id}`)).said.age, 29)
  await w.owner.query("update app.members set born = born - 1 where id = $1", [nadege.id])
  const { said } = await ralph.me('GET', `/members/${nadege.id}`)
  assert.equal(said.age, 30)
  assert.deepEqual(Object.keys(said).sort(), ['age', 'from', 'hasPhoto', 'id', 'interests', 'livesIn', 'moments', 'name', 'photo', 'photoHidden'])
})

test('all nine answers are kept', async () => {
  const moments = Array.from({ length: 9 }, (_, n) => ({ prompt: `p${n}`, answer: `answer ${n}` }))
  const one = await w.member({ moments })
  assert.equal((await one.me('GET', '/me')).said.profile.moments.length, 9)
})

test('profiles open only for people who were introduced', async () => {
  const [nadege, ralph] = await pair()
  const stranger = await w.member()
  assert.equal((await stranger.me('GET', `/members/${nadege.id}`)).status, 404)
  assert.equal((await ralph.me('GET', `/members/${nadege.id}`)).status, 200)
  assert.equal((await ralph.me('GET', '/members/not-an-id')).status, 400)
})

test('photos: hidden, shown to one person, taken back, replaced, removed', async () => {
  const [nadege, ralph] = await pair()
  const jean = await w.member({ gender: 'male' })
  await w.meet([nadege, jean], [jean, nadege])
  const { status: put, said: first } = await picture(nadege)
  assert.equal(put, 200)
  assert.equal(await status(first.card), 200)
  assert.equal(await status(first.card.split('?')[0]), 403)
  const seen = async (one) => (await one.me('GET', `/members/${nadege.id}`)).said.photo
  assert.deepEqual(await seen(ralph), { state: 'hidden' })
  await nadege.me('PUT', `/me/photo/grants/${ralph.id}`)
  assert.equal(await status((await seen(ralph)).small), 200)
  assert.deepEqual(await seen(jean), { state: 'hidden' })
  await nadege.me('DELETE', `/me/photo/grants/${ralph.id}`)
  assert.deepEqual(await seen(ralph), { state: 'hidden' })
  const { said: second } = await picture(nadege)
  await w.work()
  assert.deepEqual([await status(first.card), await status(first.small), await status(second.card)], [404, 404, 200])
  await nadege.me('DELETE', '/me/photo')
  await w.work()
  assert.equal(await status(second.card), 404)
  assert.deepEqual(await seen(ralph), { state: 'none' })
  assert.equal((await nadege.me('PUT', '/me/photo?small=900', { raw: Buffer.alloc(5000, 1) })).status, 400)
  assert.equal((await picture(nadege, webp(300_001))).status, 400)
  assert.equal((await picture(nadege, webp(900_000))).status, 413)
})

test('today: five who fit both ways, the same five all day, nobody twice', async () => {
  await w.owner.query('delete from app.members')
  const me = await w.member({ gender: 'female', seeking: 'male' })
  for (let n = 0; n < 7; n++) await w.member({ gender: 'male', seeking: 'female' })
  const refused = [
    await w.member({ gender: 'female', seeking: 'female' }), await w.member({ gender: 'male', seeking: 'male' }),
    await w.member({ gender: 'male', seeking: 'female', confirmed: false }), await w.member({ gender: 'male', seeking: 'female' }),
  ]
  await w.owner.query('insert into app.blocks (member_id, other_id) values ($1, $2)', [refused[3].id, me.id])
  const [one, two] = await Promise.all([me.me('GET', '/today'), me.me('GET', '/today', { copy: 1 })])
  const ids = one.said.people.map((person) => person.id)
  assert.equal(ids.length, 5)
  assert.deepEqual(two.said.people.map((person) => person.id), ids)
  assert.ok(refused.every((person) => !ids.includes(person.id)))
  await w.owner.query('update app.met set day = day - 1')
  const next = (await me.me('GET', '/today')).said.people.map((person) => person.id)
  assert.equal(next.length, 2)
  assert.ok(next.every((id) => !ids.includes(id)))
  await w.owner.query('update app.met set day = day - 1')
  assert.deepEqual((await me.me('GET', '/today')).said.people, [])
})

test('one message until the other person answers, and only the introduced person starts', async () => {
  const [nadege, ralph] = await pair()
  const stranger = await w.member()
  assert.equal((await say(stranger, nadege, 'bonjou')).status, 403)
  assert.equal((await say(nadege, ralph, 'Bonjou Ralph')).status, 200)
  assert.equal((await say(nadege, ralph, 'Ou la?')).status, 409)
  assert.equal((await say(ralph, nadege, 'Wi!')).status, 200)
  assert.equal((await say(nadege, ralph, 'Byen')).status, 200)
  assert.deepEqual((await lines(ralph, nadege)).map(({ text, mine }) => [text, mine]), [['Bonjou Ralph', false], ['Wi!', true], ['Byen', false]])
  assert.deepEqual((await stranger.me('GET', `/chats/${nadege.id}/messages`)).said.lines, [])
  assert.equal((await say(ralph, nadege, '   ')).status, 400)
  assert.equal((await say(ralph, nadege, 'x'.repeat(2001))).status, 400)
  assert.equal((await say(ralph, ralph, 'mwen')).status, 403)
})

test('two first messages at once from both sides make one chat, and a repeated send makes one message', async () => {
  const [nadege, ralph] = await pair()
  const [one, two] = await Promise.all([say(nadege, ralph, 'a', { copy: 0 }), say(ralph, nadege, 'b', { copy: 1 })])
  assert.deepEqual([one.status, two.status], [200, 200])
  const id = randomUUID()
  const sent = await Promise.all([0, 1, 0, 1].map((copy) => ralph.me('POST', `/chats/${nadege.id}/messages`, { copy, body: { id, text: 'menm' } })))
  assert.equal(new Set(sent.map((each) => each.said.stamp)).size, 1)
  assert.equal((await lines(nadege, ralph)).filter((line) => line.text === 'menm').length, 1)
  assert.equal((await nadege.me('GET', '/chats')).said.chats.find((chat) => chat.otherId === ralph.id).unread, 2)
})

test('history comes in pages, both ways, with nothing lost between equal moments', async () => {
  const [nadege, ralph] = await pair()
  await say(nadege, ralph, '0')
  await Promise.all(Array.from({ length: 30 }, (_, n) => say(ralph, nadege, `r${n}`, { copy: n % 2 })))
  await Promise.all(Array.from({ length: 30 }, (_, n) => say(nadege, ralph, `n${n}`, { copy: n % 2 })))
  const last = await lines(nadege, ralph)
  const first = await lines(nadege, ralph, `?before=${last[0].stamp}`)
  assert.deepEqual([last.length, first.length, new Set([...first, ...last].map((line) => line.id)).size], [50, 11, 61])
  const again = await lines(nadege, ralph, `?after=${first.at(-1).stamp}`)
  assert.deepEqual(again.map((line) => line.id), last.map((line) => line.id))
})

test('a live message reaches a phone on the other copy, with ids only', async () => {
  const [nadege, ralph] = await pair()
  const ears = await w.listen(ralph, 1)
  await say(nadege, ralph, 'bonjou', { copy: 0 })
  await until(() => ears.heard.length)
  assert.deepEqual(ears.heard[0], { chat: nadege.id })
  assert.equal((await ralph.me('GET', '/chats', { copy: 1 })).said.chats[0].unread, 1)
  await ralph.me('POST', `/chats/${nadege.id}/read`)
  assert.equal((await ralph.me('GET', '/chats')).said.chats[0].unread, 0)
  await ralph.me('POST', '/auth/sign-out')
  await until(() => ears.heard.some((one) => one.closed === 4401))
  await assert.rejects(w.listen(ralph))
})

test('when the database drops the signal line, phones are told to look again', async () => {
  const [nadege, ralph] = await pair()
  const ears = await w.listen(ralph, 1)
  await w.owner.query("select pg_terminate_backend(pid) from pg_stat_activity where query = 'listen live' and datname = current_database()")
  await until(() => ears.heard.some((one) => one.again))
  await say(nadege, ralph, 'toujou la')
  await until(() => ears.heard.some((one) => one.chat === nadege.id))
  ears.close()
})

for (const who of ['the first person', 'the other person']) {
  test(`a block by ${who} closes the chat, profiles and photos for both, and unblocking opens them`, async () => {
    const [nadege, ralph] = await pair({ photoHidden: false })
    await picture(nadege)
    await nadege.me('PUT', `/me/photo/grants/${ralph.id}`)
    await say(nadege, ralph, 'bonjou')
    await say(ralph, nadege, 'wi')
    const [by, other] = who === 'the first person' ? [nadege, ralph] : [ralph, nadege]
    assert.equal((await by.me('PUT', `/blocks/${other.id}`, { body: { name: 'N' } })).status, 200)
    for (const [one, two] of [[by, other], [other, by]]) {
      assert.equal((await say(one, two, 'ankò')).status, 403)
      assert.equal((await one.me('GET', `/members/${two.id}`)).status, 404)
    }
    assert.deepEqual(await lines(other, by), [])
    assert.equal((await other.me('GET', `/chats/${by.id}`)).said.closed, true)
    assert.deepEqual((await other.me('GET', '/blocks')).said.people, [])
    assert.deepEqual((await by.me('GET', '/blocks')).said.people, [{ id: other.id, name: 'N' }])
    await other.me('DELETE', `/blocks/${by.id}`)
    assert.equal((await say(other, by, 'ankò')).status, 403)
    await by.me('DELETE', `/blocks/${other.id}`)
    assert.equal((await say(other, by, 'ankò')).status, 200)
  })
}

test('when both block, one unblocking is not enough', async () => {
  const [nadege, ralph] = await pair()
  await say(nadege, ralph, 'bonjou')
  await nadege.me('PUT', `/blocks/${ralph.id}`, { body: {} })
  await ralph.me('PUT', `/blocks/${nadege.id}`, { body: {} })
  await nadege.me('DELETE', `/blocks/${ralph.id}`)
  assert.equal((await say(ralph, nadege, 'x')).status, 403)
  assert.equal((await nadege.me('GET', `/chats/${ralph.id}`)).said.closed, true)
  await ralph.me('DELETE', `/blocks/${nadege.id}`)
  assert.equal((await say(ralph, nadege, 'x')).status, 200)
})

test('a report keeps the chat, only for people who know each other, and nobody reads reports', async () => {
  const [nadege, ralph] = await pair()
  const stranger = await w.member()
  await say(nadege, ralph, 'move pawòl')
  const id = randomUUID()
  const report = (one, about) => one.me('PUT', `/reports/${id}`, { body: { about: about.id, harm: 'harassment', words: 'Li joure m', withChat: true } })
  assert.equal((await report(stranger, nadege)).status, 403)
  assert.equal((await report(ralph, nadege)).status, 200)
  assert.equal((await report(ralph, nadege)).status, 200)
  const { rows } = await w.owner.query('select * from app.reports where id = $1', [id])
  assert.deepEqual([rows.length, rows[0].lines[0].text, rows[0].lines[0].by, rows[0].about_email], [1, 'move pawòl', nadege.id, nadege.email])
  await assert.rejects(w.copies[0].db.as(ralph.id, (ask) => ask('select * from app.reports')), { code: '42501' })
})

test('someone who leaves disappears at once, can still be reported, and is erased later', async () => {
  const [nadege, ralph] = await pair()
  await picture(nadege)
  assert.equal(await status((await nadege.me('GET', '/me')).said.photo.card), 200)
  await say(nadege, ralph, 'move pawòl')
  await nadege.me('PUT', '/devices/phone', { body: { token: 't', system: 'android' } })
  await w.owner.query("update app.sessions set proved_at = now() - interval '1 hour' where member_id = $1", [nadege.id])
  assert.equal((await nadege.me('POST', '/me/leave')).said.reason, 'prove')
  assert.equal((await nadege.me('POST', '/auth/again', { body: { password: 'wrong' } })).status, 401)
  assert.equal((await nadege.me('POST', '/auth/again', { body: { password: nadege.password } })).said.done, true)
  assert.equal((await nadege.me('POST', '/me/leave')).status, 200)
  assert.equal((await nadege.me('GET', '/me')).status, 401)
  assert.equal((await w.ask('POST', '/auth/sign-in', { body: { email: nadege.email, password: nadege.password } })).status, 401)
  assert.equal((await ralph.me('GET', `/members/${nadege.id}`)).status, 404)
  assert.equal((await say(ralph, nadege, 'ou la?')).status, 403)
  assert.deepEqual([(await ralph.me('GET', '/chats')).said.chats, await lines(ralph, nadege)], [[], []])
  assert.deepEqual((await ralph.me('GET', '/left')).said.people, [{ id: nadege.id, name: 'Nadège' }])
  const id = randomUUID()
  await ralph.me('PUT', `/reports/${id}`, { body: { about: nadege.id, harm: 'harassment', words: 'Li ale', withChat: true } })
  const again = await w.member({ email: nadege.email })
  assert.ok(again.id)
  await w.owner.query("update app.members set closed_at = now() - interval '31 days' where id = $1", [nadege.id])
  await w.owner.query("select app.forget('30 days')")
  const { rows: [kept] } = await w.owner.query('select * from app.reports where id = $1', [id])
  assert.deepEqual([kept.about_id, kept.about_name, kept.about_email, kept.lines[0].text], [null, 'Nadège', nadege.email, 'move pawòl'])
  assert.ok(kept.about_left_at)
  assert.equal((await w.owner.query('select 1 from app.messages m join app.rooms r on r.id = m.room_id where $1 in (r.a, r.b)', [nadege.id])).rowCount, 0)
})

test('2-step: a password alone opens nothing, codes work once, wrong tries lock, spare codes work once', async () => {
  const one = await w.member()
  const { said: { secret, link } } = await one.me('POST', '/auth/step', { body: { do: 'start' } })
  assert.match(link, /^otpauth:/)
  const now = Math.floor(Date.now() / 30000)
  assert.deepEqual((await one.me('POST', '/auth/step', { body: { do: 'confirm', code: '000000' } })).said, {})
  const { said: on } = await one.me('POST', '/auth/step', { body: { do: 'confirm', code: codeAt(secret, now - 1) } })
  assert.equal(on.codes.length, 8)
  const { rows: [lock] } = await w.owner.query('select secret from app.locks where member_id = $1', [one.id])
  assert.ok(!lock.secret.toString('latin1').includes(secret))
  const again = (code) => one.me('POST', '/auth/again', { body: { password: one.password, ...(code && { code }) } })
  assert.equal((await again()).said.done, undefined)
  assert.equal((await again(on.codes[7])).said.done, true)
  const { said } = await w.ask('POST', '/auth/sign-in', { body: { email: one.email, password: one.password } })
  assert.equal(said.step, true)
  const half = (method, path, body) => w.ask(method, path, { token: said.token, body })
  assert.equal((await half('GET', '/today')).said.reason, 'step')
  assert.equal((await half('GET', '/chats')).status, 403)
  assert.equal((await half('POST', '/auth/step', { do: 'stop', code: codeAt(secret, now) })).status, 403)
  await assert.rejects(w.listen({ token: said.token }))
  assert.equal((await half('POST', '/auth/step', { do: 'pass', code: codeAt(secret, now - 1) })).said.done, undefined)
  assert.equal((await half('POST', '/auth/step', { do: 'pass', code: codeAt(secret, now) })).said.done, true)
  assert.equal((await half('GET', '/chats')).status, 200)
  const other = (await w.ask('POST', '/auth/sign-in', { body: { email: one.email, password: one.password } })).said.token
  const pass = (code) => w.ask('POST', '/auth/step', { token: other, body: { do: 'pass', code } })
  assert.equal((await pass(on.codes[0])).said.done, true)
  assert.equal((await pass(on.codes[0])).said.done, undefined)
  for (let n = 0; n < 5; n++) await pass('999999')
  assert.equal((await pass(on.codes[1])).said.done, undefined)
})

test('alerts carry two ids, dead phones are removed, and a closed chat sends none', async () => {
  const [nadege, ralph] = await pair()
  await ralph.me('PUT', '/devices/new', { body: { token: `live-${ralph.id}`, system: 'android' } })
  await ralph.me('PUT', '/devices/old', { body: { token: 'dead-token', system: 'android' } })
  w.dead.add('dead-token')
  await say(nadege, ralph, 'yon sekrè')
  await w.work()
  const mine = w.knocks.filter((one) => one.token === `live-${ralph.id}`)
  assert.deepEqual(mine.map((one) => one.data), [{ to: ralph.id, chat: nadege.id }])
  assert.ok(!JSON.stringify(mine).includes('sekrè') && !mine[0].notification)
  assert.equal((await w.owner.query('select id from app.devices where member_id = $1', [ralph.id])).rows.map((row) => row.id).join(), 'new')
  await say(ralph, nadege, 'wi')
  await say(nadege, ralph, 'de')
  await ralph.me('PUT', `/blocks/${nadege.id}`, { body: {} })
  await w.work()
  assert.equal(w.knocks.filter((one) => one.token === `live-${ralph.id}`).length, 1)
})

test('the database itself refuses what the API would refuse', async () => {
  const [nadege, ralph] = await pair()
  const stranger = await w.member()
  await say(nadege, ralph, 'prive')
  const as = (one, sql, values) => w.copies[0].db.as(one.id, (ask) => ask(sql, values))
  assert.deepEqual(await as(stranger, 'select * from app.messages'), [])
  assert.deepEqual(await as(stranger, 'select * from app.rooms'), [])
  assert.deepEqual((await as(stranger, 'select member_id from app.profiles')).map((row) => row.member_id), [stranger.id])
  assert.deepEqual((await as(stranger, 'select email from app.members')).map((row) => row.email), [stranger.email])
  assert.deepEqual(await as(null ?? { id: null }, 'select member_id from app.profiles'), [])
  const denied = { code: '42501' }
  await assert.rejects(as(ralph, 'select password from app.members'), denied)
  await assert.rejects(as(ralph, 'update app.members set confirmed_at = now()'), denied)
  await assert.rejects(as(ralph, "insert into app.messages (room_id, at, id, from_a, body) values (1, now(), gen_random_uuid(), true, 'x')"), denied)
  await assert.rejects(as(ralph, 'delete from app.messages'), denied)
  await assert.rejects(as(ralph, 'insert into app.met (member_id, other_id, day, place) values ($1, $2, now(), 1)', [ralph.id, stranger.id]), denied)
  await assert.rejects(as(ralph, 'insert into app.shown (member_id, viewer_id) values ($1, $2)', [nadege.id, ralph.id]), denied)
  assert.deepEqual(await as(ralph, "update app.profiles set name = 'x' where member_id = $1 returning 1", [nadege.id]), [])
  assert.deepEqual(await as(ralph, 'select * from app.locks'), [])
})

test('sending too fast is slowed, per member', async () => {
  const [nadege, ralph] = await pair()
  await say(nadege, ralph, 'a')
  await say(ralph, nadege, 'b')
  const sent = await Promise.all(Array.from({ length: 50 }, (_, n) => say(nadege, ralph, `${n}`, { copy: n % 2 })))
  assert.ok(sent.filter((one) => one.status === 429).length >= 10)
  assert.equal((await say(ralph, nadege, 'c')).status, 200)
})

test('sign-in tries are counted per address, not for everyone together', async () => {
  const tries = async (ip) => {
    const all = await Promise.all(Array.from({ length: 62 }, (_, n) => w.ask('POST', '/auth/sign-in', { ip, body: { email: `no${n}@${ip}.com`, password: 'nope nope' } })))
    return all.filter((one) => one.status === 429).length
  }
  assert.deepEqual([await tries('10.7.7.1'), await tries('10.7.7.2')], [2, 2])
})

test('a job that fails waits and is tried again', async () => {
  await w.owner.query("insert into app.jobs (kind, data) values ('nothing', '{}')")
  await w.work()
  const { rows: [job] } = await w.owner.query("select tries, failed, due_at > now() as later from app.jobs where kind = 'nothing'")
  assert.deepEqual([job.tries, job.later, !!job.failed], [1, true, true])
  await wait(1)
})
