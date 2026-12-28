import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'
import { after, before, test } from 'node:test'
import { staff } from '../src/staff.js'
import { codeAt } from '../src/step.js'
import { webp, world } from './kit.js'

let w
let boss
before(async () => { w = await world() })
after(() => w.close())

const step = () => Math.floor(Date.now() / 30000)
const page = async (path, { cookie, form, origin = 'http://review.test', ip = '10.9.0.1' } = {}) => {
  const answer = await fetch(w.reviewUrl + path, {
    method: form ? 'POST' : 'GET', redirect: 'manual',
    headers: { 'x-forwarded-for': ip, ...(cookie && { cookie }), ...(form && { origin, 'content-type': 'application/x-www-form-urlencoded' }) },
    body: form && new URLSearchParams(form).toString(),
  })
  return { status: answer.status, to: answer.headers.get('location'), cookie: answer.headers.get('set-cookie')?.split(';')[0], whole: answer.headers.get('set-cookie'), head: answer.headers, text: await answer.text() }
}
const audit = async (did) => (await w.owner.query('select * from app.audit where did = $1 order by id', [did])).rows
const locked = async (one) => {
  const { said: { secret } } = await one.me('POST', '/auth/step', { body: { do: 'start' } })
  const { said } = await one.me('POST', '/auth/step', { body: { do: 'confirm', code: codeAt(secret, step() - 1) } })
  return { ...one, secret, codes: said.codes }
}
const enter = (one, code) => page('/sign-in', { form: { email: one.email, password: one.password, code }, ip: `10.9.1.${Math.floor(Math.random() * 250)}` })
const reported = async (harm = 'fake', more = {}) => {
  const [by, about] = [await w.member({ name: 'Ralph' }), await w.member({ name: more.name ?? 'Fo <b>Nadia</b>', photoHidden: false })]
  await w.meet([by, about], [about, by])
  await by.me('POST', `/chats/${about.id}/messages`, { body: { id: randomUUID(), text: 'Bonjou' } })
  await about.me('POST', `/chats/${by.id}/messages`, { body: { id: randomUUID(), text: 'Voye <script>alert(1)</script> lajan' } })
  const id = randomUUID()
  assert.equal((await by.me('PUT', `/reports/${id}`, { body: { about: about.id, harm, words: 'Li & li menm', withChat: true } })).status, 200)
  return { id, by, about }
}

test('only an open account with a confirmed email and 2-step on can be given access, and it is logged', async () => {
  const one = await w.member({ name: 'Boss' })
  await assert.rejects(staff(w.ownerUrl, 'add', one.email, 'moderator'), /2-step/)
  await assert.rejects(staff(w.ownerUrl, 'add', 'nobody@example.com', 'moderator'), /No open account/)
  boss = await locked(one)
  assert.equal((await enter(boss, boss.codes[0])).status, 401)
  await staff(w.ownerUrl, 'add', one.email, 'admin')
  assert.equal((await audit('grant'))[0].about_email, one.email)
  assert.deepEqual(await staff(w.ownerUrl, 'list'), [{ email: one.email, role: 'admin' }])
})

test('signing in needs the password and a code that works once, and a refusal is logged', async () => {
  assert.equal((await page('/')).to, '/sign-in')
  assert.equal((await page(`/report/${randomUUID()}`)).to, '/sign-in')
  assert.equal((await enter({ ...boss, password: 'wrong' }, boss.codes[1])).status, 401)
  assert.equal((await enter(boss, '000000')).status, 401)
  assert.equal((await audit('wrong')).length, 2)
  const code = codeAt(boss.secret, step())
  const both = await Promise.all([enter(boss, code), enter(boss, code)])
  assert.deepEqual(both.map((one) => one.status).sort(), [303, 401])
  const won = both.find((one) => one.status === 303)
  assert.match(won.whole, /HttpOnly; SameSite=Strict/)
  boss.cookie = won.cookie
  assert.equal((await audit('sign-in')).length, 1)
  const { text, head } = await page('/', { cookie: boss.cookie })
  assert.match(text, /No report is waiting/)
  assert.match(head.get('content-security-policy'), /default-src 'none'/)
  assert.equal(head.get('cache-control'), 'no-store')
})

test('two sign-ins that read the same lock cannot both use one code', async () => {
  const [now] = await w.desks.ask('select * from app.staff_enter($1)', [boss.email])
  const use = () => w.desks.ask('select app.staff_tried($1, $2, $3, $4, $5, $2, $6, $4, $5, 0) as kept', [now.id, now.codes, now.used, now.wrong, now.turns, Number(now.used) + 1])
  assert.deepEqual((await Promise.all([use(), use()])).map(([one]) => one.kept).sort(), [false, true])
})

test('a member who is not staff gets nowhere, and a form from another site is refused', async () => {
  const other = await locked(await w.member())
  assert.equal((await enter(other, other.codes[0])).status, 401)
  assert.equal((await page('/', { cookie: `desk=${other.token}` })).to, '/sign-in')
  const { id } = await reported()
  assert.equal((await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'nothing' }, origin: 'https://bad.test' })).status, 403)
  assert.equal((await w.owner.query('select closed_at from app.reports where id = $1', [id])).rows[0].closed_at, null)
  await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'nothing' } })
})

