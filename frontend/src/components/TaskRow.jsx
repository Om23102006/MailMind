import { useState } from 'react'
import { Trash2, Pencil, Check, X } from 'lucide-react'

function getDueInfo(dueDate, completed) {
  if (!dueDate) return { label: 'No due date', urgent: false }
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const due = new Date(dueDate + 'T00:00:00')
  const diffDays = Math.round((due - today) / (1000 * 60 * 60 * 24))

  if (completed) {
    return {
      label: due.toLocaleDateString([], { month: 'short', day: 'numeric' }),
      urgent: false,
    }
  }
  if (diffDays < 0) return { label: 'Overdue', urgent: true }
  if (diffDays === 0) return { label: 'Due today', urgent: true }
  if (diffDays === 1) return { label: 'Due tomorrow', urgent: false }
  return {
    label: due.toLocaleDateString([], { month: 'short', day: 'numeric' }),
    urgent: false,
  }
}

function TaskRow({ task, onToggle, onUpdate, onDelete }) {
  const [editing, setEditing] = useState(false)
  const [title, setTitle] = useState(task.title || '')
  const [description, setDescription] = useState(task.description || '')
  const [dueDate, setDueDate] = useState(task.dueDate || '')
  const [priority, setPriority] = useState(task.priority || 'MEDIUM')
  const [saving, setSaving] = useState(false)

  const { label, urgent } = getDueInfo(task.dueDate, task.completed)

  const handleSave = async (e) => {
    e.preventDefault()
    if (!title.trim() || !onUpdate) return
    setSaving(true)
    try {
      const ok = await onUpdate(task, {
        title: title.trim(),
        description: description.trim() || null,
        dueDate: dueDate || null,
        priority,
        completed: task.completed,
      })
      if (ok) {
        setEditing(false)
      }
    } finally {
      setSaving(false)
    }
  }

  const handleCancel = () => {
    setTitle(task.title || '')
    setDescription(task.description || '')
    setDueDate(task.dueDate || '')
    setPriority(task.priority || 'MEDIUM')
    setEditing(false)
  }

  if (editing) {
    return (
      <form className="task-edit-form" onSubmit={handleSave}>
        <input
          type="text"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Task title"
          required
        />
        <input
          type="text"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="Optional description"
        />
        <div className="task-edit-controls">
          <input
            type="date"
            value={dueDate}
            onChange={(e) => setDueDate(e.target.value)}
            aria-label="Due date"
          />
          <select
            value={priority}
            onChange={(e) => setPriority(e.target.value)}
            aria-label="Priority"
          >
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
          </select>
          <button type="submit" className="mini-add-btn" disabled={saving}>
            <Check size={13} /> {saving ? 'Saving...' : 'Save'}
          </button>
          <button type="button" className="secondary-btn compact-btn" onClick={handleCancel}>
            <X size={13} /> Cancel
          </button>
        </div>
      </form>
    )
  }

  return (
    <div className={task.completed ? 'task-row completed' : 'task-row'}>
      <input
        type="checkbox"
        checked={task.completed}
        onChange={() => onToggle(task)}
        aria-label={`Mark "${task.title}" as ${task.completed ? 'incomplete' : 'complete'}`}
      />
      <div>
        <strong>{task.title}</strong>
        <small>
          {task.emailSenderName
            ? `From ${task.emailSenderName}`
            : task.description || `Priority: ${task.priority || 'MEDIUM'}`}
        </small>
      </div>
      <span className={`priority-pill ${(task.priority || 'MEDIUM').toLowerCase()}`}>
        {task.priority || 'MEDIUM'}
      </span>
      <span className={urgent ? 'due urgent' : 'due'}>{label}</span>
      {onUpdate && (
        <button
          type="button"
          className="task-edit-btn"
          title="Edit task"
          aria-label={`Edit task "${task.title}"`}
          onClick={() => setEditing(true)}
        >
          <Pencil size={14} />
        </button>
      )}
      {onDelete && (
        <button
          type="button"
          className="task-delete-btn"
          title="Delete task"
          aria-label={`Delete task "${task.title}"`}
          onClick={() => onDelete(task)}
        >
          <Trash2 size={15} />
        </button>
      )}
    </div>
  )
}

export default TaskRow
