import { createHash, createHmac, randomBytes, randomInt, timingSafeEqual } from 'node:crypto'

const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'
const PLAIN = 'abcdefghjkmnpqrstuvwxyz23456789'
const PERIOD = 30
const TRIES = 5
const DAY = 24 * 60
export const SESSIONS = 5

export function newSecret() {
  let bits = ''
  for (const byte of randomBytes(20)) bits += byte.toString(2).padStart(8, '0')
  return bits.match(/.{5}/g).map((five) => LETTERS[parseInt(five, 2)]).join('')
}

export function codeAt(secret, step, digits = 6) {
  const bits = [...secret].map((letter) => LETTERS.indexOf(letter).toString(2).padStart(5, '0')).join('')
  const key = Buffer.from(bits.match(/.{8}/g).map((eight) => parseInt(eight, 2)))
  const count = Buffer.alloc(8)
  count.writeBigUInt64BE(BigInt(step))
  const hash = createHmac('sha1', key).update(count).digest()
  const from = hash[19] & 15
  return String((hash.readUInt32BE(from) & 0x7fffffff) % 10 ** digits).padStart(digits, '0')
}

const same = (a, b) => a.length === b.length && timingSafeEqual(Buffer.from(a), Buffer.from(b))
const hashed = (uid, code) => createHash('sha256').update(`${uid}:${code}`).digest('hex')
const tidy = (code) => String(code ?? '').toLowerCase().replace(/[^a-z0-9]/g, '')

export function match(secret, given, now, after = 0) {
  const step = Math.floor(now / 1000 / PERIOD)
  const code = tidy(given)
  return [step - 1, step, step + 1].find((one) => one > after && same(codeAt(secret, one), code)) ?? null
}

export function newCodes(uid) {
  const codes = Array.from({ length: 8 }, () => {
    const code = Array.from({ length: 10 }, () => PLAIN[randomInt(PLAIN.length)]).join('')
    return `${code.slice(0, 5)}-${code.slice(5)}`
  })
  return { codes, kept: codes.map((code) => hashed(uid, tidy(code))) }
}

export function answer(uid, lock, given, now) {
  if ((lock.until ?? 0) > now) return { reply: { wait: Math.ceil((lock.until - now) / 60000) }, change: null }
  const step = match(lock.secret, given, now, lock.used ?? 0)
  const spare = step == null ? hashed(uid, tidy(given)) : null
  if (step != null || (lock.codes ?? []).includes(spare)) {
    const change = { wrong: 0, until: 0, turns: 0 }
    if (step != null) change.used = step
    else change.codes = lock.codes.filter((one) => one !== spare)
    return { reply: { done: true }, change }
  }
  const wrong = (lock.wrong ?? 0) + 1
  if (wrong < TRIES) return { reply: { left: TRIES - wrong }, change: { wrong } }
  const turns = (lock.turns ?? 0) + 1
  const wait = Math.min(15 * 2 ** (turns - 1), DAY)
  return { reply: { wait }, change: { wrong: 0, turns, until: now + wait * 60000 } }
}
