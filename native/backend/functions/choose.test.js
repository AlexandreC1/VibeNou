import { test } from 'node:test'
import assert from 'node:assert/strict'
import { choose, dayOf } from './choose.js'

const one = (id, more = {}) => ({
  id, gender: 'male', preferredGender: 'female', age: 30, from: 'Okap', livesIn: 'Miyami', interests: [], words: 0, verified: true, ...more,
})
const nadia = one('nadia', { gender: 'female', preferredGender: 'male', from: 'Okay', livesIn: 'Pòtoprens', interests: ['Konpa', 'Dance'] })
const nobody = { met: new Set(), blocked: new Set() }
const pick = (people, limits = nobody) => choose(nadia, people, limits, () => 0)

test('only people who want to meet each other', () => {
  assert.deepEqual(pick([
    one('fits'), one('both', { preferredGender: null }), one('other', { preferredGender: 'male' }), one('woman', { gender: 'female' }),
  ]).sort(), ['both', 'fits'])
})

test('never the same person, a blocked person, a minor or an unconfirmed account', () => {
  assert.deepEqual(pick(
    [one('nadia'), one('met'), one('blocked'), one('young', { age: 17 }), one('new', { verified: false }), one('ok')],
    { met: new Set(['met']), blocked: new Set(['blocked']) },
  ), ['ok'])
})

test('closest first, five at most', () => {
  const people = [...Array(8).keys()].map((n) => one(`p${n}`))
  people[6] = one('p6', { livesIn: 'potoprens', words: 2, interests: ['Konpa'] })
  const chosen = pick(people)
  assert.equal(chosen.length, 5)
  assert.equal(chosen[0], 'p6')
})

test('an empty day stays empty', () => assert.deepEqual(pick([]), []))

test('the day turns at midnight in Haiti', () => {
  assert.equal(dayOf(new Date('2026-12-29T04:30:00Z')), '2026-12-28')
  assert.equal(dayOf(new Date('2026-12-29T05:30:00Z')), '2026-12-29')
})
