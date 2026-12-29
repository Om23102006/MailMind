import { useState } from 'react'
import { Mail, Eye, EyeOff, ShieldCheck, Cpu, CheckSquare, ArrowRight } from 'lucide-react'
import { authApi, extractApiError } from '../services/api'

function getPasswordStrength(password) {
  if (!password) return { score: 0, label: '', cls: '' }
  let score = 0
  if (password.length >= 8) score += 1
  if (/[A-Z]/.test(password)) score += 1
  if (/[a-z]/.test(password)) score += 1
  if (/\d/.test(password)) score += 1
  if (/[^A-Za-z0-9]/.test(password)) score += 1

  if (score <= 2) return { score, label: 'Weak', cls: 'weak' }
  if (score <= 3) return { score, label: 'Fair', cls: 'fair' }
  return { score, label: 'Strong', cls: 'strong' }
}

function AuthScreen({ onAuthenticated, onNavigate, sessionMessage, onClearSessionMessage }) {
  const [mode, setMode] = useState('login')
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)

  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})

  const strength = getPasswordStrength(password)

  const switchMode = (nextMode) => {
    setMode(nextMode)
    setError('')
    setFieldErrors({})
    if (onClearSessionMessage) onClearSessionMessage()
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setFieldErrors({})
    if (onClearSessionMessage) onClearSessionMessage()

    if (mode === 'register') {
      const localErrors = {}
      if (fullName.trim().length < 2) {
        localErrors.fullName = 'Full name must be at least 2 characters.'
      }
      if (password.length < 8 || !/[A-Z]/.test(password) || !/[a-z]/.test(password) || !/\d/.test(password)) {
        localErrors.password = 'Use 8+ chars with uppercase, lowercase, and a number.'
      }
      if (password !== confirmPassword) {
        localErrors.confirmPassword = 'Passwords do not match.'
      }
      if (Object.keys(localErrors).length > 0) {
        setFieldErrors(localErrors)
        return
      }
    }

    setSubmitting(true)
    try {
      const authData =
        mode === 'register'
          ? await authApi.register({
              fullName: fullName.trim(),
              email: email.trim(),
              password,
              confirmPassword,
            })
          : await authApi.login({
              email: email.trim(),
              password,
            })
      onAuthenticated(authData)
    } catch (err) {
      const validationErrors = err?.response?.data?.validationErrors
      if (validationErrors) {
        setFieldErrors(validationErrors)
      }
      setError(
        extractApiError(
          err,
          mode === 'register' ? 'Could not create your account.' : 'Invalid email or password.'
        )
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-container">
        <section className="auth-hero">
          <div className="brand auth-brand">
            <div className="brand-icon"><Mail size={22} /></div>
            <span>MailMind</span>
          </div>
          <div className="eyebrow">PRIVATE MULTI-USER WORKSPACE</div>
          <h1>Organize emails, extract deadlines, and turn action items into tasks.</h1>
          <p>
            Every account gets an isolated personal workspace with free offline email
            intelligence — no paid AI API credits required.
          </p>

          <div className="auth-features">
            <div className="auth-feature">
              <div className="auth-feature-icon"><ShieldCheck size={18} /></div>
              <div>
                <strong>Isolated user workspaces</strong>
                <small>JWT authentication &amp; ownership checks on every request.</small>
              </div>
            </div>
            <div className="auth-feature">
              <div className="auth-feature-icon"><Cpu size={18} /></div>
              <div>
                <strong>Local Intelligence — Free</strong>
                <small>Rule-based summaries, priorities, deadlines &amp; meetings.</small>
              </div>
            </div>
            <div className="auth-feature">
              <div className="auth-feature-icon"><CheckSquare size={18} /></div>
              <div>
                <strong>Smart task tracking</strong>
                <small>Convert email action items into tasks with due dates.</small>
              </div>
            </div>
          </div>
        </section>

        <section className="auth-card">
          <div className="auth-tabs" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'login'}
              className={mode === 'login' ? 'auth-tab active' : 'auth-tab'}
              onClick={() => switchMode('login')}
            >
              Sign in
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'register'}
              className={mode === 'register' ? 'auth-tab active' : 'auth-tab'}
              onClick={() => switchMode('register')}
            >
              Create account
            </button>
          </div>

          <div className="auth-card-header">
            <h2>{mode === 'login' ? 'Welcome back' : 'Create your MailMind account'}</h2>
            <p>
              {mode === 'login'
                ? 'Sign in to access your private inbox and tasks.'
                : 'Register to get your own private MailMind workspace.'}
            </p>
          </div>

          {sessionMessage && <div className="ai-fallback-note">{sessionMessage}</div>}
          {error && <div className="inline-error" role="alert">{error}</div>}

          <form className="compose-form" onSubmit={handleSubmit} noValidate>
            {mode === 'register' && (
              <label className="form-field">
                <span>Full name</span>
                <input
                  name="fullName"
                  type="text"
                  autoComplete="name"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  placeholder="Enter your full name"
                  required
                />
                {fieldErrors.fullName && <small className="field-error">{fieldErrors.fullName}</small>}
              </label>
            )}

            <label className="form-field">
              <span>Email address</span>
              <input
                name="email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@example.com"
                required
              />
              {fieldErrors.email && <small className="field-error">{fieldErrors.email}</small>}
            </label>

            <label className="form-field">
              <span>Password</span>
              <div className="password-input-wrap">
                <input
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder={mode === 'register' ? 'At least 8 characters' : 'Enter your password'}
                  required
                />
                <button
                  type="button"
                  className="password-toggle-btn"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  onClick={() => setShowPassword((prev) => !prev)}
                >
                  {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                </button>
              </div>
              {mode === 'register' && password && (
                <div className="strength-row">
                  <div className="strength-track">
                    <div
                      className={`strength-fill ${strength.cls}`}
                      style={{ width: `${Math.min(100, strength.score * 20)}%` }}
                    />
                  </div>
                  <small className={`strength-label ${strength.cls}`}>{strength.label}</small>
                </div>
              )}
              {fieldErrors.password && <small className="field-error">{fieldErrors.password}</small>}
            </label>

            {mode === 'register' && (
              <label className="form-field">
                <span>Confirm password</span>
                <div className="password-input-wrap">
                  <input
                    name="confirmPassword"
                    type={showConfirmPassword ? 'text' : 'password'}
                    autoComplete="new-password"
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    placeholder="Re-enter your password"
                    required
                  />
                  <button
                    type="button"
                    className="password-toggle-btn"
                    aria-label={showConfirmPassword ? 'Hide confirm password' : 'Show confirm password'}
                    onClick={() => setShowConfirmPassword((prev) => !prev)}
                  >
                    {showConfirmPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                  </button>
                </div>
                {fieldErrors.confirmPassword && (
                  <small className="field-error">{fieldErrors.confirmPassword}</small>
                )}
              </label>
            )}

            <button type="submit" className="primary-btn auth-submit-btn" disabled={submitting}>
              {submitting
                ? mode === 'login'
                  ? 'Signing in...'
                  : 'Creating account...'
                : mode === 'login'
                ? 'Sign in'
                : 'Create account'}
              {!submitting && <ArrowRight size={16} />}
            </button>
          </form>

          <p className="auth-switch-hint">
            {mode === 'login' ? (
              <>
                New to MailMind?{' '}
                <button type="button" className="text-btn inline" onClick={() => switchMode('register')}>
                  Create an account
                </button>
              </>
            ) : (
              <>
                Already have an account?{' '}
                <button type="button" className="text-btn inline" onClick={() => switchMode('login')}>
                  Sign in
                </button>
              </>
            )}
          </p>
          <p className="auth-legal-links">
            By continuing, you agree to our{' '}
            <a
              href="/terms"
              onClick={(e) => {
                if (onNavigate) {
                  e.preventDefault()
                  onNavigate('/terms')
                }
              }}
            >
              Terms of Service
            </a>{' '}
            and{' '}
            <a
              href="/privacy"
              onClick={(e) => {
                if (onNavigate) {
                  e.preventDefault()
                  onNavigate('/privacy')
                }
              }}
            >
              Privacy Policy
            </a>
            .
          </p>
        </section>
      </div>
    </div>
  )
}

export default AuthScreen
