import { argon2, createCipheriv, createDecipheriv, createHash, createHmac, randomBytes, randomInt, timingSafeEqual } from 'node:crypto'
import { promisify } from 'node:util'

const COST = { memory: 19456, passes: 2, parallelism: 1, tagLength: 32 }
const derive = promisify(argon2)
const work = (message, nonce) => turn(() => derive('argon2id', { message, nonce, ...COST }))
let running = 0
const line = []

async function turn(work) {
  if (running >= 2) await new Promise((go) => line.push(go))
  running++
  try {
    return await work()
  } finally {
    running--
    line.shift()?.()
  }
}

export const token = () => randomBytes(32).toString('base64url')
export const hashed = (text) => createHash('sha256').update(text).digest()

export const digits = () => String(randomInt(1_000_000)).padStart(6, '0')

export async function lockAway(password) {
  const salt = randomBytes(16)
  return `a1$${salt.toString('base64')}$${(await work(password, salt)).toString('base64')}`
}

export async function opens(password, kept) {
  const [, salt, wanted] = (kept || `a1$${Buffer.alloc(16).toString('base64')}$${Buffer.alloc(32).toString('base64')}`).split('$')
  const got = await work(password, Buffer.from(salt, 'base64'))
  return timingSafeEqual(got, Buffer.from(wanted, 'base64')) && !!kept
}

export function keeper(secret) {
  const key = createHash('sha256').update(`seal:${secret}`).digest()
  const other = createHash('sha256').update(`mark:${secret}`).digest()
  return {
    mark: (text) => createHmac('sha256', other).update(text).digest(),
    seal(text, as = 'base64') {
      const nonce = randomBytes(12)
      const cipher = createCipheriv('aes-256-gcm', key, nonce)
      const whole = Buffer.concat([nonce, cipher.update(text, 'utf8'), cipher.final(), cipher.getAuthTag()])
      return as ? whole.toString(as) : whole
    },
    open(sealed) {
      const whole = Buffer.isBuffer(sealed) ? sealed : Buffer.from(sealed, 'base64')
      const cipher = createDecipheriv('aes-256-gcm', key, whole.subarray(0, 12))
      cipher.setAuthTag(whole.subarray(-16))
      return Buffer.concat([cipher.update(whole.subarray(12, -16)), cipher.final()]).toString('utf8')
    },
  }
}
