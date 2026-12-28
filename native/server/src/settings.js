import { readFileSync } from 'node:fs'

const secret = (name, env) => env[`${name}_FILE`] ? readFileSync(env[`${name}_FILE`], 'utf8').trim() : env[name]

export function settings(env = process.env) {
  const need = (name) => {
    const value = secret(name, env)
    if (!value) throw new Error(`${name} is missing`)
    return value
  }
  return {
    port: Number(env.PORT ?? 8080),
    host: env.HOST ?? '0.0.0.0',
    key: need('SECRET_KEY'),
    database: need('DATABASE_URL'),
    desk: secret('DESK_URL', env),
    connections: Number(env.DATABASE_CONNECTIONS ?? 10),
    bucket: {
      inside: need('BUCKET_URL'),
      outside: env.BUCKET_PUBLIC_URL || need('BUCKET_URL'),
      name: env.BUCKET_NAME ?? 'vibenou-photos',
      region: env.BUCKET_REGION ?? 'auto',
      key: need('BUCKET_KEY'),
      secret: need('BUCKET_SECRET'),
    },
    mail: { url: secret('MAIL_URL', env), from: env.MAIL_FROM ?? 'VibeNou <noreply@localhost>' },
    push: { account: secret('PUSH_ACCOUNT', env), url: env.PUSH_URL },
    proxies: Number(env.PROXIES ?? 1),
    quiet: env.QUIET === '1',
  }
}
