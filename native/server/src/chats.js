import { No } from './errors.js'

const PAGE = 50
const RFC = (field) => `to_char(${field} at time zone 'utc', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')`
const stamp = { type: 'string', pattern: '^\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d(\\.\\d{1,6})?Z$' }
const uuid = { type: 'string', format: 'uuid' }
const param = { type: 'object', properties: { id: uuid } }
const ROOM = `case when a = app.me() then b else a end as "otherId", last, last_by = app.me() as "lastMine", ${RFC('last_at')} as stamp,
  case when a = app.me() then unread_a else unread_b end as unread, first = app.me() as "mineFirst", answered, closed_by is not null as closed`

export function chats(app, { db, limit }) {
  const pair = 'a = least(app.me(), $1::uuid) and b = greatest(app.me(), $1::uuid)'

  app.get('/v1/chats', { schema: { querystring: { type: 'object', properties: { since: stamp, before: stamp } } } }, (request) => {
    const { since, before } = request.query
    return db.as(request.me.id, async (ask) => ({
      chats: await ask(`select ${ROOM} from (
          (select * from app.rooms where a = $1 and ($2::timestamptz is null or last_at > $2) and ($3::timestamptz is null or last_at < $3) order by last_at desc limit $4)
          union all
          (select * from app.rooms where b = $1 and ($2::timestamptz is null or last_at > $2) and ($3::timestamptz is null or last_at < $3) order by last_at desc limit $4)
        ) r order by last_at desc limit $4`, [request.me.id, since ?? null, before ?? null, PAGE]),
    }))
  })

  app.get('/v1/chats/:id', { schema: { params: param } }, (request) => db.as(request.me.id, async (ask) => {
    const [room] = await ask(`select ${ROOM} from app.rooms where ${pair}`, [request.params.id])
    if (!room) throw new No(404, 'none')
    return room
  }))

  app.get('/v1/chats/:id/messages', { schema: { params: param, querystring: { type: 'object', properties: { after: stamp, before: stamp } } } }, (request) => {
    const { after, before } = request.query
    return db.as(request.me.id, async (ask) => {
      const lines = await ask(`select l.id, l.from_a = (app.me() < $1::uuid) as mine, l.body as text, l.about, ${RFC('l.at')} as stamp
        from app.messages l where l.room_id = (select id from app.rooms where ${pair})
          and ($2::timestamptz is null or l.at > $2) and ($3::timestamptz is null or l.at < $3)
        order by l.at ${after ? 'asc' : 'desc'}, l.id limit ${PAGE}`, [request.params.id, after ?? null, before ?? null])
      return { lines: after ? lines : lines.reverse() }
    })
  })

  app.post('/v1/chats/:id/messages', {
    schema: {
      params: param,
      body: {
        type: 'object', additionalProperties: false, required: ['id', 'text'],
        properties: { id: uuid, text: { type: 'string', minLength: 1, maxLength: 2000 }, about: { type: ['string', 'null'], minLength: 1, maxLength: 40 } },
      },
    },
  }, async (request) => {
    const { id } = request.me
    await limit(`say:${id}`, '1 minute', 40)
    await limit(`says:${id}`, '1 day', 2000)
    if (request.body.text.trim() === '') throw new No(400, 'empty')
    const [said] = await db.as(id, (ask) => ask(`select ${RFC('at')} as stamp from app.say($1, $2, $3, $4)`,
      [request.params.id, request.body.id, request.body.text, request.body.about ?? null]))
    return said
  })

  app.post('/v1/chats/:id/read', { schema: { params: param } }, async (request) => {
    await db.as(request.me.id, (ask) => ask('select app.seen($1)', [request.params.id]))
    return {}
  })

  app.get('/v1/me/photo/grants/:id', { schema: { params: param } }, (request) => db.as(request.me.id, async (ask) => ({
    shown: (await ask('select 1 from app.shown where member_id = app.me() and viewer_id = $1', [request.params.id])).length > 0,
  })))
  app.put('/v1/me/photo/grants/:id', { schema: { params: param } }, async (request) => {
    await db.as(request.me.id, (ask) => ask('insert into app.shown (member_id, viewer_id) values (app.me(), $1) on conflict do nothing', [request.params.id]))
    return {}
  })
  app.delete('/v1/me/photo/grants/:id', { schema: { params: param } }, async (request) => {
    await db.as(request.me.id, (ask) => ask('delete from app.shown where member_id = app.me() and viewer_id = $1', [request.params.id]))
    return {}
  })

  app.get('/v1/left', (request) => db.as(request.me.id, async (ask) => ({
    people: await ask(`select member_id as id, name from app.left_members g where app.wrote(member_id) order by member_id limit 100`),
  })))

  app.get('/v1/blocks', (request) => db.as(request.me.id, async (ask) => ({
    people: await ask('select other_id as id, name from app.blocks where member_id = app.me() order by at desc limit 500'),
  })))
  app.put('/v1/blocks/:id', {
    schema: { params: param, body: { type: 'object', additionalProperties: false, properties: { name: { type: 'string', maxLength: 50 }, reason: { type: 'string', maxLength: 200 } } } },
  }, async (request) => {
    await db.as(request.me.id, (ask) => ask('select app.block($1, $2, $3)', [request.params.id, request.body?.name ?? '', request.body?.reason ?? '']))
    return {}
  })
  app.delete('/v1/blocks/:id', { schema: { params: param } }, async (request) => {
    await db.as(request.me.id, (ask) => ask('select app.unblock($1)', [request.params.id]))
    return {}
  })

  app.put('/v1/reports/:id', {
    schema: {
      params: param,
      body: {
        type: 'object', additionalProperties: false, required: ['about', 'harm', 'words'],
        properties: {
          about: uuid, harm: { type: 'string', enum: ['spam', 'harassment', 'inappropriate', 'fake', 'underage', 'other'] },
          words: { type: 'string', minLength: 1, maxLength: 500 }, withChat: { type: 'boolean' },
        },
      },
    },
  }, async (request) => {
    await limit(`report:${request.me.id}`, '1 day', 20)
    const { about, harm, words, withChat } = request.body
    await db.as(request.me.id, (ask) => ask('select app.report($1, $2, $3, $4, $5)', [request.params.id, about, harm, words, withChat === true]))
    return {}
  })

  app.put('/v1/devices/:id', {
    schema: {
      params: { type: 'object', properties: { id: { type: 'string', maxLength: 100 } } },
      body: { type: 'object', additionalProperties: false, required: ['token', 'system'], properties: { token: { type: 'string', minLength: 1, maxLength: 4096 }, system: { type: 'string', enum: ['android', 'ios'] } } },
    },
  }, async (request) => {
    await db.as(request.me.id, (ask) => ask(`insert into app.devices (member_id, id, token, system) values (app.me(), $1, $2, $3)
      on conflict (member_id, id) do update set token = excluded.token, system = excluded.system, at = now()`, [request.params.id, request.body.token, request.body.system]))
    return {}
  })
  app.delete('/v1/devices/:id', { config: { half: true } }, async (request) => {
    await db.as(request.me.id, (ask) => ask('delete from app.devices where member_id = app.me() and id = $1', [request.params.id]))
    return {}
  })
}
