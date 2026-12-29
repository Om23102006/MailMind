import { useState } from 'react'
import { X, Trash2, AlertTriangle, Eye, EyeOff } from 'lucide-react'
import { authApi, extractApiError } from '../services/api'

function DeleteAccountModal({ open, userEmail, onClose, onDeleted }) {
  const [password, setPassword] = useState('')
  const [confirmed, setConfirmed] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  if (!open) return null

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (submitting) return
    if (!password) {
      setError('Please enter your password to confirm account deletion.')
      return
    }
    if (!confirmed) {
      setError('Please check the confirmation box to proceed.')
      return
    }

    setSubmitting(true)
    setError('')
    try {
      const response = await authApi.deleteAccount(password)
      setPassword('')
      onDeleted(
        response?.message ||
          'Your MailMind account and associated active data have been permanently deleted.'
      )
    } catch (err) {
      setError(
        extractApiError(
          err,
          'Could not delete your account. Please check your password and try again.'
        )
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div
      className="modal-overlay"
      onClick={() => {
        if (!submitting) onClose()
      }}
      role="dialog"
      aria-modal="true"
      aria-labelledby="delete-account-title"
    >
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div className="modal-title-group">
            <span className="danger-badge"><AlertTriangle size={13} /> Permanent action</span>
            <h3 id="delete-account-title">Delete your MailMind account?</h3>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            disabled={submitting}
            aria-label="Close delete account dialog"
          >
            <X size={18} />
          </button>
        </div>

        <div className="danger-summary">
          <p>
            Deleting <strong>{userEmail}</strong> is permanent and cannot be undone. The following
            data will be removed from the active MailMind database:
          </p>
          <ul>
            <li>Your MailMind user account and profile details</li>
            <li>All email records, drafts, and sent history</li>
            <li>All tasks and action items</li>
            <li>Connected Gmail account records and encrypted OAuth credentials</li>
          </ul>
          <small>
            MailMind will also attempt to revoke your Google OAuth token. Copies in protected
            database backups may remain temporarily until rotated by the hosting provider.
          </small>
        </div>

        <form className="compose-form" onSubmit={handleSubmit}>
          {error && <div className="inline-error" role="alert">{error}</div>}

          <label className="form-field">
            <span>Confirm your password</span>
            <div className="password-input-wrap">
              <input
                type={showPassword ? 'text' : 'password'}
                name="confirm-delete-password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter your current password"
                disabled={submitting}
                required
              />
              <button
                type="button"
                className="password-toggle-btn"
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                onClick={() => setShowPassword((prev) => !prev)}
                disabled={submitting}
              >
                {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
          </label>

          <label className="checkbox-inline">
            <input
              type="checkbox"
              checked={confirmed}
              onChange={(e) => setConfirmed(e.target.checked)}
              disabled={submitting}
            />
            <span>I understand that deleting my account is permanent and cannot be undone.</span>
          </label>

          <div className="modal-footer">
            <button
              type="button"
              className="secondary-btn"
              onClick={onClose}
              disabled={submitting}
            >
              Cancel
            </button>
            <button
              type="submit"
              className="danger-btn danger-solid"
              disabled={submitting || !confirmed || !password}
            >
              <Trash2 size={15} />
              {submitting ? 'Deleting account...' : 'Permanently delete account'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

export default DeleteAccountModal
