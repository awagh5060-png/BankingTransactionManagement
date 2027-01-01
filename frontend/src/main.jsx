import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Link, Navigate, Outlet, Route, Routes } from 'react-router-dom'
import { AuthProvider, useAuth } from './auth'
import { Alert } from './ui'
import AuthPage from './pages/AuthPage'
import AccountsPage from './pages/AccountsPage'
import AccountPage from './pages/AccountPage'
import './styles.css'

function LoggedIn() {
  const { user, logout } = useAuth()
  if (!user) return <Navigate to="/login" replace />
  return (
    <>
      <header className="topbar">
        <Link to="/" className="brand">Banking</Link>
        <span className="who">{user.fullName}{user.role === 'ADMIN' && <span className="badge">Admin</span>}</span>
        <button className="ghost" onClick={logout}>Log out</button>
      </header>
      <main><Outlet /></main>
    </>
  )
}

function LoggedOut() {
  const { user, startError } = useAuth()
  if (user) return <Navigate to="/" replace />
  return <main className="narrow"><Alert>{startError}</Alert><Outlet /></main>
}

function App() {
  if (useAuth().loading) return <p className="muted center">Loading…</p>
  return (
    <Routes>
      <Route element={<LoggedOut />}>
        <Route path="/login" element={<AuthPage key="login" />} />
        <Route path="/register" element={<AuthPage key="register" isNew />} />
      </Route>
      <Route element={<LoggedIn />}>
        <Route path="/" element={<AccountsPage />} />
        <Route path="/accounts/:id" element={<AccountPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <AuthProvider><App /></AuthProvider>
    </BrowserRouter>
  </StrictMode>,
)
