export class No extends Error {
  constructor(status, reason, more) {
    super(reason)
    this.statusCode = status
    this.reason = reason
    this.more = more
  }
}

const known = { VN403: 403, VN409: 409 }

export const refusal = (error) => (known[error.code] ? new No(known[error.code], error.message) : null)
