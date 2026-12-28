export const envelope = (token, to, from) => ({
  token,
  data: { to, chat: from },
  android: { priority: 'high', ttl: 24 * 60 * 60 * 1000, collapseKey: 'messages' },
})
