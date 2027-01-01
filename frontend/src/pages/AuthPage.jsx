import { Link } from 'react-router-dom'
import { useAuth } from '../auth'
import { Alert, Field, useForm } from '../ui'

/** Login, or registration when `isNew` (which logs in straight away). */
export default function AuthPage({ isNew = false }) {
  const { login, register } = useAuth()
  const form = useForm({ fullName: '', username: '', password: '' }, (values) =>
    isNew ? register(values) : login(values.username, values.password))

  return (
    <form className="card" onSubmit={form.onSubmit}>
      <h1>{isNew ? 'Create your login' : 'Log in to Banking'}</h1>
      <Alert>{form.message}</Alert>
      {isNew && <Field label="Full name" autoComplete="name" maxLength={100} required {...form.bind('fullName')} />}
      <Field label="Username" autoComplete="username" autoCapitalize="none" spellCheck={false} required
             {...form.bind('username')} />
      <Field label="Password" type="password" autoComplete={isNew ? 'new-password' : 'current-password'} required
             hint={isNew ? 'At least 8 characters' : undefined} {...form.bind('password')} />
      <button disabled={form.busy}>{isNew ? 'Create login' : 'Log in'}</button>
      <p className="muted">
        {isNew ? <>Already registered? <Link to="/login">Log in</Link></>
          : <>New here? <Link to="/register">Create a login</Link></>}
      </p>
    </form>
  )
}
