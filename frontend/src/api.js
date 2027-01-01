/** Error answer from the API. `fields` holds validation messages by field name. */
export class ApiError extends Error {
  constructor(status, message, fields) {
    super(message)
    this.status = status
    this.fields = fields || {}
  }
}

let onSessionExpired = () => {}
export const setSessionExpiredHandler = (handler) => { onSessionExpired = handler }

/** The JWT from login. sessionStorage survives a reload and is emptied when the tab closes. */
export const token = {
  get: () => sessionStorage.getItem('token'),
  set: (value) => sessionStorage.setItem('token', value),
  clear: () => sessionStorage.removeItem('token'),
}

async function request(method, path, body) {
  const headers = {}
  if (token.get()) headers.Authorization = `Bearer ${token.get()}`
  if (body) headers['Content-Type'] = 'application/json'

  let response, envelope
  try {
    response = await fetch(path, { method, headers, body: body && JSON.stringify(body) })
    envelope = await response.json()
  } catch {
    throw new ApiError(0, 'Cannot reach the bank server. Is the backend running?')
  }
  if (!response.ok) {
    // 401 on a request that carried a token: it has expired or is no longer valid.
    if (response.status === 401 && headers.Authorization) onSessionExpired()
    throw new ApiError(response.status, envelope.message || 'Something went wrong', envelope.data)
  }
  return envelope.data
}

export const api = {
  me: () => request('GET', '/api/auth/me'),
  login: (username, password) => request('POST', '/api/auth/login', { username, password }),
  register: (user) => request('POST', '/api/auth/register', user),

  accounts: () => request('GET', '/api/accounts'),
  account: (id) => request('GET', `/api/accounts/${id}`),
  openAccount: (details) => request('POST', '/api/accounts', details),
  updateAccount: (id, details) => request('PUT', `/api/accounts/${id}`, details),
  closeAccount: (id) => request('DELETE', `/api/accounts/${id}`),

  /** kind: deposit, withdraw or transfer. Amounts stay strings so no decimals are lost. */
  move: (kind, details) => request('POST', `/api/transactions/${kind}`, details),
  history: (id, filters) => {
    const query = new URLSearchParams(Object.entries(filters).filter(([, value]) => value))
    return request('GET', `/api/transactions/account/${id}/history?${query}`)
  },
}
