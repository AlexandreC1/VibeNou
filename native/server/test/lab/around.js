import { createServer } from 'node:http'
import { createServer as listen } from 'node:net'

const letters = []
const knocks = []

listen((socket) => {
  let body = ''
  let inside = false
  let held = ''
  const say = (line) => socket.write(`${line}\r\n`)
  socket.on('error', () => {})
  say('220 lab')
  socket.on('data', (data) => {
    held += data
    for (let at = held.indexOf('\r\n'); at >= 0; at = held.indexOf('\r\n')) {
      const line = held.slice(0, at)
      held = held.slice(at + 2)
      if (inside) {
        if (line === '.') {
          inside = false
          const soft = body.replace(/=\r\n/g, '')
          letters.push({ to: /^To: (.*)$/m.exec(body)[1].trim(), code: /^(\d{6})\s*$/m.exec(soft)[1] })
          say('250 kept')
        } else body += `${line}\r\n`
      } else if (/^DATA/i.test(line)) { inside = true; body = ''; say('354 go') }
      else if (/^QUIT/i.test(line)) { say('221 bye'); socket.end() }
      else say('250 ok')
    }
  })
}).listen(2525)

createServer((request, response) => {
  let body = ''
  request.on('data', (part) => { body += part })
  request.on('end', () => {
    if (request.method === 'POST') {
      knocks.push(JSON.parse(body).message)
      return response.end('{}')
    }
    response.end(JSON.stringify(request.url === '/letters' ? letters : knocks))
  })
}).listen(2526)
console.log('ready')
