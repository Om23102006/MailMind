import { useState } from 'react'
import { X, Save, Send, Link2, AlertCircle } from 'lucide-react'
import { extractApiError } from '../services/api'

function ComposeModal({
  open,
  currentUser,
  connectedAccounts = [],
  onConnectGmail,
  onClose,
  onSend,
  onSaveDraft,
}) {
  const activeAccount = connectedAccounts.find((a) => a.status === 'CONNECTED') || null

  const [form, setForm] = useState({
    to: '',
    cc: '',
    bcc: '',
    subject: '',
    body: '',
    html: false,
    category: 'General',
    important: false,
  })
  const [submittingMode, setSubmittingMode] = useState(null) // 'send' | 'draft' | null
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})

  if (!open) return null

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target
    setForm((prev) => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value,
    }))
    if (fieldErrors[name]) {
      setFieldErrors((prev) => ({ ...prev, [name]: '' }))
    }
  }

  const handleSend = async (e) => {
    e.preventDefault()
    if (!activeAccount) {
      setError('Please connect your Gmail account in Settings before sending emails.')
      return
    }
    setError('')
    setFieldErrors({})
    setSubmittingMode('send')

    try {
      await onSend({
        to: form.to.trim(),
        cc: form.cc.trim() || null,
        bcc: form.bcc.trim() || null,
        subject: form.subject.trim(),
        body: form.body,
        html: form.html,
        category: form.category,
        accountId: activeAccount.id,
      })
      onClose()
    } catch (err) {
      const validationErrors = err?.response?.data?.validationErrors
      if (validationErrors) setFieldErrors(validationErrors)
      setError(extractApiError(err, 'Failed to send email via Gmail.'))
    } finally {
      setSubmittingMode(null)
    }
  }

  const handleSaveDraft = async () => {
    if (!form.to.trim() || !form.subject.trim() || !form.body.trim()) {
      setError('Recipient (To), Subject, and Message body are required to save a draft.')
      return
    }
    setError('')
    setFieldErrors({})
    setSubmittingMode('draft')

    try {
      await onSaveDraft({
        senderName: currentUser?.fullName || 'Draft',
        senderEmail: activeAccount?.emailAddress || currentUser?.email || 'draft@mailmind.local',
        recipientEmail: form.to.trim(),
        subject: form.subject.trim(),
        body: form.body,
        category: form.category,
        important: form.important,
        folder: 'INBOX',
      })
      onClose()
    } catch (err) {
      const validationErrors = err?.response?.data?.validationErrors
      if (validationErrors) setFieldErrors(validationErrors)
      setError(extractApiError(err, 'Failed to save draft record.'))
    } finally {
      setSubmittingMode(null)
    }
  }

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true">
      <div className="modal-card modal-wide" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h3>Compose Email</h3>
            <p className="modal-subtitle">
              {activeAccount
                ? `Sending via your connected Gmail account: ${activeAccount.emailAddress}`
                : 'Connect your own Gmail account to send emails, or save a local draft record.'}
            </p>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close email modal"
          >
            <X size={18} />
          </button>
        </div>

        {!activeAccount && (
          <div className="connect-gmail-banner">
            <AlertCircle size={18} />
            <div>
              <strong>No Gmail account connected</strong>
              <small>Emails cannot be sent until you connect your own Gmail account via Google OAuth 2.0.</small>
            </div>
            <button type="button" className="secondary-btn compact-btn" onClick={onConnectGmail}>
              <Link2 size={14} /> Connect Gmail
            </button>
          </div>
        )}

        <form className="compose-form" onSubmit={handleSend}>
          {error && <div className="inline-error">{error}</div>}

          <div className="form-field">
            <span>From (connected account)</span>
            <input
              type="text"
              value={activeAccount ? activeAccount.emailAddress : 'Not connected'}
              disabled
              className="readonly-input"
            />
          </div>

          <div className="form-row-two">
            <label className="form-field">
              <span>To</span>
              <input
                type="text"
                name="to"
                value={form.to}
                onChange={handleChange}
                placeholder="recipient@example.com"
                required
              />
              {fieldErrors.to && <small className="field-error">{fieldErrors.to}</small>}
            </label>

            <label className="form-field">
              <span>Category</span>
              <select name="category" value={form.category} onChange={handleChange}>
                <option value="General">General</option>
                <option value="Important">Important</option>
                <option value="Deadline">Deadline</option>
                <option value="Personal">Personal</option>
                <option value="Updates">Updates</option>
              </select>
            </label>
          </div>

          <div className="form-row-two">
            <label className="form-field">
              <span>CC (optional)</span>
              <input
                type="text"
                name="cc"
                value={form.cc}
                onChange={handleChange}
                placeholder="cc@example.com"
              />
            </label>

            <label className="form-field">
              <span>BCC (optional)</span>
              <input
                type="text"
                name="bcc"
                value={form.bcc}
                onChange={handleChange}
                placeholder="bcc@example.com"
              />
            </label>
          </div>

          <label className="form-field">
            <span>Subject</span>
            <input
              name="subject"
              value={form.subject}
              onChange={handleChange}
              placeholder="Write a clear subject line..."
              required
            />
            {fieldErrors.subject && <small className="field-error">{fieldErrors.subject}</small>}
          </label>

          <label className="form-field">
            <span className="body-label-row">
              Message body
              <label className="checkbox-inline small-check">
                <input
                  type="checkbox"
                  name="html"
                  checked={form.html}
                  onChange={handleChange}
                />
                <span>HTML content</span>
              </label>
            </span>
            <textarea
              name="body"
              rows={6}
              value={form.body}
              onChange={handleChange}
              placeholder={
                form.html
                  ? '<p>Hello,</p><p>Write your HTML message here...</p>'
                  : 'Write your message here...'
              }
              required
            />
            {fieldErrors.body && <small className="field-error">{fieldErrors.body}</small>}
          </label>

          <div className="modal-footer">
            <button
              type="button"
              className="secondary-btn"
              onClick={handleSaveDraft}
              disabled={Boolean(submittingMode)}
            >
              <Save size={15} />
              {submittingMode === 'draft' ? 'Saving...' : 'Save as draft'}
            </button>
            <div className="modal-footer-left">
              <button
                type="button"
                className="secondary-btn"
                onClick={onClose}
                disabled={Boolean(submittingMode)}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="primary-btn"
                disabled={!activeAccount || Boolean(submittingMode)}
                title={
                  activeAccount
                    ? `Send via ${activeAccount.emailAddress}`
                    : 'Connect Gmail to enable sending'
                }
              >
                <Send size={15} />
                {submittingMode === 'send' ? 'Sending...' : 'Send via Gmail'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  )
}

export default ComposeModal
