import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth'
import { Alert, Modal, money } from '../ui'
import DetailsForm from './DetailsForm'

export default function AccountsPage() {
  const { user } = useAuth()
  const [accounts, setAccounts] = useState(null)
  const [error, setError] = useState('')
  const [opening, setOpening] = useState(false)

  const load = useCallback(() => api.accounts()
    .then((list) => { setAccounts(list); setError('') })
    .catch((failure) => setError(failure.message)), [])
  useEffect(() => { load() }, [load])

  const total = (accounts || []).reduce((sum, account) => sum + account.balance, 0)

  return (
    <>
      <div className="row">
        <div>
          <h1>{user.role === 'ADMIN' ? 'All accounts' : 'Your accounts'}</h1>
          {accounts?.length > 0 && <p className="muted">Total balance <strong>{money(total)}</strong></p>}
        </div>
        <button onClick={() => setOpening(true)}>Open account</button>
      </div>
      <Alert>{error}</Alert>
      {!accounts && !error && <p className="muted">Loading…</p>}
      {accounts?.length === 0 && <p className="card muted">No accounts yet. Open one to make your first deposit.</p>}
      <ul className="accounts">
        {accounts?.map((account) => (
          <li key={account.id}>
            <Link to={`/accounts/${account.id}`} className="card account">
              <span>
                <strong>{account.accountHolderName}</strong>
                <span className="muted mono">{account.accountNumber}</span>
              </span>
              <span className="amount">{money(account.balance)}</span>
              {account.accountStatus === 'CLOSED' && <span className="badge">Closed</span>}
            </Link>
          </li>
        ))}
      </ul>
      {opening && (
        <Modal title="Open account" onClose={() => setOpening(false)}>
          <DetailsForm initial={{ accountHolderName: user.fullName, email: '' }} button="Open account"
                       save={async (details) => { await api.openAccount(details); setOpening(false); load() }} />
        </Modal>
      )}
    </>
  )
}
