import { readFileSync } from 'node:fs'
import { bucket } from './bucket.js'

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
    database: secret('DATABASE_URL', env),
    desk: secret('DESK_URL', env),
    review: secret('REVIEW_URL', env),
    reviewSite: env.REVIEW_SITE,
    connections: Number(env.DATABASE_CONNECTIONS ?? 10),
    bucket: {
      inside: need('BUCKET_URL'),
      outside: env.BUCKET_PUBLIC_URL || need('BUCKET_URL'),
      name: env.BUCKET_NAME ?? 'vibenou-photos',
      region: env.BUCKET_REGION ?? 'auto',
      key: need('BUCKET_KEY'),
      secret: need('BUCKET_SECRET'),
    },
    mail: { url: secret('MAIL_URL', env), from: env.MAIL_FROM ?? 'VibeNou <noreply@localhost>', alert: env.ALERT_MAIL },
    push: { account: secret('PUSH_ACCOUNT', env), url: env.PUSH_URL },
    quiet: env.QUIET === '1',
  }
}

export function backupSettings(env = process.env) {
  const need = (name) => {
    if (!env[name]) throw new Error(`${name} is missing`)
    return env[name]
  }
  return {
    store: bucket({
      inside: need('BACKUP_URL'), outside: need('BACKUP_URL'), name: env.BACKUP_NAME ?? 'vibenou-backups', region: env.BACKUP_REGION ?? 'auto',
      key: need('BACKUP_ACCESS'), secret: need('BACKUP_ACCESS_SECRET'),
    }),
    secret: need('BACKUP_KEY'),
    url: env.OWNER_URL,
    spool: env.SPOOL ?? '/spool',
    days: Number(env.BACKUP_DAYS ?? 14),
  }
}