test('a report shows what was said, safely, and opening it is written down first', async () => {
  const { id, about } = await reported()
  await about.me('PUT', '/me/photo?small=200', { raw: Buffer.concat([webp(1000).subarray(0, 0), webp(200), webp(1000)]) })
  assert.match((await page('/', { cookie: boss.cookie })).text, /Fake profile/)
  const before = (await audit('open')).length
  const { text } = await page(`/report/${id}`, { cookie: boss.cookie })
  const [last] = (await audit('open')).slice(before)
  assert.deepEqual([last.who, last.report, last.about], [boss.id, id, about.id])
  assert.match(text, /Bonjou/)
  assert.match(text, /&lt;script&gt;alert\(1\)/)
  assert.doesNotMatch(text, /<script|<b>Nadia/)
  assert.match(text, /Li &amp; li menm/)
  assert.doesNotMatch(text, /1995/)
  assert.equal((await page(`/report/${randomUUID()}`, { cookie: boss.cookie })).status, 404)
  assert.equal((await page('/report/nothing', { cookie: boss.cookie })).status, 404)
})

test('closing without action keeps the account, moves the report to done, and cannot be done twice', async () => {
  const { id, about } = await reported()
  assert.equal((await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'nothing', note: 'Pa gen anyen' } })).to, '/')
  assert.match((await page('/?done=1', { cookie: boss.cookie })).text, new RegExp(id))
  assert.doesNotMatch((await page('/', { cookie: boss.cookie })).text, new RegExp(id))
  assert.equal((await about.me('GET', '/me')).status, 200)
  assert.equal((await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'hold', sure: 'yes' } })).to, `/report/${id}`)
  assert.equal((await about.me('GET', '/me')).status, 200)
})

test('suspending asks first, signs the person out, hides them, keeps them out, and can be lifted', async () => {
  const { id, by, about } = await reported('underage', { name: 'Nadia' })
  const asked = await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'hold', note: 'Twò jèn' } })
  assert.match(asked.text, /Suspend Nadia\?/)
  assert.equal((await about.me('GET', '/me')).status, 200)
  const phone = await w.listen(about, 1)
  await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'hold', note: 'Twò jèn', sure: 'yes' } })
  assert.equal((await about.me('GET', '/me')).status, 401)
  phone.close()
  const again = (path, body) => w.ask('POST', path, { body, ip: '10.8.0.1' })
  assert.deepEqual((await again('/auth/sign-in', { email: about.email, password: about.password })).said, { reason: 'held' })
  assert.deepEqual((await again('/auth/sign-in', { email: about.email, password: 'not the password' })).said, { reason: 'wrong' })
  assert.equal((await again('/auth/join', { email: about.email, password: 'a good password' })).status, 403)
  assert.equal((await by.me('GET', `/members/${about.id}`)).status, 404)
  assert.equal((await by.me('POST', `/chats/${about.id}/messages`, { body: { id: randomUUID(), text: 'Alo' } })).status, 403)
  assert.equal((await audit('hold'))[0].more, 'Twò jèn')
  await page(`/report/${id}/free`, { cookie: boss.cookie, form: { note: 'Kat idantite montre 24 an' } })
  assert.equal((await again('/auth/sign-in', { email: about.email, password: about.password })).status, 200)
  assert.equal((await by.me('GET', `/members/${about.id}`)).status, 200)
})

test('someone who left before the decision cannot come back with the same email', async () => {
  const { id, about } = await reported('fake', { name: 'Marie' })
  assert.equal((await about.me('POST', '/me/leave')).status, 200)
  assert.match((await page(`/report/${id}`, { cookie: boss.cookie })).text, /Left/)
  await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'hold', sure: 'yes' } })
  assert.deepEqual((await w.ask('POST', '/auth/join', { body: { email: about.email, password: 'a good password' }, ip: '10.8.0.2' })).said, { reason: 'held' })
})

test('staff cannot be suspended by a report', async () => {
  const by = await w.member()
  await w.meet([by, boss])
  const id = randomUUID()
  await by.me('PUT', `/reports/${id}`, { body: { about: boss.id, harm: 'other', words: 'x', withChat: false } })
  await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'hold', sure: 'yes' } })
  assert.equal((await boss.me('GET', '/me')).status, 200)
  await page(`/report/${id}/close`, { cookie: boss.cookie, form: { do: 'nothing' } })
})

test('the page itself has no way around the log', async () => {
  for (const words of ['select * from app.reports', 'select * from app.messages', 'select * from app.audit', 'select email from app.members', 'delete from app.audit', "insert into app.staff values (gen_random_uuid(), 'admin')"]) {
    await assert.rejects(w.desks.ask(words), { code: '42501' }, words)
  }
  await assert.rejects(w.desks.ask("select app.review_open('\\x00', $1)", [randomUUID()]), { code: 'VN401' })
  await assert.rejects(w.owner.query("update app.audit set did = 'log'"), /only grows/)
  await assert.rejects(w.owner.query('delete from app.audit'), /only grows/)
  assert.match((await page('/log', { cookie: boss.cookie })).text, /suspended an account/)
})

test('a quiet half hour, twelve hours, signing out or losing access ends it', async () => {
  const push = (what) => w.owner.query(`update app.desks set ${what}`)
  await push("seen_at = now() - interval '31 minutes'")
  assert.equal((await page('/', { cookie: boss.cookie })).to, '/sign-in')
  await push("seen_at = now(), made_at = now() - interval '13 hours'")
  assert.equal((await page('/', { cookie: boss.cookie })).to, '/sign-in')
  await push('made_at = now()')
  assert.equal((await page('/', { cookie: boss.cookie })).status, 200)
  await page('/sign-out', { cookie: boss.cookie, form: {} })
  assert.equal((await page('/', { cookie: boss.cookie })).to, '/sign-in')
  const next = await enter(boss, boss.codes[2])
  assert.equal((await page('/', { cookie: next.cookie })).status, 200)
  await staff(w.ownerUrl, 'remove', boss.email)
  assert.equal((await page('/', { cookie: next.cookie })).to, '/sign-in')
  assert.deepEqual(w.troubles, [])
})
