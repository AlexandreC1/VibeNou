import { randomBytes } from 'node:crypto'
import { No } from './errors.js'

export const LINK_SECONDS = 300
const CARD = 300_000
const SMALL = 20_000
const text = (max, min = 0) => ({ type: 'string', maxLength: max, minLength: min })
const plain = (words) => words.normalize('NFD').replace(/\p{M}/gu, '').trim().toLowerCase()
const isPicture = (bytes) => (bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff)
  || (bytes.subarray(0, 4).toString('latin1') === 'RIFF' && bytes.subarray(8, 12).toString('latin1') === 'WEBP')
const typeOf = (bytes) => (bytes[0] === 0xff ? 'image/jpeg' : 'image/webp')

export const CARD_FIELDS = 'member_id as id, name, app.age_of(member_id) as age, comes_from as "from", lives_in as "livesIn", interests, moments, photo_hidden as "photoHidden", photo is not null as "hasPhoto"'
export const DAY = "(now() at time zone 'America/Port-au-Prince')::date"

export function profiles(app, { db, bucket, limit }) {
  const links = (key) => ({ card: bucket.link(`${key}/card`, LINK_SECONDS), small: bucket.link(`${key}/small`, LINK_SECONDS) })

  app.get('/v1/me', { config: { half: true } }, async (request) => {
    const { id, email, confirmed, passed, lock } = request.me
    if (!passed) return { id, email, confirmed, step: true, passed }
    const [mine, profile] = await db.as(id, async (ask) => [
      (await ask('select born, gender, seeking, language from app.members where id = $1', [id]))[0],
      (await ask(`select ${CARD_FIELDS} from app.profiles where member_id = $1`, [id]))[0],
    ])
    return { id, email, confirmed, step: lock, passed, ...mine, profile: profile ?? null }
  })

  app.put('/v1/me/profile', {
    schema: {
      body: {
        type: 'object', additionalProperties: false, required: ['name', 'born', 'gender', 'livesIn', 'photoHidden'],
        properties: {
          name: text(50, 1), born: { type: 'string', format: 'date' }, from: text(60), livesIn: text(60),
          gender: { type: 'string', enum: ['female', 'male'] }, seeking: { type: ['string', 'null'], enum: ['female', 'male', null] },
          language: { type: 'string', enum: ['ht', 'fr', 'en'] }, photoHidden: { type: 'boolean' },
          interests: { type: 'array', maxItems: 20, items: text(40, 1) },
          moments: {
            type: 'array', maxItems: 9,
            items: { type: 'object', additionalProperties: false, required: ['prompt', 'answer'], properties: { prompt: text(40, 1), answer: text(160, 1) } },
          },
        },
      },
    },
  }, async (request) => {
    const { id } = request.me
    const one = request.body
    const from = one.from ?? ''
    await db.as(id, async (ask) => {
      const [{ old }] = await ask(`select extract(year from age((now() at time zone 'America/Port-au-Prince')::date, $1::date))::int as old`, [one.born])
      if (old < 18 || old > 120) throw new No(400, old < 18 ? 'young' : 'shape')
      await ask('update app.members set gender = $2, seeking = $3, language = coalesce($4, language), born = $5, active_at = now() where id = $1',
        [id, one.gender, one.seeking ?? null, one.language ?? null, one.born])
      await ask(`insert into app.profiles (member_id, name, comes_from, lives_in, from_key, lives_key, interests, moments, photo_hidden)
        values ($1, $2, $3, $4, $5, $6, $7, $8, $9)
        on conflict (member_id) do update set name = excluded.name, comes_from = excluded.comes_from, lives_in = excluded.lives_in,
          from_key = excluded.from_key, lives_key = excluded.lives_key, interests = excluded.interests, moments = excluded.moments,
          photo_hidden = excluded.photo_hidden, updated_at = now()`,
      [id, one.name, from, one.livesIn, plain(from), plain(one.livesIn), one.interests ?? [], JSON.stringify(one.moments ?? []), one.photoHidden])
    })
    return {}
  })

  app.put('/v1/me/photo', { bodyLimit: CARD + SMALL, schema: { querystring: { type: 'object', required: ['small'], properties: { small: { type: 'integer', minimum: 100, maximum: SMALL } } } } }, async (request) => {
    const { id } = request.me
    const small = request.body?.subarray?.(0, request.query.small)
    const card = request.body?.subarray?.(request.query.small)
    if (!small || card.length > CARD || !isPicture(small) || !isPicture(card)) throw new No(400, 'picture')
    await limit(`photo:${id}`, '1 day', 20)
    const key = randomBytes(18).toString('base64url')
    await db.as(id, (ask) => ask("select app.post('erase', $1, '10 minutes')", [{ photo: key }]))
    await Promise.all([bucket.put(`${key}/card`, card, typeOf(card)), bucket.put(`${key}/small`, small, typeOf(small))])
    await db.as(id, async (ask) => {
      const [old] = await ask('select photo from app.profiles where member_id = $1 for update', [id])
      if (!old) throw new No(409, 'profile')
      await ask('update app.profiles set photo = $2, updated_at = now() where member_id = $1', [id, key])
      if (old.photo) await ask("select app.post('erase', $1)", [{ photo: old.photo }])
    })
    return links(key)
  })

  app.delete('/v1/me/photo', async (request) => {
    await db.as(request.me.id, async (ask) => {
      const [old] = await ask('select photo from app.profiles where member_id = $1 for update', [request.me.id])
      if (!old?.photo) return
      await ask('update app.profiles set photo = null, updated_at = now() where member_id = $1', [request.me.id])
      await ask("select app.post('erase', $1)", [{ photo: old.photo }])
    })
    return {}
  })

  async function cards(ask, ids) {
    if (ids.length === 0) return []
    const found = await ask(`select ${CARD_FIELDS}, (select row_to_json(o) from app.photo_of(member_id) o) as picture
      from app.profiles where member_id = any ($1)`, [ids])
    const by = new Map(found.map(({ picture, ...one }) => [one.id, {
      ...one, photo: { state: picture?.state ?? 'none', ...(picture?.key ? links(picture.key) : {}) },
    }]))
    return ids.map((id) => by.get(id)).filter(Boolean)
  }

  app.get('/v1/today', async (request) => {
    await limit(`today:${request.me.id}`, '1 hour', 120)
    return db.as(request.me.id, async (ask) => {
      const drawn = await ask(`select d as id, ${DAY} as day from app.draw(${DAY}, 5) d`)
      return { day: drawn[0]?.day ?? (await ask(`select ${DAY} as day`))[0].day, people: await cards(ask, drawn.map((one) => one.id)) }
    })
  })

  app.get('/v1/members/:id', async (request) => {
    const [found] = await db.as(request.me.id, (ask) => cards(ask, [request.params.id]))
    if (!found) throw new No(404, 'gone')
    return found
  })
}
