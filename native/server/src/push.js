import { createSign } from 'node:crypto'

const part = (value) => Buffer.from(JSON.stringify(value)).toString('base64url')

export function push({ account, url }) {
  const key = account ? JSON.parse(account) : null
  if (!key && !url) return null
  const target = url ?? `https://fcm.googleapis.com/v1/projects/${key.project_id}/messages:send`
  let pass = { word: '', until: 0 }

  async function bearer() {
    if (!key) return 'none'
    if (pass.until > Date.now()) return pass.word
    const now = Math.floor(Date.now() / 1000)
    const claim = `${part({ alg: 'RS256', typ: 'JWT' })}.${part({
      iss: key.client_email, scope: 'https://www.googleapis.com/auth/firebase.messaging', aud: key.token_uri, iat: now, exp: now + 3600,
    })}`
    const answer = await fetch(key.token_uri, {
      method: 'POST', signal: AbortSignal.timeout(10_000),
      body: new URLSearchParams({
        grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
        assertion: `${claim}.${createSign('RSA-SHA256').update(claim).sign(key.private_key, 'base64url')}`,
      }),
    })
    if (!answer.ok) throw new Error(`push sign-in ${answer.status}`)
    const got = await answer.json()
    pass = { word: got.access_token, until: Date.now() + (got.expires_in - 300) * 1000 }
    return pass.word
  }

  return async (token, to, chat) => {
    const answer = await fetch(target, {
      method: 'POST', signal: AbortSignal.timeout(10_000),
      headers: { authorization: `Bearer ${await bearer()}`, 'content-type': 'application/json' },
      body: JSON.stringify({ message: { token, data: { to, chat }, android: { priority: 'HIGH', ttl: '86400s', collapse_key: 'messages' } } }),
    })
    const said = await answer.json().catch(() => ({}))
    if (answer.ok) return true
    if (answer.status === 404 || said.error?.details?.some((one) => one.errorCode === 'UNREGISTERED')) return false
    throw new Error(`push ${answer.status}`)
  }
}
