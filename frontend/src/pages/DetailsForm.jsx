import { Alert, Field, useForm } from '../ui'

/** Holder name and email, used to open and to edit an account. */
export default function DetailsForm({ initial, button, save }) {
  const form = useForm(initial, save)
  return (
    <form onSubmit={form.onSubmit}>
      <Alert>{form.message}</Alert>
      <Field label="Account holder name" maxLength={100} required {...form.bind('accountHolderName')} />
      <Field label="Email" type="email" maxLength={150} required {...form.bind('email')} />
      <button disabled={form.busy}>{button}</button>
    </form>
  )
}
