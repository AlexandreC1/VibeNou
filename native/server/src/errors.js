export class No extends Error {
  constructor(status, reason, more) {
    super(reason)
    this.statusCode = status
    this.reason = reason
    this.more = more
  }
}

const known = { VN401: 401, VN403: 403, VN404: 404, VN409: 409 }

export const refusal = (error) => (known[error.code] ? new No(known[error.code], error.message) : null)
