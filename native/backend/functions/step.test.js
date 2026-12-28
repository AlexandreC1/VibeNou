import { test } from 'node:test'
import assert from 'node:assert/strict'
import { envelope } from './letter.js'
import { answer, codeAt, match, newCodes, newSecret } from './step.js'

const SECRET = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ'
const now = 1111111111000
const step = Math.floor(now / 30000)

test('codes match the published examples', () => {
  for (const [seconds, code] of [[59, '94287082'], [1111111109, '07081804'], [1234567890, '89005924'], [20000000000, '65353130']]) {
    assert.equal(codeAt(SECRET, Math.floor(seconds / 30), 8), code)
  }
})

test('a code works a little early or late, and only once', () => {
  assert.equal(match(SECRET, codeAt(SECRET, step), now), step)
  assert.equal(match(SECRET, codeAt(SECRET, step - 1), now), step - 1)
  assert.equal(match(SECRET, codeAt(SECRET, step + 2), now), null)
  assert.equal(match(SECRET, codeAt(SECRET, step), now, step), null)
  assert.equal(match(SECRET, '', now), null)
  assert.match(newSecret(), /^[A-Z2-7]{32}$/)
})

test('five wrong tries make the account wait, longer each time', () => {
  let lock = { on: true, secret: SECRET, codes: [] }
  const tries = (at) => [...Array(5)].map(() => {
    const { reply, change } = answer('nadia', lock, '000000', at)
    lock = { ...lock, ...change }
    return reply
  })
  assert.deepEqual(tries(now), [{ left: 4 }, { left: 3 }, { left: 2 }, { left: 1 }, { wait: 15 }])
  assert.deepEqual(answer('nadia', lock, codeAt(SECRET, step), now).reply, { wait: 15 })
  const later = now + 15 * 60000
  assert.deepEqual(tries(later).at(-1), { wait: 30 })
  const free = later + 30 * 60000
  assert.deepEqual(answer('nadia', lock, codeAt(SECRET, Math.floor(free / 30000)), free).reply, { done: true })
})

test('a spare code works once, for one person', () => {
  const { codes, kept } = newCodes('nadia')
  const lock = { on: true, secret: SECRET, codes: kept }
  assert.equal(new Set(codes).size, 8)
  assert.ok(!kept.includes(codes[0]))
  assert.ok(answer('ralph', lock, codes[0], now).reply.left)
  const { reply, change } = answer('nadia', lock, codes[0].toUpperCase().replace('-', ' '), now)
  assert.deepEqual([reply, change.codes.length], [{ done: true }, 7])
  assert.ok(answer('nadia', { ...lock, ...change }, codes[0], now).reply.left)
})

test('an alert leaves the server with no name and no words', () => {
  const { data, notification } = envelope('phone', 'nadia', 'ralph')
  assert.deepEqual([data, notification], [{ to: 'nadia', chat: 'ralph' }, undefined])
})
