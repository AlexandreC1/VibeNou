export const PER_DAY = 5
export const POOL = 60

export function dayOf(date) {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Port-au-Prince' }).format(date)
}

export function wants(preferredGender, gender) {
  return preferredGender == null || preferredGender === gender
}

export function choose(me, candidates, { met, blocked }, random = Math.random) {
  const mine = new Set(me.interests)
  return candidates
    .filter((one) =>
      one.id !== me.id && !met.has(one.id) && !blocked.has(one.id) && one.verified && one.age >= 18 &&
      wants(me.preferredGender, one.gender) && wants(one.preferredGender, me.gender))
    .map((one) => {
      const shared = one.interests.filter((interest) => mine.has(interest)).length
      const near = same(one.livesIn, me.livesIn) ? 2 : 0
      const roots = same(one.from, me.from) ? 1 : 0
      const spoken = one.words > 0 ? 2 : 0
      return { id: one.id, score: Math.min(shared, 3) + near + roots + spoken + random() }
    })
    .sort((a, b) => b.score - a.score)
    .slice(0, PER_DAY)
    .map((one) => one.id)
}

function same(a, b) {
  const plain = (text) => (text ?? '').normalize('NFD').replace(/\p{M}/gu, '').trim().toLowerCase()
  return plain(a) !== '' && plain(a) === plain(b)
}
