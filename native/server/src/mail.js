import { createTransport } from 'nodemailer'
import { keeper } from './words.js'

const WORDS = {
  ht: {
    confirm: ['Kòd pou konfime imèl ou', 'Tape kòd sa a nan VibeNou pou konfime adrès imèl ou:', 'Si se pa ou ki te louvri yon kont VibeNou, ou pa bezwen fè anyen.'],
    reset: ['Kòd pou chanje modpas ou', 'Tape kòd sa a nan VibeNou pou chwazi yon nouvo modpas:', 'Si se pa ou ki te mande sa, ou pa bezwen fè anyen. Modpas ou pa chanje.'],
    rest: 'Li bon pandan 10 minit. Pa bay pèsonn li.',
  },
  fr: {
    confirm: ['Votre code pour confirmer votre e-mail', 'Tapez ce code dans VibeNou pour confirmer votre adresse e-mail :', "Si vous n'avez pas ouvert de compte VibeNou, vous n'avez rien à faire."],
    reset: ['Votre code pour changer de mot de passe', 'Tapez ce code dans VibeNou pour choisir un nouveau mot de passe :', "Si vous n'avez rien demandé, vous n'avez rien à faire. Votre mot de passe n'a pas changé."],
    rest: 'Il est valable 10 minutes. Ne le donnez à personne.',
  },
  en: {
    confirm: ['Your code to confirm your email', 'Type this code in VibeNou to confirm your email address:', "If you didn't open a VibeNou account, you don't need to do anything."],
    reset: ['Your code to change your password', 'Type this code in VibeNou to choose a new password:', "If you didn't ask for this, you don't need to do anything. Your password hasn't changed."],
    rest: 'It works for 10 minutes. Never give it to anyone.',
  },
}

export function mailer({ url, from }, key) {
  if (!url) return null
  const post = createTransport(url, { from })
  const safe = keeper(key)
  return ({ to, kind, code, tongue }) => {
    const words = WORDS[tongue] ?? WORDS.ht
    const [subject, start, end] = words[kind]
    return post.sendMail({ to, subject, text: `${start}\n\n${safe.open(code)}\n\n${words.rest}\n\n${end}\n\nVibeNou\n` })
  }
}

export function warner({ url, from, alert }) {
  if (!url || !alert) return null
  const post = createTransport(url, { from })
  return ({ what, words }) => post.sendMail({ to: alert, subject: `VibeNou server: ${what}`, text: `${words}\n` })
}
