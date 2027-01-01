import { api } from '../api'
import { Alert, Field, useForm } from '../ui'

export const KINDS = { deposit: 'Deposit', withdraw: 'Withdraw', transfer: 'Transfer' }

/** One form for deposit, withdraw and transfer: they differ only in the destination field. */
export default function MoveForm({ kind, accountNumber, onDone }) {
  const isTransfer = kind === 'transfer'
  const form = useForm({ destinationAccountNumber: '', amount: '', description: '' }, async (values) => {
    const common = { amount: values.amount, description: values.description.trim() || null }
    await api.move(kind, isTransfer
      ? { sourceAccountNumber: accountNumber, destinationAccountNumber: values.destinationAccountNumber.trim(), ...common }
      : { accountNumber, ...common })
    onDone()
  })
  return (
    <form onSubmit={form.onSubmit}>
      <Alert>{form.message}</Alert>
      {isTransfer && <Field label="To account number" placeholder="ACC0123456789" required
                            {...form.bind('destinationAccountNumber')} />}
      <Field label="Amount" type="number" inputMode="decimal" min="0.01" step="0.01" required {...form.bind('amount')} />
      <Field label="Description (optional)" maxLength={255} {...form.bind('description')} />
      <button disabled={form.busy}>{KINDS[kind]}</button>
    </form>
  )
}
