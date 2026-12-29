import { Star } from 'lucide-react'
import { formatEmailTime, getCategoryColor } from '../utils/formatters'

function EmailRow({ email, onOpen, onToggleImportant }) {
  const initial = (email.senderName || email.senderEmail || '?').charAt(0).toUpperCase()
  const color = getCategoryColor(email.category)

  return (
    <div
      className={email.read ? 'email-row clickable' : 'email-row clickable unread'}
      onClick={() => onOpen(email)}
      role="button"
      tabIndex={0}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault()
          onOpen(email)
        }
      }}
    >
      <div className="sender-avatar">{initial}</div>
      <div className="email-info">
        <div className="email-sender-line">
          <strong>{email.senderName}</strong>
          {!email.read && <span className="unread-dot" title="Unread" />}
        </div>
        <b>{email.subject}</b>
        <p>{email.preview || email.body}</p>
      </div>
      <div className="email-meta">
        <span>{formatEmailTime(email.receivedAt)}</span>
        <div className="email-meta-actions">
          <small className={'tag ' + color}>{email.category || 'General'}</small>
          <button
            type="button"
            className={email.important ? 'star-btn active' : 'star-btn'}
            title={email.important ? 'Remove from Important' : 'Mark as Important'}
            aria-label={email.important ? 'Remove from Important' : 'Mark as Important'}
            onClick={(e) => {
              e.stopPropagation()
              onToggleImportant(email)
            }}
          >
            <Star size={15} fill={email.important ? 'currentColor' : 'none'} />
          </button>
        </div>
      </div>
    </div>
  )
}

export default EmailRow
