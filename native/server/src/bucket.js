import { createHash, createHmac } from 'node:crypto'

const sha = (data) => createHash('sha256').update(data).digest('hex')
const mac = (key, data) => createHmac('sha256', key).update(data).digest()
const safe = (text) => encodeURIComponent(text).replace(/[!'()*]/g, (one) => `%${one.charCodeAt(0).toString(16).toUpperCase()}`)
const stamp = (at) => new Date(at).toISOString().replace(/[:-]|\.\d{3}/g, '')

export function bucket({ inside, outside, name, region, key, secret }) {
  const sign = (method, base, path, query, headers, payload, at) => {
    const time = stamp(at)
    const scope = `${time.slice(0, 8)}/${region}/s3/aws4_request`
    const names = Object.keys(headers).sort()
    const asked = Object.keys(query).sort().map((one) => `${safe(one)}=${safe(query[one])}`).join('&')
    const whole = [method, path, asked, ...names.map((one) => `${one}:${headers[one]}`), '', names.join(';'), payload].join('\n')
    const words = ['AWS4-HMAC-SHA256', time, scope, sha(whole)].join('\n')
    const signing = [time.slice(0, 8), region, 's3', 'aws4_request'].reduce((from, part) => mac(from, part), `AWS4${secret}`)
    return { asked, scope, signed: names.join(';'), signature: createHmac('sha256', signing).update(words).digest('hex') }
  }
  const pathOf = (object) => `/${[name, ...object.split('/')].filter(Boolean).map(safe).join('/')}`

  async function send(method, object, body, type, query = {}) {
    const at = Date.now()
    const payload = sha(body ?? '')
    const headers = { host: new URL(inside).host, 'x-amz-content-sha256': payload, 'x-amz-date': stamp(at) }
    if (type) headers['content-type'] = type
    const { asked, scope, signed, signature } = sign(method, inside, pathOf(object), query, headers, payload, at)
    const { host, ...rest } = headers
    return fetch(`${new URL(pathOf(object), inside)}${asked && `?${asked}`}`, {
      method, body, signal: AbortSignal.timeout(120_000),
      headers: { ...rest, authorization: `AWS4-HMAC-SHA256 Credential=${key}/${scope}, SignedHeaders=${signed}, Signature=${signature}` },
    })
  }

  return {
    async put(object, body, type) {
      const answer = await send('PUT', object, body, type)
      if (!answer.ok) throw new Error(`bucket put ${answer.status}`)
      await answer.arrayBuffer()
    },
    async drop(object) {
      const answer = await send('DELETE', object)
      if (!answer.ok && answer.status !== 404) throw new Error(`bucket delete ${answer.status}`)
      await answer.arrayBuffer()
    },
    async get(object) {
      const answer = await send('GET', object)
      if (!answer.ok) throw Object.assign(new Error(`bucket get ${answer.status}`), { status: answer.status })
      return Buffer.from(await answer.arrayBuffer())
    },
    async list(prefix) {
      const found = []
      let more
      do {
        const answer = await send('GET', '', undefined, undefined, { 'list-type': '2', prefix, ...(more && { 'continuation-token': more }) })
        const text = await answer.text()
        if (!answer.ok) throw new Error(`bucket list ${answer.status}`)
        for (const [, one] of text.matchAll(/<Contents>(.*?)<\/Contents>/gs)) {
          found.push({ name: /<Key>(.*?)<\/Key>/.exec(one)[1], size: Number(/<Size>(\d+)<\/Size>/.exec(one)[1]) })
        }
        more = /<NextContinuationToken>(.*?)<\/NextContinuationToken>/.exec(text)?.[1]
      } while (more)
      return found
    },
    async ready() {
      const answer = await send('GET', '')
      await answer.arrayBuffer()
      return answer.ok
    },
    link(object, seconds, at = Date.now()) {
      const query = {
        'X-Amz-Algorithm': 'AWS4-HMAC-SHA256',
        'X-Amz-Credential': `${key}/${stamp(at).slice(0, 8)}/${region}/s3/aws4_request`,
        'X-Amz-Date': stamp(at),
        'X-Amz-Expires': String(seconds),
        'X-Amz-SignedHeaders': 'host',
      }
      const { asked, signature } = sign('GET', outside, pathOf(object), query, { host: new URL(outside).host }, 'UNSIGNED-PAYLOAD', at)
      return `${new URL(pathOf(object), outside)}?${asked}&X-Amz-Signature=${signature}`
    },
  }
}
