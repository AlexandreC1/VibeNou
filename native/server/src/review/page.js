const map = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }

class Raw {
  constructor(text) { this.text = text }
  toString() { return this.text }
}

const put = (value) => value == null || value === false ? '' : Array.isArray(value) ? value.map(put).join('') : value instanceof Raw ? value.text : String(value).replace(/[&<>"']/g, (one) => map[one])

export const html = (parts, ...values) => new Raw(parts.reduce((all, part, n) => all + put(values[n - 1]) + part))

const day = new Intl.DateTimeFormat('en-GB', { timeZone: 'America/Port-au-Prince', day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })
export const when = (at) => html`<time datetime="${at}">${day.format(new Date(at))}</time>`

export const HARMS = {
  spam: 'Asking for money or selling', harassment: 'Insults or threats', inappropriate: 'Inappropriate photo or words',
  fake: 'Fake profile', underage: 'Seems to be under 18', other: 'Something else',
}
export const OUTCOMES = { nothing: 'Closed, no action', held: 'Account suspended' }
const DID = {
  'sign-in': 'signed in', wrong: 'sign-in refused', 'sign-out': 'signed out', list: 'looked at the list', open: 'opened a report', log: 'read this log',
  close: 'closed a report with no action', hold: 'suspended an account', free: 'lifted a suspension', grant: 'was given access', remove: 'lost access',
}

function frame(title, body, me) {
  return `<!doctype html>${html`<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow"><meta name="color-scheme" content="light dark"><title>${title}, VibeNou reports</title><link rel="stylesheet" href="/style.css"></head>
<body>${me && html`<header><nav aria-label="Pages"><a href="/">Reports</a><a href="/log">Log</a></nav><form method="post" action="/sign-out"><button class="link">Sign out</button></form></header>`}
<main>${body}</main></body></html>`}`
}

const wrong = (text) => text && html`<p class="wrong" role="alert">${text}</p>`

export const signIn = (problem, email) => frame('Sign in', html`<h1>VibeNou reports</h1>
<p class="quiet">Only for the people who look after VibeNou. Everything opened here is written down.</p>
<form method="post" action="/sign-in" class="fields">${wrong(problem)}
<label>Email<input name="email" type="email" autocomplete="username" required maxlength="254" value="${email}"></label>
<label>Password<input name="password" type="password" autocomplete="current-password" required maxlength="200"></label>
<label>Code from your authenticator app<input name="code" inputmode="numeric" autocomplete="one-time-code" required maxlength="40"></label>
<button>Sign in</button></form>`)

const more = (path, page, full) => (page > 0 || full) && html`<nav class="pages" aria-label="More">${page > 0 && html`<a href="${path}page=${page - 1}">Newer</a>`}${full && html`<a href="${path}page=${page + 1}">Next</a>`}</nav>`

export function list(me, rows, done, page, size) {
  const shown = rows.slice(0, size)
  return frame(done ? 'Done' : 'Waiting', html`<h1>Reports</h1>
<nav class="tabs" aria-label="Which reports"><a href="/" ${!done && html`aria-current="page"`}>Waiting</a><a href="/?done=1" ${done && html`aria-current="page"`}>Done</a></nav>
${shown.length ? html`<ul class="reports">${shown.map((one) => html`<li><a href="/report/${one.id}"><strong>${HARMS[one.harm]}</strong>
<span class="words">${one.words}</span>
<span class="quiet">About ${one.about_name || 'someone without a profile'}${one.about_left && ', who left'}${one.held && ', suspended'}. ${when(done ? one.closed_at : one.at)}</span>
${one.others > 0 && html`<span class="many">${one.others} other ${one.others === 1 ? 'report' : 'reports'} about this person</span>`}${done && html`<span class="quiet">${OUTCOMES[one.outcome]}</span>`}</a></li>`)}</ul>`
    : html`<p class="empty">${page > 0 ? 'Nothing more.' : done ? 'No report has been closed yet.' : 'No report is waiting.'}</p>`}
${more(done ? '/?done=1&' : '/?', page, rows.length > size)}`, me)
}

export function report(me, one, photo, problem) {
  const { about, by } = one
  const names = { [about.id]: about.name || 'Reported person', [by.id]: by.name || 'Person reporting' }
  const facts = [
    ['Email', about.email], ['Age', about.age], ['From', about.from], ['Lives in', about.livesIn],
    ['Joined', about.joinedAt && when(about.joinedAt)], ['Left', about.leftAt && when(about.leftAt)], ['Suspended', about.heldAt && when(about.heldAt)],
  ].filter(([, value]) => value)
  return frame(HARMS[one.harm], html`<p><a href="${one.closedAt ? '/?done=1' : '/'}">All reports</a></p>
<h1>${HARMS[one.harm]}</h1><p class="quiet">Sent ${when(one.at)} by ${by.name || 'someone who left'}${by.sent > 1 && html`, who has sent ${by.sent} reports`}</p>
${wrong(problem)}
<section><h2>What they wrote</h2><blockquote>${one.words}</blockquote></section>
<section><h2>The chat they shared</h2>${one.lines.length ? html`<ol class="chat">${one.lines.map((line) => html`<li class="${line.by === about.id ? 'them' : 'they'}"><span class="quiet">${names[line.by]}, ${when(line.at)}</span><p>${line.text}</p></li>`)}</ol>`
    : html`<p class="quiet">They sent the report without the chat, or there was none.</p>`}</section>
<section><h2>Reported person: ${about.name || 'no profile'}</h2>${photo && html`<img src="${photo}" alt="Profile photo of ${about.name}" width="240">`}
<dl>${facts.map(([name, value]) => html`<div><dt>${name}</dt><dd>${value}</dd></div>`)}</dl>
${about.moments?.length > 0 && html`<h3>Answers on the profile</h3><ul class="plain">${about.moments.map((moment) => html`<li>${moment.answer}</li>`)}</ul>`}
${one.others.length > 0 && html`<h3>Other reports about this person</h3><ul class="plain">${one.others.map((other) => html`<li><a href="/report/${other.id}">${HARMS[other.harm]}</a>, ${when(other.at)}${other.outcome ? html`. ${OUTCOMES[other.outcome]}` : '. Waiting'}</li>`)}</ul>`}</section>
${one.closedAt ? html`<section><h2>${OUTCOMES[one.outcome]}</h2><p class="quiet">${when(one.closedAt)}</p>${one.note && html`<p>${one.note}</p>`}
${(about.heldAt || (about.leftAt && one.outcome === 'held')) && html`<form method="post" action="/report/${one.id}/free" class="fields"><label>Why lift it?<textarea name="note" rows="2" maxlength="1000" required></textarea></label><button class="plain-button">Lift the suspension</button></form>`}</section>`
    : html`<section><h2>Decide</h2><form method="post" action="/report/${one.id}/close" class="fields"><label>Note for the log<textarea name="note" rows="3" maxlength="1000"></textarea></label>
<button name="do" value="nothing" class="plain-button">Close, no action</button>${about.staff ? html`<p class="quiet">This person looks after VibeNou, so remove their access before suspending them.</p>` : html`<button name="do" value="hold">Suspend this account</button>
<p class="quiet">Suspending signs them out everywhere, hides them from everyone and stops them from joining again with this email. You can lift it later.</p>`}</form></section>`}`, me)
}

export const sure = (me, one, note) => frame('Suspend?', html`<h1>Suspend ${one.about.name || 'this account'}?</h1>
<p>${one.about.email} will be signed out everywhere, hidden from everyone and unable to join again. You can lift it later.</p>
<form method="post" action="/report/${one.id}/close" class="fields"><input type="hidden" name="note" value="${note}"><input type="hidden" name="sure" value="yes"><button name="do" value="hold">Suspend the account</button></form><p class="pages"><a href="/report/${one.id}">Go back</a></p>`, me)

export const log = (me, rows, page, size) => frame('Log', html`<h1>Log</h1><p class="quiet">Every sign-in, every page opened and every decision, for 12 months. Nobody can change it from here.</p>
<ul class="log">${rows.slice(0, size).map((one) => html`<li>${when(one.at)}<p>${one.did === 'grant' || one.did === 'remove' ? html`${one.about_email} ${DID[one.did]} from the server` : html`${one.who_email} ${DID[one.did]}${one.about_email && html` about ${one.about_email}`}`}${one.report && html`. <a href="/report/${one.report}">See it</a>`}</p>${one.more && one.did !== 'list' && html`<p class="quiet">${one.more}</p>`}</li>`)}</ul>
${more('/log?', page, rows.length > size)}`, me)

export const none = (me) => frame('Not here', html`<h1>There is nothing here</h1><p><a href="/">All reports</a></p>`, me)
export const broken = () => frame('Not working', html`<h1>That did not work</h1><p>Nothing was changed. Try again in a moment.</p><p><a href="/">All reports</a></p>`)
