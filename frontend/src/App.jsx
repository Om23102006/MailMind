import { useEffect, useState, useCallback } from 'react'
import {
  LayoutDashboard, Inbox, Send, Star, CheckSquare, Settings,
  Search, Bell, Mail, Clock, ArrowUpRight, Sparkles,
  CalendarDays, Menu, Plus, RefreshCw, AlertCircle, CheckCircle2, LogOut, Link2, Unlink
} from 'lucide-react'
import {
  authApi,
  emailApi,
  emailAccountApi,
  taskApi,
  dashboardApi,
  aiApi,
  healthApi,
  tokenStorage,
  setUnauthorizedHandler,
  extractApiError,
} from './services/api'
import AuthScreen from './components/AuthScreen'
import EmailRow from './components/EmailRow'
import TaskRow from './components/TaskRow'
import EmailDetailModal from './components/EmailDetailModal'
import ComposeModal from './components/ComposeModal'
import DeleteAccountModal from './components/DeleteAccountModal'
import PrivacyPolicyPage from './components/PrivacyPolicyPage'
import TermsOfServicePage from './components/TermsOfServicePage'
import './App.css'

const INITIAL_STATS = {
  totalEmails: 0,
  unreadEmails: 0,
  importantEmails: 0,
  pendingTasks: 0,
  completedTasks: 0,
  totalTasks: 0,
  upcomingDeadlines: 0,
}

function getInitials(name, email) {
  const source = (name || email || 'U').trim()
  const parts = source.split(/\s+/).filter(Boolean)
  if (parts.length >= 2) {
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
  }
  return source.slice(0, 2).toUpperCase()
}

function getGreeting() {
  const hour = new Date().getHours()
  if (hour < 12) return 'Good morning'
  if (hour < 18) return 'Good afternoon'
  return 'Good evening'
}

