import pg from 'pg'
import { WebSocketServer } from 'ws'

const BEAT = 30_000
const MOST = 5

export function live({ url, server, whose, note }) {
  const members = new Map()
  const socketServer = new WebSocketServer({ noServer: true, maxPayload: 1024 })
  let client
  let closed = false
  let ready = false

  async function listen() {
    if (closed) return
    client = new pg.Client({ connectionString: url, keepAlive: true })
    client.on('notification', ({ payload }) => {
      const { to, chat, gone } = JSON.parse(payload)
      to.forEach((id, n) => members.get(id)?.forEach((one) => {
        if (gone) one.close(4401, 'out')
        else one.send(JSON.stringify({ chat: chat[n] ?? chat[0] }))
      }))
    })
    const again = () => {
      ready = false
      client?.removeAllListeners()
      client?.on('error', () => {})
      client?.end().catch(() => {})
      if (!closed) setTimeout(listen, 1000)
    }
    client.once('error', again)
    client.once('end', again)
    try {
      await client.connect()
      await client.query('listen live')
      ready = true
      for (const sockets of members.values()) for (const one of sockets) one.send('{"again":true}')
    } catch (error) {
      note(error)
      again()
    }
  }

  server.on('upgrade', async (request, socket, head) => {
    socket.on('error', () => socket.destroy())
    const no = (status) => socket.end(`HTTP/1.1 ${status}\r\nConnection: close\r\n\r\n`)
    if (new URL(request.url, 'http://x').pathname !== '/v1/live') return no('404 Not Found')
    try {
      const me = await whose(request.headers.authorization)
      if (!me?.passed || !me.confirmed) return no('401 Unauthorized')
      if ((members.get(me.id)?.size ?? 0) >= MOST) return no('429 Too Many Requests')
      socketServer.handleUpgrade(request, socket, head, (one) => {
        one.alive = true
        const mine = members.get(me.id) ?? new Set()
        members.set(me.id, mine.add(one))
        one.on('pong', () => { one.alive = true })
        one.on('error', () => one.terminate())
        one.on('close', () => {
          mine.delete(one)
          if (mine.size === 0 && members.get(me.id) === mine) members.delete(me.id)
        })
        one.send('{"open":true}')
      })
    } catch (error) {
      note(error)
      no('503 Service Unavailable')
    }
  })

  const beat = setInterval(() => {
    for (const sockets of members.values()) {
      for (const one of sockets) {
        if (!one.alive) { one.terminate(); continue }
        one.alive = false
        one.ping()
      }
    }
  }, BEAT)

  return {
    start: listen,
    ready: () => ready,
    count: () => [...members.values()].reduce((sum, one) => sum + one.size, 0),
    async close() {
      closed = true
      clearInterval(beat)
      for (const sockets of members.values()) for (const one of sockets) one.close(1001)
      socketServer.close()
      await client?.end().catch(() => {})
    },
  }
}
