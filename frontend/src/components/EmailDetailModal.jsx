import { useState } from 'react'
import {
  X, Star, Trash2, MailOpen, Mail, Sparkles, Clock, CalendarDays,
  CheckSquare, Plus, Flag, ListChecks, Cpu
} from 'lucide-react'
import { aiApi, extractApiError } from '../services/api'
import { formatFullDate, getCategoryColor } from '../utils/formatters'

function EmailDetailModal({
  email,
  busy,
  onClose,
  onToggleImportant,
  onToggleRead,
  onDelete,
  onAddTaskFromAi,
}) {
  const [aiLoading, setAiLoading] = useState(false)
  const [aiError, setAiError] = useState('')
  const [analysis, setAnalysis] = useState(null)
  const [addedItems, setAddedItems] = useState({})

  if (!email) return null

  const color = getCategoryColor(email.category)

  const handleAnalyze = async () => {
    setAiLoading(true)
    setAiError('')
    try {
      const result = await aiApi.analyzeEmail(email.id)
      setAnalysis(result)
      const preExisting = {}
      ;(result.suggestedTasks || []).forEach((task, idx) => {
        if (task.alreadyExists) {
          preExisting[idx] = true
        }
      })
      setAddedItems(preExisting)
    } catch (err) {
      setAiError(extractApiError(err, 'Failed to analyze email.'))
    } finally {
      setAiLoading(false)
    }
  }

  const handleAddSuggestedTask = async (task, index) => {
    if (!onAddTaskFromAi) return
    const saved = await onAddTaskFromAi(task, email)
    if (saved) {
      setAddedItems((prev) => ({ ...prev, [index]: true }))
    }
  }

  const priorityClass = (analysis?.priority || 'LOW').toLowerCase()
  const isLocal = !analysis || analysis.analysisMode === 'LOCAL'

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true">
      <div className="modal-card modal-wide" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div className="modal-title-group">
            <small className={'tag ' + color}>{email.category || 'General'}</small>
            <h3>{email.subject}</h3>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close email details"
          >
            <X size={18} />
          </button>
        </div>

        <div className="detail-meta">
          <div className="sender-avatar">
            {(email.senderName || email.senderEmail || '?').charAt(0).toUpperCase()}
          </div>
          <div className="detail-meta-info">
            <strong>
              {email.senderName} <span>&lt;{email.senderEmail}&gt;</span>
            </strong>
            <small>To: {email.recipientEmail}</small>
            {email.ccEmails && <small className="detail-extra-meta">CC: {email.ccEmails}</small>}
            {email.bccEmails && <small className="detail-extra-meta">BCC: {email.bccEmails}</small>}
            {email.sentViaProvider && (
              <small className="detail-extra-meta">Sent via {email.sentViaProvider}</small>
            )}
          </div>
          <span className="detail-date">{formatFullDate(email.receivedAt)}</span>
        </div>

        <div className="detail-body">{email.body}</div>

        <div className="ai-analysis-box">
          <div className="ai-analysis-header">
            <div className="ai-analysis-title">
              {isLocal ? <Cpu size={16} /> : <Sparkles size={16} />}
              <strong>Email Intelligence</strong>
              <span className={analysis?.fallbackUsed ? 'mode-badge fallback' : 'mode-badge local'}>
                {analysis
                  ? analysis.analysisMode === 'OPENAI'
                    ? 'OPENAI ACTIVE'
                    : analysis.fallbackUsed
                    ? 'LOCAL FALLBACK — FREE'
                    : 'LOCAL INTELLIGENCE — FREE'
                  : 'LOCAL INTELLIGENCE — FREE'}
              </span>
            </div>
            <button
              type="button"
              className="secondary-btn ai-analyze-btn"
              onClick={handleAnalyze}
              disabled={aiLoading}
            >
              <Sparkles size={14} />
              {aiLoading ? 'Analyzing...' : analysis ? 'Re-analyze' : 'Analyze Email'}
            </button>
          </div>

          {aiLoading && (
            <div className="ai-loading-note">Running email intelligence analysis...</div>
          )}

          {aiError && <div className="inline-error">{aiError}</div>}

          {analysis?.fallbackUsed && analysis?.fallbackReason && (
            <div className="ai-fallback-note">{analysis.fallbackReason}</div>
          )}

          {analysis && !aiLoading && (
            <div className="ai-analysis-content">
              <div className="ai-section">
                <span className="ai-section-label">1. Email Summary</span>
                <p>{analysis.summary || 'No summary could be generated for this email.'}</p>
              </div>

              <div className="ai-section">
                <span className="ai-section-label">
                  <Flag size={13} /> 2. Priority Assessment
                </span>
                <div className="ai-priority-row">
                  <span className={`priority-pill ${priorityClass}`}>
                    {analysis.priority || 'LOW'}
                  </span>
                  <span className="ai-priority-reason">
                    {analysis.priorityReason || 'Evaluated using local priority rules.'}
                  </span>
                </div>
              </div>

              <div className="ai-section">
                <span className="ai-section-label">
                  <Clock size={13} /> 3. Detected Deadlines
                </span>
                {analysis.deadlines?.length > 0 ? (
                  <ul className="ai-simple-list">
                    {analysis.deadlines.map((d, idx) => (
                      <li key={idx}>{d}</li>
                    ))}
                  </ul>
                ) : (
                  <p className="ai-empty-note">No deadlines detected in this email.</p>
                )}
              </div>

              <div className="ai-section">
                <span className="ai-section-label">
                  <ListChecks size={13} /> 4. Action Items
                </span>
                {analysis.actionItems?.length > 0 ? (
                  <ul className="ai-simple-list">
                    {analysis.actionItems.map((item, idx) => (
                      <li key={idx}>{item}</li>
                    ))}
                  </ul>
                ) : (
                  <p className="ai-empty-note">No actionable requests detected in this email.</p>
                )}
              </div>

              <div className="ai-section">
                <span className="ai-section-label">
                  <CalendarDays size={13} /> 5. Meeting Details
                </span>
                {analysis.meetingDetails?.length > 0 ? (
                  <ul className="ai-simple-list">
                    {analysis.meetingDetails.map((m, idx) => (
                      <li key={idx}>{m}</li>
                    ))}
                  </ul>
                ) : (
                  <p className="ai-empty-note">No meeting or scheduling details detected.</p>
                )}
              </div>

              <div className="ai-section">
                <span className="ai-section-label">
                  <CheckSquare size={13} /> 6. Suggested Tasks
                </span>
                {analysis.suggestedTasks?.length > 0 ? (
                  <ul className="ai-action-list">
                    {analysis.suggestedTasks.map((task, idx) => (
                      <li key={idx}>
                        <div className="suggested-task-info">
                          <span>{task.title}</span>
                          <div className="suggested-task-meta">
                            <small className={`priority-pill ${(task.priority || 'MEDIUM').toLowerCase()}`}>
                              {task.priority || 'MEDIUM'}
                            </small>
                            {task.dueDate && (
                              <small className="suggested-due">Due {task.dueDate}</small>
                            )}
                          </div>
                        </div>
                        <button
                          type="button"
                          className="mini-add-btn"
                          disabled={addedItems[idx]}
                          onClick={() => handleAddSuggestedTask(task, idx)}
                        >
                          <Plus size={12} />
                          {addedItems[idx] ? 'Already added' : 'Add task'}
                        </button>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="ai-empty-note">No suggested tasks generated for this email.</p>
                )}
              </div>

              {analysis.suggestedReply && (
                <div className="ai-section">
                  <span className="ai-section-label">Suggested Reply (OpenAI)</span>
                  <div className="ai-reply-draft">{analysis.suggestedReply}</div>
                </div>
              )}

              <small className="ai-model-note">
                Analysis mode: {analysis.analysisMode} ({analysis.model})
                {analysis.analysisMode === 'LOCAL'
                  ? ' — rule-based processing (not generative AI).'
                  : ''}
              </small>
            </div>
          )}
        </div>

        <div className="modal-footer">
          <div className="modal-footer-left">
            <button
              type="button"
              className={email.important ? 'secondary-btn active-star' : 'secondary-btn'}
              disabled={busy}
              onClick={() => onToggleImportant(email)}
            >
              <Star size={15} fill={email.important ? 'currentColor' : 'none'} />
              {email.important ? 'Important' : 'Mark important'}
            </button>
            <button
              type="button"
              className="secondary-btn"
              disabled={busy}
              onClick={() => onToggleRead(email)}
            >
              {email.read ? <Mail size={15} /> : <MailOpen size={15} />}
              {email.read ? 'Mark unread' : 'Mark read'}
            </button>
          </div>
          <button
            type="button"
            className="danger-btn"
            disabled={busy}
            onClick={() => onDelete(email)}
          >
            <Trash2 size={15} />
            Delete
          </button>
        </div>
      </div>
    </div>
  )
}

export default EmailDetailModal
