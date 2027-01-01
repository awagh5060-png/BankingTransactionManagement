import { createContext, useContext, useEffect, useState } from 'react'
import { api, setSessionExpiredHandler, token } from './api'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

/** Knows who is logged in. The login itself is the JWT kept by api.js. */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [startError, setStartError] = useState('')

  // The server keeps no session, so forgetting the token is the whole logout.
  const logout = () => {
    token.clear()
    setUser(null)
  }

  useEffect(() => {
    setSessionExpiredHandler(logout)
    if (!token.get()) {
      setLoading(false)
      return
    }
    api.me()
      .then(setUser)
      .catch((error) => { if (error.status !== 401) setStartError(error.message) })
      .finally(() => setLoading(false))
  }, [])

  const login = async (username, password) => {
    const result = await api.login(username, password)
    token.set(result.token)
    setUser(result.user)
    setStartError('')
  }
  const register = async (details) => {
    await api.register(details)
    await login(details.username, details.password)
  }

  return (
    <AuthContext.Provider value={{ user, loading, startError, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  )
}
