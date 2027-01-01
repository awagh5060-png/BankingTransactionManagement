import { useEffect, useId, useRef, useState } from 'react'

export const money = (value) =>
  Number(value).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })

export const dateTime = (value) =>
  new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })

export function Field({ label, error, hint, as: Input = 'input', ...props }) {
  const id = useId()
  const note = error || hint
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <Input id={id} aria-invalid={!!error} aria-describedby={note ? `${id}-note` : undefined} {...props} />
      {note && <small id={`${id}-note`} className={error ? 'error-text' : ''}>{note}</small>}
    </div>
  )
}

export const Alert = ({ children }) => (children ? <p className="alert" role="alert">{children}</p> : null)

/** Form state shared by every form: values, busy flag, field errors and the general error. */
export function useForm(initial, submit) {
  const [values, setValues] = useState(initial)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const bind = (name) => ({
    name,
    value: values[name],
    error: error?.fields?.[name],
    onChange: (event) => setValues((old) => ({ ...old, [name]: event.target.value })),
  })
  const onSubmit = async (event) => {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await submit(values)
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }
  const hasFieldErrors = Object.keys(error?.fields || {}).length > 0
  return { values, bind, onSubmit, busy, message: hasFieldErrors ? '' : error?.message }
}

/** Native dialog: gives focus trapping and Escape for free. */
export function Modal({ title, onClose, children }) {
  const ref = useRef(null)
  const titleId = useId()
  useEffect(() => {
    const dialog = ref.current
    dialog.showModal()
    return () => dialog.close()
  }, [])
  return (
    <dialog ref={ref} aria-labelledby={titleId} onCancel={(event) => { event.preventDefault(); onClose() }}>
      <header className="row">
        <h2 id={titleId}>{title}</h2>
        <button type="button" className="ghost" onClick={onClose} aria-label="Close dialog">✕</button>
      </header>
      {children}
    </dialog>
  )
}
