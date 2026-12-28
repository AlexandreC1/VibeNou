export async function prepareGarage({ admin, token, name, key, secret, room }) {
  const call = async (method, path, body) => {
    const answer = await fetch(`${admin}/v2/${path}`, {
      method, headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json' }, body: body && JSON.stringify(body), signal: AbortSignal.timeout(10_000),
    })
    const said = await answer.text()
    return { ok: answer.ok, status: answer.status, said: said && JSON.parse(said) }
  }
  const must = async (...what) => {
    const got = await call(...what)
    if (!got.ok) throw new Error(`garage ${what[1]} ${got.status} ${JSON.stringify(got.said)}`)
    return got.said
  }
  const layout = await must('GET', 'GetClusterLayout')
  if (layout.roles.length === 0) {
    const { nodes } = await must('GET', 'GetClusterStatus')
    await must('POST', 'UpdateClusterLayout', { roles: [{ id: nodes[0].id, zone: 'one', capacity: room, tags: [] }] })
    await must('POST', 'ApplyClusterLayout', { version: layout.version + 1 })
  }
  if (!(await call('GET', `GetKeyInfo?id=${key}`)).ok) await must('POST', 'ImportKey', { accessKeyId: key, secretAccessKey: secret, name: 'api' })
  const kept = await call('GET', `GetBucketInfo?globalAlias=${name}`)
  const { id } = kept.ok ? kept.said : await must('POST', 'CreateBucket', { globalAlias: name })
  await must('POST', 'AllowBucketKey', { bucketId: id, accessKeyId: key, permissions: { read: true, write: true, owner: false } })
}