function App() {
  const [pathname, setPathname] = useState(() => window.location.pathname)
  const [authReady, setAuthReady] = useState(() => !tokenStorage.getToken())
  const [currentUser, setCurrentUser] = useState(() => tokenStorage.getUser())
  const [sessionMessage, setSessionMessage] = useState('')

  const [active, setActive] = useState('Dashboard')
  const [menuOpen, setMenuOpen] = useState(false)

  const [emails, setEmails] = useState([])
  const [connectedAccounts, setConnectedAccounts] = useState([])
  const [oauthNotice, setOauthNotice] = useState('')
  const [connectingGmail, setConnectingGmail] = useState(false)
  const [tasks, setTasks] = useState([])
  const [stats, setStats] = useState(INITIAL_STATS)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const [searchQuery, setSearchQuery] = useState('')
  const [searchResults, setSearchResults] = useState(null)
  const [searching, setSearching] = useState(false)

  const [taskFilter, setTaskFilter] = useState('ALL')
  const [taskTitle, setTaskTitle] = useState('')
  const [taskDescription, setTaskDescription] = useState('')
  const [taskDueDate, setTaskDueDate] = useState('')
  const [taskPriority, setTaskPriority] = useState('MEDIUM')
  const [taskSubmitting, setTaskSubmitting] = useState(false)

  const [selectedEmail, setSelectedEmail] = useState(null)
  const [modalBusy, setModalBusy] = useState(false)
  const [composeOpen, setComposeOpen] = useState(false)
  const [deleteAccountOpen, setDeleteAccountOpen] = useState(false)

  const [health, setHealth] = useState({ status: 'CHECKING', message: 'Checking backend...' })
  const [aiStatus, setAiStatus] = useState({
    configured: true,
    provider: 'Local Intelligence',
    model: 'local-rule-engine-v2',
    message: 'Free rule-based Local Email Intelligence is active.',
  })

  const navigation = [
    { name: 'Dashboard', icon: LayoutDashboard },
    { name: 'Inbox', icon: Inbox },
    { name: 'Sent', icon: Send },
    { name: 'Important', icon: Star },
    { name: 'Tasks', icon: CheckSquare },
    { name: 'Settings', icon: Settings },
  ]

  const clearWorkspaceState = useCallback(() => {
    setEmails([])
    setConnectedAccounts([])
    setOauthNotice('')
    setTasks([])
    setStats(INITIAL_STATS)
    setSearchQuery('')
    setSearchResults(null)
    setSelectedEmail(null)
    setComposeOpen(false)
    setDeleteAccountOpen(false)
    setError('')
    setActive('Dashboard')
  }, [])

  const navigateTo = useCallback((nextPath) => {
    if (window.location.pathname !== nextPath) {
      window.history.pushState({}, '', nextPath)
    }
    setPathname(nextPath)
    window.scrollTo({ top: 0, behavior: 'auto' })
  }, [])

  useEffect(() => {
    const handlePopState = () => setPathname(window.location.pathname)
    window.addEventListener('popstate', handlePopState)
    return () => window.removeEventListener('popstate', handlePopState)
  }, [])

  const performLogout = useCallback(
    async (message = '') => {
      const hadToken = Boolean(tokenStorage.getToken())
      if (hadToken) {
        try {
          await authApi.logout()
        } catch {
          // Proceed with local logout even if token expired or server is down
        }
      }
      tokenStorage.clear()
      setCurrentUser(null)
      clearWorkspaceState()
      setSessionMessage(message)
    },
    [clearWorkspaceState]
  )

  useEffect(() => {
    setUnauthorizedHandler((msg) => {
      setCurrentUser(null)
      clearWorkspaceState()
      setSessionMessage(msg || 'Your session expired. Please sign in again.')
    })
    return () => setUnauthorizedHandler(null)
  }, [clearWorkspaceState])

  // Verify stored JWT session on startup
  useEffect(() => {
    let cancelled = false
    const token = tokenStorage.getToken()
    if (!token) {
      return
    }

    authApi
      .me()
      .then((user) => {
        if (!cancelled) {
          tokenStorage.setSession(token, user)
          setCurrentUser(user)
          setAuthReady(true)
        }
      })
      .catch(() => {
        if (!cancelled) {
          tokenStorage.clear()
          setCurrentUser(null)
          setAuthReady(true)
        }
      })

    return () => {
      cancelled = true
    }
  }, [])

  const refreshStats = useCallback(async () => {
    try {
      const data = await dashboardApi.getStats()
      setStats(data)
    } catch {
      // Errors are surfaced by main loaders
    }
  }, [])

  const loadWorkspaceData = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [emailData, taskData, statsData, accountData] = await Promise.all([
        emailApi.getAll(),
        taskApi.getAll(),
        dashboardApi.getStats(),
        emailAccountApi.list().catch(() => []),
      ])
      setEmails(emailData)
      setTasks(taskData)
      setStats(statsData)
      setConnectedAccounts(accountData)
    } catch (err) {
      setError(extractApiError(err, 'Failed to load workspace data from the server.'))
    } finally {
      setLoading(false)
    }
  }, [])

  const checkBackendHealth = useCallback(async () => {
    setHealth({ status: 'CHECKING', message: 'Checking backend connection...' })
    try {
      const [healthData, aiData] = await Promise.all([
        healthApi.check(),
        aiApi.getStatus().catch(() => null),
      ])
      setHealth({
        status: healthData.status || 'UP',
        message: healthData.message || 'MailMind backend is running',
      })
      if (aiData) {
        setAiStatus(aiData)
      }
    } catch (err) {
      setHealth({
        status: 'DOWN',
        message: extractApiError(err, 'Backend is unreachable'),
      })
    }
  }, [])

  useEffect(() => {
    if (!currentUser) return
    let cancelled = false

    Promise.all([
      emailApi.getAll(),
      taskApi.getAll(),
      dashboardApi.getStats(),
      emailAccountApi.list().catch(() => []),
      healthApi.check().catch(() => null),
      aiApi.getStatus().catch(() => null),
    ])
      .then(([emailData, taskData, statsData, accountData, healthData, aiData]) => {
        if (cancelled) return
        setEmails(emailData)
        setTasks(taskData)
        setStats(statsData)
        setConnectedAccounts(accountData)
        if (healthData) {
          setHealth({
            status: healthData.status || 'UP',
            message: healthData.message || 'MailMind backend is running',
          })
        } else {
          setHealth({ status: 'DOWN', message: 'Backend is unreachable' })
        }
        if (aiData) setAiStatus(aiData)
      })
      .catch((err) => {
        if (!cancelled) {
          setError(extractApiError(err, 'Failed to load workspace data from the server.'))
        }
      })

    return () => {
      cancelled = true
    }
  }, [currentUser])

  // Debounced server-side search via GET /api/emails/search?q=...
  useEffect(() => {
    if (!currentUser) return
    const trimmed = searchQuery.trim()
    if (!trimmed) {
      return
    }

    const timer = setTimeout(async () => {
      setSearching(true)
      try {
        const data = await emailApi.search(trimmed)
        setSearchResults(data)
      } catch (err) {
        setError(extractApiError(err, 'Search failed.'))
      } finally {
        setSearching(false)
      }
    }, 300)

    return () => clearTimeout(timer)
  }, [searchQuery, currentUser])

  const handleSearchChange = (value) => {
    setSearchQuery(value)
    if (!value.trim()) {
      setSearchResults(null)
      setSearching(false)
    }
  }

  const handleAuthenticated = (authData) => {
    tokenStorage.setSession(authData.token, authData.user)
    setCurrentUser(authData.user)
    setSessionMessage('')
    setError('')
    setActive('Dashboard')
  }

  const handleOpenEmail = async (email) => {
    setSelectedEmail(email)
    if (!email.read) {
      try {
        const updated = await emailApi.markAsRead(email.id, true)
        setEmails((prev) => prev.map((e) => (e.id === updated.id ? updated : e)))
        setSearchResults((prev) =>
          prev ? prev.map((e) => (e.id === updated.id ? updated : e)) : null
        )
        setSelectedEmail(updated)
        refreshStats()
      } catch {
        // Non-blocking: user can still read the email
      }
    }
  }

  const handleToggleImportant = async (email) => {
    setModalBusy(true)
    try {
      const updated = await emailApi.toggleImportant(email.id)
      setEmails((prev) => prev.map((e) => (e.id === updated.id ? updated : e)))
      setSearchResults((prev) =>
        prev ? prev.map((e) => (e.id === updated.id ? updated : e)) : null
      )
      if (selectedEmail?.id === updated.id) {
        setSelectedEmail(updated)
      }
      refreshStats()
    } catch (err) {
      setError(extractApiError(err, 'Could not update important status.'))
    } finally {
      setModalBusy(false)
    }
  }

  const handleToggleRead = async (email) => {
    setModalBusy(true)
    try {
      const updated = await emailApi.markAsRead(email.id, !email.read)
      setEmails((prev) => prev.map((e) => (e.id === updated.id ? updated : e)))
      setSearchResults((prev) =>
        prev ? prev.map((e) => (e.id === updated.id ? updated : e)) : null
      )
      if (selectedEmail?.id === updated.id) {
        setSelectedEmail(updated)
      }
      refreshStats()
    } catch (err) {
      setError(extractApiError(err, 'Could not update read status.'))
    } finally {
      setModalBusy(false)
    }
  }

  const handleDeleteEmail = async (email) => {
    setModalBusy(true)
    try {
      await emailApi.remove(email.id)
      setEmails((prev) => prev.filter((e) => e.id !== email.id))
      setSearchResults((prev) =>
        prev ? prev.filter((e) => e.id !== email.id) : null
      )
      if (selectedEmail?.id === email.id) {
        setSelectedEmail(null)
      }
      refreshStats()
    } catch (err) {
      setError(extractApiError(err, 'Could not delete email.'))
    } finally {
      setModalBusy(false)
    }
  }

  // Handle Google OAuth redirect params (?oauth=success/error)
  useEffect(() => {
    const params = new URLSearchParams(window.location.search)
    const oauthResult = params.get('oauth')
    if (!oauthResult) return

    if (oauthResult === 'success') {
      const connectedEmail = params.get('email') || ''
      setOauthNotice(
        connectedEmail
          ? `Gmail account connected successfully: ${connectedEmail}`
          : 'Gmail account connected successfully.'
      )
      setActive('Settings')
    } else if (oauthResult === 'error') {
      setError(params.get('message') || 'Could not connect Gmail account.')
      setActive('Settings')
    }
    window.history.replaceState({}, document.title, window.location.pathname)
  }, [])

  const handleConnectGmail = async () => {
    setConnectingGmail(true)
    setError('')
    try {
      const data = await emailAccountApi.getGoogleAuthorizeUrl()
      if (!data?.configured || !data?.authorizationUrl) {
        setError(
          data?.message ||
            'Google OAuth is not configured on the backend. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET.'
        )
        return
      }
      window.location.href = data.authorizationUrl
    } catch (err) {
      setError(extractApiError(err, 'Could not start Google OAuth flow.'))
    } finally {
      setConnectingGmail(false)
    }
  }

  const handleDisconnectGmail = async (account) => {
    setError('')
    try {
      await emailAccountApi.disconnect(account.id)
      setConnectedAccounts((prev) =>
        prev.map((a) => (a.id === account.id ? { ...a, status: 'DISCONNECTED' } : a))
      )
      setOauthNotice(`Disconnected ${account.emailAddress}.`)
    } catch (err) {
      setError(extractApiError(err, 'Could not disconnect Gmail account.'))
    }
  }

  const handleSendEmail = async (payload) => {
    const sent = await emailApi.send(payload)
    setEmails((prev) => [sent, ...prev])
    setOauthNotice(`Email sent via ${sent.senderEmail} to ${sent.recipientEmail}.`)
    setActive('Sent')
    refreshStats()
  }

  const handleCreateEmail = async (payload) => {
    const created = await emailApi.create(payload)
    setEmails((prev) => [created, ...prev])
    if (searchResults) {
      setSearchResults(null)
      setSearchQuery('')
    }
    refreshStats()
  }

  const handleCreateTask = async (e) => {
    e.preventDefault()
    if (!taskTitle.trim()) return
    setTaskSubmitting(true)
    setError('')
    try {
      const created = await taskApi.create({
        title: taskTitle.trim(),
        description: taskDescription.trim() || null,
        dueDate: taskDueDate || null,
        priority: taskPriority,
      })
      setTasks((prev) => [created, ...prev])
      setTaskTitle('')
      setTaskDescription('')
      setTaskDueDate('')
      setTaskPriority('MEDIUM')
      refreshStats()
    } catch (err) {
      setError(extractApiError(err, 'Failed to create task.'))
    } finally {
      setTaskSubmitting(false)
    }
  }

  const handleUpdateTask = async (task, payload) => {
    try {
      const updated = await taskApi.update(task.id, payload)
      setTasks((prev) => prev.map((t) => (t.id === updated.id ? updated : t)))
      refreshStats()
      return true
    } catch (err) {
      setError(extractApiError(err, 'Could not update task.'))
      return false
    }
  }

  const handleToggleTask = async (task) => {
    try {
      const updated = await taskApi.toggleComplete(task.id)
      setTasks((prev) => prev.map((t) => (t.id === updated.id ? updated : t)))
      refreshStats()
    } catch (err) {
      setError(extractApiError(err, 'Could not update task status.'))
    }
  }

  const handleDeleteTask = async (task) => {
    try {
      await taskApi.remove(task.id)
      setTasks((prev) => prev.filter((t) => t.id !== task.id))
      refreshStats()
    } catch (err) {
      setError(extractApiError(err, 'Could not delete task.'))
    }
  }

  const handleAddTaskFromAi = async (suggestedTask, email) => {
    try {
      const payload =
        typeof suggestedTask === 'string'
          ? { title: suggestedTask, priority: 'MEDIUM', emailId: email.id }
          : {
              title: suggestedTask.title,
              dueDate: suggestedTask.dueDate || null,
              priority: suggestedTask.priority || 'MEDIUM',
              emailId: email.id,
            }
      const created = await taskApi.create(payload)
      setTasks((prev) => [created, ...prev])
      refreshStats()
      return true
    } catch (err) {
      setError(extractApiError(err, 'Could not save extracted action item as a task.'))
      return false
    }
  }

  const normalizedPath = pathname.replace(/\/+$/, '') || '/'
  if (normalizedPath === '/privacy') {
    return <PrivacyPolicyPage onNavigate={navigateTo} />
  }
  if (normalizedPath === '/terms') {
    return <TermsOfServicePage onNavigate={navigateTo} />
  }

  if (!authReady) {
    return (
      <div className="auth-boot">
        <div className="brand-icon"><Mail size={22} /></div>
        <span>Loading MailMind...</span>
      </div>
    )
  }

  if (!currentUser) {
    return (
      <AuthScreen
        onAuthenticated={handleAuthenticated}
        onNavigate={navigateTo}
        sessionMessage={sessionMessage}
        onClearSessionMessage={() => setSessionMessage('')}
      />
    )
  }

  const userInitials = getInitials(currentUser.fullName, currentUser.email)
  const firstName = (currentUser.fullName || 'there').split(/\s+/)[0]

  const baseEmailList = searchQuery.trim() && searchResults !== null ? searchResults : emails
  const inboxEmails = baseEmailList.filter((e) => (e.folder || 'INBOX').toUpperCase() !== 'SENT')
  const sentEmails = baseEmailList.filter((e) => (e.folder || '').toUpperCase() === 'SENT')
  const recentEmails = baseEmailList.slice(0, 5)
  const importantEmails = baseEmailList.filter((e) => e.important)

  const pendingTasksList = tasks.filter((t) => !t.completed)
  const upcomingDeadlinesList = pendingTasksList
    .filter((t) => Boolean(t.dueDate))
    .slice(0, 4)

  const filteredTasks =
    taskFilter === 'PENDING'
      ? pendingTasksList
      : taskFilter === 'COMPLETED'
      ? tasks.filter((t) => t.completed)
      : tasks

  const renderEmailCollection = (list, emptyMessage) => {
    if (loading && emails.length === 0) {
      return <div className="state-box">Loading emails from MySQL...</div>
    }
    if (searching) {
      return <div className="state-box">Searching emails...</div>
    }
    if (list.length === 0) {
      return (
        <div className="state-box empty">
          <Mail size={26} />
          <strong>No emails found</strong>
          <p>{emptyMessage}</p>
        </div>
      )
    }
    return (
      <div className="email-list">
        {list.map((email) => (
          <EmailRow
            key={email.id}
            email={email}
            onOpen={handleOpenEmail}
            onToggleImportant={handleToggleImportant}
          />
        ))}
      </div>
    )
  }

  return (
    <div className="app">
      <div
        className={menuOpen ? 'sidebar-backdrop open' : 'sidebar-backdrop'}
        onClick={() => setMenuOpen(false)}
      />
      <aside className={menuOpen ? 'sidebar open' : 'sidebar'}>
        <div className="brand">
          <div className="brand-icon"><Mail size={21} /></div>
          <span>MailMind</span>
        </div>
        <div className="workspace">WORKSPACE</div>
        <nav>
          {navigation.map(({ name, icon: Icon }) => (
            <button
              key={name}
              className={active === name ? 'nav-item active' : 'nav-item'}
              onClick={() => {
                setActive(name)
                setMenuOpen(false)
              }}
            >
              <Icon size={19} />
              <span>{name}</span>
              {name === 'Inbox' && stats.unreadEmails > 0 && (
                <span className="badge">{stats.unreadEmails}</span>
              )}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="upgrade-card">
            <Sparkles size={20} />
            <strong>Local Intelligence — Free</strong>
            <p>Offline summaries, deadline detection, and task extraction with zero API cost.</p>
          </div>
          <div className="profile">
            <div className="avatar">{userInitials}</div>
            <div className="profile-meta">
              <strong>{currentUser.fullName}</strong>
              <small>{currentUser.email}</small>
            </div>
            <button
              type="button"
              className="logout-icon-btn"
              title="Sign out"
              aria-label="Sign out"
              onClick={() => performLogout('')}
            >
              <LogOut size={16} />
            </button>
          </div>
        </div>
      </aside>

      <main className="main">
        <header className="topbar">
          <button
            type="button"
            className="mobile-brand"
            onClick={() => setMenuOpen(!menuOpen)}
            aria-label="Toggle menu"
          >
            <Menu size={20} /> MailMind
          </button>
          <div className="breadcrumb">Workspace <span>/</span> {active}</div>
          <div className="top-actions">
            <button
              type="button"
              className="icon-btn"
              onClick={loadWorkspaceData}
              title="Refresh workspace"
              aria-label="Refresh workspace"
            >
              <RefreshCw size={17} className={loading ? 'spin' : ''} />
            </button>
            <button
              type="button"
              className="icon-btn"
              aria-label="Upcoming deadlines"
              title={`${stats.upcomingDeadlines} upcoming deadlines`}
              onClick={() => setActive('Tasks')}
            >
              <Bell size={19} />
            </button>
            <div className="avatar small" title={currentUser.fullName}>{userInitials}</div>
          </div>
        </header>

        <div className="content">
          {oauthNotice && (
            <div className="success-banner" role="status">
              <CheckCircle2 size={18} />
              <span>{oauthNotice}</span>
              <button type="button" className="text-btn" onClick={() => setOauthNotice('')}>
                Dismiss
              </button>
            </div>
          )}

          {error && (
            <div className="error-banner" role="alert">
              <AlertCircle size={18} />
              <span>{error}</span>
              <button type="button" className="text-btn" onClick={() => setError('')}>
                Dismiss
              </button>
            </div>
          )}

          {active === 'Dashboard' && (
            <>
              <section className="welcome">
                <div>
                  <div className="eyebrow">YOUR PRIVATE EMAIL WORKSPACE</div>
                  <h1>{getGreeting()}, {firstName} <span>✦</span></h1>
                  <p>Here&apos;s what&apos;s happening in your MailMind workspace today.</p>
                </div>
                <div className="quick-actions">
                  <button
                    type="button"
                    className="secondary-btn"
                    onClick={() => setActive('Tasks')}
                  >
                    <CheckSquare size={16} /> View tasks
                  </button>
                  <button
                    type="button"
                    className="primary-btn"
                    onClick={() => setComposeOpen(true)}
                  >
                    <Plus size={17} /> Add email record
                  </button>
                </div>
              </section>

              <section className="stats">
                <div className="stat-card">
                  <div className="stat-top"><span>Total emails</span><Mail /></div>
                  <h2>{String(stats.totalEmails).padStart(2, '0')}</h2>
                  <small>Private to your account</small>
                </div>
                <div className="stat-card">
                  <div className="stat-top"><span>Unread emails</span><Inbox /></div>
                  <h2>{String(stats.unreadEmails).padStart(2, '0')}</h2>
                  <small>Need your attention</small>
                </div>
                <div className="stat-card">
                  <div className="stat-top"><span>Important</span><Star /></div>
                  <h2>{String(stats.importantEmails).padStart(2, '0')}</h2>
                  <small>Marked as important</small>
                </div>
                <div className="stat-card">
                  <div className="stat-top"><span>Pending tasks</span><CheckSquare /></div>
                  <h2>{String(stats.pendingTasks).padStart(2, '0')}</h2>
                  <small>{stats.completedTasks} completed · {stats.upcomingDeadlines} due soon</small>
                </div>
              </section>

              <section className="dashboard-grid">
                <div className="panel email-panel">
                  <div className="panel-heading">
                    <div>
                      <h3>Recent emails</h3>
                      <p>Your latest email activity</p>
                    </div>
                    <button
                      type="button"
                      className="text-btn"
                      onClick={() => setActive('Inbox')}
                    >
                      View all <ArrowUpRight size={15} />
                    </button>
                  </div>
                  <div className="search-box">
                    <Search size={17} />
                    <input
                      value={searchQuery}
                      onChange={(e) => handleSearchChange(e.target.value)}
                      placeholder="Search emails by sender, subject, or content..."
                    />
                  </div>
                  {renderEmailCollection(
                    recentEmails,
                    searchQuery
                      ? 'Try a different search keyword.'
                      : 'Click "Add email record" to save your first email.'
                  )}
                </div>

                <div className="panel insights">
                  <div className="ai-heading">
                    <div className="ai-icon"><Sparkles size={19} /></div>
                    <div>
                      <h3>Email Intelligence</h3>
                      <p>
                        {aiStatus.provider === 'OpenAI'
                          ? `OpenAI (${aiStatus.model}) with local fallback`
                          : 'LOCAL INTELLIGENCE — FREE'}
                      </p>
                    </div>
                  </div>
                  <div className="insight-card">
                    <div className="insight-icon orange"><Clock /></div>
                    <div>
                      <strong>Upcoming deadlines ({upcomingDeadlinesList.length})</strong>
                      {upcomingDeadlinesList.length === 0 ? (
                        <p>No upcoming task deadlines due right now.</p>
                      ) : (
                        <ul className="mini-deadline-list">
                          {upcomingDeadlinesList.map((task) => (
                            <li key={task.id}>
                              <span>{task.title}</span>
                              <small>{task.dueDate}</small>
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  </div>
                  <div className="insight-card">
                    <div className="insight-icon blue"><CalendarDays /></div>
                    <div>
                      <strong>Analyze any email offline</strong>
                      <p>
                        Open any email and click &ldquo;Analyze Email&rdquo; for summaries,
                        priorities, deadlines, meetings, and suggested tasks.
                      </p>
                      <small>Engine: {aiStatus.model}</small>
                    </div>
                  </div>
                  <div className="ai-footer">
                    <Sparkles size={15} />{' '}
                    {aiStatus.provider === 'OpenAI'
                      ? `OpenAI (${aiStatus.model}) active.`
                      : 'LOCAL INTELLIGENCE — FREE'}
                  </div>
                </div>
              </section>

              <section className="panel tasks-panel">
                <div className="panel-heading">
                  <div>
                    <h3>Action items</h3>
                    <p>
                      {stats.pendingTasks} pending · {stats.completedTasks} completed
                    </p>
                  </div>
                  <button
                    type="button"
                    className="text-btn"
                    onClick={() => setActive('Tasks')}
                  >
                    View tasks <ArrowUpRight size={15} />
                  </button>
                </div>
                {pendingTasksList.length === 0 ? (
                  <div className="state-box empty compact">
                    <CheckSquare size={22} />
                    <strong>All caught up!</strong>
                    <p>Open Tasks or analyze an email to add new action items.</p>
                  </div>
                ) : (
                  pendingTasksList.slice(0, 5).map((task) => (
                    <TaskRow
                      key={task.id}
                      task={task}
                      onToggle={handleToggleTask}
                      onUpdate={handleUpdateTask}
                      onDelete={handleDeleteTask}
                    />
                  ))
                )}
              </section>
            </>
          )}

          {active === 'Inbox' && (
            <section className="panel">
              <div className="panel-heading">
                <div>
                  <h3>Inbox</h3>
                  <p>{inboxEmails.length} email records in your inbox</p>
                </div>
                <button
                  type="button"
                  className="primary-btn"
                  onClick={() => setComposeOpen(true)}
                >
                  <Plus size={16} /> Compose email
                </button>
              </div>
              <div className="search-box">
                <Search size={17} />
                <input
                  value={searchQuery}
                  onChange={(e) => handleSearchChange(e.target.value)}
                  placeholder="Search emails by sender, subject, or content..."
                />
              </div>
              {renderEmailCollection(
                inboxEmails,
                searchQuery
                  ? 'No emails matched your search query.'
                  : 'Your inbox is empty. Compose or add an email record to get started.'
              )}
            </section>
          )}

          {active === 'Sent' && (
            <section className="panel">
              <div className="panel-heading">
                <div>
                  <h3>Sent emails</h3>
                  <p>{sentEmails.length} emails sent via your connected Gmail account</p>
                </div>
                <button
                  type="button"
                  className="primary-btn"
                  onClick={() => setComposeOpen(true)}
                >
                  <Send size={16} /> Compose email
                </button>
              </div>
              <div className="search-box">
                <Search size={17} />
                <input
                  value={searchQuery}
                  onChange={(e) => handleSearchChange(e.target.value)}
                  placeholder="Search sent emails..."
                />
              </div>
              {renderEmailCollection(
                sentEmails,
                'No sent emails yet. Connect your Gmail account in Settings and send your first email.'
              )}
            </section>
          )}

          {active === 'Important' && (
            <section className="panel">
              <div className="panel-heading">
                <div>
                  <h3>Important emails</h3>
                  <p>{stats.importantEmails} emails marked as important</p>
                </div>
              </div>
              <div className="search-box">
                <Search size={17} />
                <input
                  value={searchQuery}
                  onChange={(e) => handleSearchChange(e.target.value)}
                  placeholder="Filter important emails..."
                />
              </div>
              {renderEmailCollection(
                importantEmails,
                'Star any email in your Inbox to see it here.'
              )}
            </section>
          )}

          {active === 'Tasks' && (
            <section className="panel">
              <div className="panel-heading">
                <div>
                  <h3>Tasks &amp; Action Items</h3>
                  <p>
                    {stats.pendingTasks} pending · {stats.completedTasks} completed
                  </p>
                </div>
                <div className="filter-pills">
                  {['ALL', 'PENDING', 'COMPLETED'].map((filter) => (
                    <button
                      key={filter}
                      type="button"
                      className={taskFilter === filter ? 'filter-pill active' : 'filter-pill'}
                      onClick={() => setTaskFilter(filter)}
                    >
                      {filter === 'ALL' ? 'All' : filter === 'PENDING' ? 'Pending' : 'Completed'}
                    </button>
                  ))}
                </div>
              </div>

              <form className="task-create-form" onSubmit={handleCreateTask}>
                <input
                  type="text"
                  value={taskTitle}
                  onChange={(e) => setTaskTitle(e.target.value)}
                  placeholder="Add a new task (e.g., Submit final project report)..."
                  required
                />
                <input
                  type="date"
                  value={taskDueDate}
                  onChange={(e) => setTaskDueDate(e.target.value)}
                  aria-label="Due date"
                />
                <select
                  value={taskPriority}
                  onChange={(e) => setTaskPriority(e.target.value)}
                  aria-label="Priority"
                >
                  <option value="LOW">Low</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HIGH">High</option>
                </select>
                <button type="submit" className="primary-btn" disabled={taskSubmitting}>
                  <Plus size={16} />
                  {taskSubmitting ? 'Adding...' : 'Add task'}
                </button>
                <input
                  type="text"
                  className="task-desc-input"
                  value={taskDescription}
                  onChange={(e) => setTaskDescription(e.target.value)}
                  placeholder="Optional description or notes..."
                />
              </form>

              {filteredTasks.length === 0 ? (
                <div className="state-box empty">
                  <CheckSquare size={26} />
                  <strong>No tasks in this view</strong>
                  <p>Create a task above or add one from Email Intelligence analysis.</p>
                </div>
              ) : (
                filteredTasks.map((task) => (
                  <TaskRow
                    key={task.id}
                    task={task}
                    onToggle={handleToggleTask}
                    onUpdate={handleUpdateTask}
                    onDelete={handleDeleteTask}
                  />
                ))
              )}
            </section>
          )}

          {active === 'Settings' && (
            <section className="panel settings-panel">
              <div className="panel-heading">
                <div>
                  <h3>Workspace Settings</h3>
                  <p>Your account, API status, and intelligence engine details</p>
                </div>
                <button
                  type="button"
                  className="secondary-btn"
                  onClick={checkBackendHealth}
                >
                  <RefreshCw size={15} /> Re-check API
                </button>
              </div>

              <div className="settings-card">
                <div className="settings-row">
                  <div>
                    <strong>Signed in as {currentUser.fullName}</strong>
                    <small>{currentUser.email} · Role: {currentUser.role}</small>
                  </div>
                  <button
                    type="button"
                    className="danger-btn"
                    onClick={() => performLogout('')}
                  >
                    <LogOut size={15} /> Sign out
                  </button>
                </div>
              </div>

              <div className="settings-card">
                <div className="settings-row">
                  <div>
                    <strong>Spring Boot API Status</strong>
                    <small>{import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'}/health</small>
                  </div>
                  <span
                    className={
                      health.status === 'UP'
                        ? 'status-pill up'
                        : health.status === 'DOWN'
                        ? 'status-pill down'
                        : 'status-pill checking'
                    }
                  >
                    {health.status === 'UP' && <CheckCircle2 size={14} />}
                    {health.status === 'DOWN' && <AlertCircle size={14} />}
                    {health.status}
                  </span>
                </div>
                <p className="settings-note">{health.message}</p>
              </div>

              <div className="settings-card">
                <div className="settings-row">
                  <div>
                    <strong>Intelligence Engine ({aiStatus.provider})</strong>
                    <small>Engine: {aiStatus.model} · env: MAILMIND_AI_PROVIDER</small>
                  </div>
                  <span className="status-pill up">
                    <CheckCircle2 size={14} />
                    {aiStatus.provider === 'OpenAI' ? 'OpenAI Active' : 'LOCAL — FREE'}
                  </span>
                </div>
                <p className="settings-note">{aiStatus.message}</p>
              </div>

              <div className="settings-card">
                <div className="settings-row">
                  <div>
                    <strong>Connected Email Accounts</strong>
                    <small>
                      Connect your own Gmail account via Google OAuth 2.0 (scope: gmail.send).
                      OAuth tokens are encrypted at rest with AES-256-GCM.
                    </small>
                  </div>
                  <button
                    type="button"
                    className="primary-btn compact-btn"
                    onClick={handleConnectGmail}
                    disabled={connectingGmail}
                  >
                    <Link2 size={14} />
                    {connectingGmail ? 'Redirecting...' : 'Connect Gmail'}
                  </button>
                </div>

                {connectedAccounts.length === 0 ? (
                  <p className="settings-note">
                    No Gmail account connected yet. Click &ldquo;Connect Gmail&rdquo; to send emails from your own address.
                  </p>
                ) : (
                  <div className="connected-accounts-list">
                    {connectedAccounts.map((acc) => (
                      <div key={acc.id} className="connected-account-item">
                        <div>
                          <strong>{acc.emailAddress}</strong>
                          <small>Provider: {acc.provider}</small>
                        </div>
                        <div className="connected-account-actions">
                          <span
                            className={
                              acc.status === 'CONNECTED'
                                ? 'status-pill up'
                                : acc.status === 'REAUTH_REQUIRED'
                                ? 'status-pill down'
                                : 'status-pill checking'
                            }
                          >
                            {acc.status === 'CONNECTED' && <CheckCircle2 size={13} />}
                            {acc.status === 'REAUTH_REQUIRED' && <AlertCircle size={13} />}
                            {acc.status}
                          </span>
                          {acc.status !== 'DISCONNECTED' && (
                            <button
                              type="button"
                              className="secondary-btn compact-btn"
                              onClick={() => handleDisconnectGmail(acc)}
                            >
                              <Unlink size={13} /> Disconnect
                            </button>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="settings-card">
                <div className="settings-row">
                  <div>
                    <strong>Email Delivery Mode</strong>
                    <small>
                      Emails send through your own connected Gmail OAuth 2.0 account via the official Gmail API.
                      Drafts are stored privately in MySQL and are never marked as sent.
                    </small>
                  </div>
                  <span className="status-pill up">
                    {connectedAccounts.some((a) => a.status === 'CONNECTED')
                      ? 'Gmail OAuth Ready'
                      : 'Drafts Only'}
                  </span>
                </div>
              </div>

              <div className="settings-card danger-zone-card">
                <div className="settings-row">
                  <div>
                    <strong className="danger-zone-title">Danger Zone</strong>
                    <small>
                      Permanently delete your MailMind account along with all email records,
                      tasks, and connected Gmail OAuth credentials. This action cannot be undone.
                    </small>
                  </div>
                  <button
                    type="button"
                    className="danger-btn"
                    onClick={() => setDeleteAccountOpen(true)}
                  >
                    Delete Account
                  </button>
                </div>
              </div>
            </section>
          )}

          <footer className="app-footer">
            <span>MailMind</span>
            <span className="footer-sep">•</span>
            <span>Private multi-user email intelligence workspace.</span>
            <span className="footer-sep">•</span>
            <a
              href="/privacy"
              className="footer-link"
              onClick={(e) => {
                e.preventDefault()
                navigateTo('/privacy')
              }}
            >
              Privacy Policy
            </a>
            <span className="footer-sep">•</span>
            <a
              href="/terms"
              className="footer-link"
              onClick={(e) => {
                e.preventDefault()
                navigateTo('/terms')
              }}
            >
              Terms of Service
            </a>
          </footer>
        </div>
      </main>

      <EmailDetailModal
        key={selectedEmail?.id ?? 'closed'}
        email={selectedEmail}
        busy={modalBusy}
        onClose={() => setSelectedEmail(null)}
        onToggleImportant={handleToggleImportant}
        onToggleRead={handleToggleRead}
        onDelete={handleDeleteEmail}
        onAddTaskFromAi={handleAddTaskFromAi}
      />

      <ComposeModal
        key={composeOpen ? 'compose-open' : 'compose-closed'}
        open={composeOpen}
        currentUser={currentUser}
        connectedAccounts={connectedAccounts}
        onConnectGmail={() => {
          setComposeOpen(false)
          setActive('Settings')
          handleConnectGmail()
        }}
        onClose={() => setComposeOpen(false)}
        onSend={handleSendEmail}
        onSaveDraft={handleCreateEmail}
      />

      <DeleteAccountModal
        key={deleteAccountOpen ? 'delete-open' : 'delete-closed'}
        open={deleteAccountOpen}
        userEmail={currentUser.email}
        onClose={() => setDeleteAccountOpen(false)}
        onDeleted={(msg) => {
          tokenStorage.clear()
          setCurrentUser(null)
          clearWorkspaceState()
          setSessionMessage(msg)
        }}
      />
    </div>
  )
}

export default App
