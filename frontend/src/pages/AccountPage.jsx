import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api'
import { Alert, Field, Modal, dateTime, money } from '../ui'
import DetailsForm from './DetailsForm'
import MoveForm, { KINDS } from './MoveForm'

const NO_FILTERS = { type: '', from: '', to: '' }

export default function AccountPage() {
  const { id } = useParams()
  const [account, setAccount] = useState(null)
  const [history, setHistory] = useState(null)
  const [filters, setFilters] = useState(NO_FILTERS)
  const [error, setError] = useState('')
  const [dialog, setDialog] = useState(null) // a key of KINDS, 'edit' or 'close'
  const [version, setVersion] = useState(0) // raised after a change, to load again

  useEffect(() => {
    let current = true // ignore answers that arrive after the filters changed again
    Promise.all([api.account(id), api.history(id, filters)])
      .then(([loaded, transactions]) => {
        if (!current) return
        setAccount(loaded)
        setHistory(transactions)
        setError('')
      })
      .catch((failure) => current && setError(failure.message))
    return () => { current = false }
  }, [id, filters, version])

  const done = useCallback(() => { setDialog(null); setVersion((v) => v + 1) }, [])
  const filter = (name) => ({
    value: filters[name],
    onChange: (event) => setFilters((old) => ({ ...old, [name]: event.target.value })),
  })

  if (!account) return <><Link to="/">← Accounts</Link>{error ? <Alert>{error}</Alert> : <p className="muted">Loading…</p>}</>
  const active = account.accountStatus === 'ACTIVE'

  return (
    <>
      <Link to="/">← Accounts</Link>
      <section className="card">
        <div className="row">
          <div>
            <h1>{account.accountHolderName}</h1>
            <p className="muted"><span className="mono">{account.accountNumber}</span> · {account.email}</p>
          </div>
          <div className="balance"><span className="muted">Balance</span><strong>{money(account.balance)}</strong></div>
        </div>
        {active ? (
          <div className="actions">
            {Object.entries(KINDS).map(([kind, label]) => <button key={kind} onClick={() => setDialog(kind)}>{label}</button>)}
            <button className="ghost" onClick={() => setDialog('edit')}>Edit details</button>
            <button className="ghost danger" onClick={() => setDialog('close')}>Close account</button>
          </div>
        ) : <p className="muted">This account is closed. Its history stays available.</p>}
      </section>

      <Alert>{error}</Alert>
      <section className="card">
        <h2>Transactions</h2>
        <div className="filters">
          <Field label="Type" as="select" {...filter('type')}>
            <option value="">All</option>
            <option value="DEPOSIT">Deposits</option>
            <option value="WITHDRAWAL">Withdrawals</option>
            <option value="TRANSFER">Transfers</option>
          </Field>
          <Field label="From" type="date" {...filter('from')} />
          <Field label="To" type="date" {...filter('to')} />
          <button className="ghost" onClick={() => setFilters(NO_FILTERS)}>Clear</button>
        </div>
        {history.length === 0 ? <p className="muted">No transactions to show.</p>
          : <History rows={history} accountNumber={account.accountNumber} />}
      </section>

      {KINDS[dialog] && (
        <Modal title={KINDS[dialog]} onClose={() => setDialog(null)}>
          <MoveForm kind={dialog} accountNumber={account.accountNumber} onDone={done} />
        </Modal>
      )}
      {dialog === 'edit' && (
        <Modal title="Edit details" onClose={() => setDialog(null)}>
          <DetailsForm initial={{ accountHolderName: account.accountHolderName, email: account.email }}
                       button="Save" save={async (details) => { await api.updateAccount(id, details); done() }} />
        </Modal>
      )}
      {dialog === 'close' && (
        <Modal title="Close account" onClose={() => setDialog(null)}><CloseForm account={account} onDone={done} /></Modal>
      )}
    </>
  )
}

function CloseForm({ account, onDone }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const close = async () => {
    setBusy(true)
    try {
      await api.closeAccount(account.id)
      onDone()
    } catch (failure) {
      setError(failure.message)
      setBusy(false)
    }
  }
  return (
    <>
      <Alert>{error}</Alert>
      <p>Close <span className="mono">{account.accountNumber}</span>? This cannot be undone. The balance must be zero.</p>
      <button className="danger" disabled={busy} onClick={close}>Close account</button>
    </>
  )
}

function History({ rows, accountNumber }) {
  return (
    <div className="scroll">
      <table>
        <thead><tr><th>Date</th><th>Type</th><th>Details</th><th className="right">Amount</th></tr></thead>
        <tbody>
          {rows.map((tx) => {
            const incoming = tx.destinationAccountNumber === accountNumber
            const other = incoming ? tx.sourceAccountNumber : tx.destinationAccountNumber
            return (
              <tr key={tx.id}>
                <td>{dateTime(tx.createdAt)}</td>
                <td className="type">{tx.transactionType.toLowerCase()}</td>
                <td>
                  {other && <div>{incoming ? 'From' : 'To'} <span className="mono">{other}</span></div>}
                  {tx.description && <div>{tx.description}</div>}
                  <small className="muted mono">{tx.transactionReference}</small>
                </td>
                <td className={`right amount ${incoming ? 'in' : ''}`}>{incoming ? '+' : '−'}{money(tx.amount)}</td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
