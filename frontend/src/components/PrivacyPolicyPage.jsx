import { Mail, ArrowLeft, Shield } from 'lucide-react'

function PrivacyPolicyPage({ onNavigate }) {
  const handleLink = (e, path) => {
    e.preventDefault()
    onNavigate(path)
  }

  return (
    <div className="legal-page">
      <header className="legal-header">
        <div className="legal-header-inner">
          <a
            href="/"
            className="brand legal-brand"
            onClick={(e) => handleLink(e, '/')}
          >
            <div className="brand-icon"><Mail size={20} /></div>
            <span>MailMind</span>
          </a>
          <div className="legal-header-links">
            <a href="/privacy" className="legal-nav-link active" onClick={(e) => handleLink(e, '/privacy')}>
              Privacy Policy
            </a>
            <a href="/terms" className="legal-nav-link" onClick={(e) => handleLink(e, '/terms')}>
              Terms of Service
            </a>
            <a href="/" className="secondary-btn compact-btn" onClick={(e) => handleLink(e, '/')}>
              <ArrowLeft size={14} /> Back to MailMind
            </a>
          </div>
        </div>
      </header>

      <main className="legal-main">
        <article className="legal-card">
          <div className="legal-title-block">
            <span className="legal-badge"><Shield size={13} /> Legal</span>
            <h1>Privacy Policy</h1>
            <p className="legal-meta">
              Effective date: <strong>[CONFIRM EFFECTIVE DATE]</strong> · Last updated: December 29, 2026
            </p>
            <div className="legal-notice">
              <strong>Note:</strong> This Privacy Policy describes how MailMind currently handles user
              data based on the application implementation. Items in square brackets (such as operator
              name, contact email, and retention windows) should be confirmed by the project owner
              before public launch.
            </div>
          </div>

          <section className="legal-section">
            <h2>1. Introduction &amp; Operator Information</h2>
            <p>
              MailMind (&ldquo;the Service&rdquo;) is a multi-user email productivity and local
              email-intelligence web application operated by <strong>[OPERATOR / LEGAL NAME — TO BE CONFIRMED]</strong>.
              This Privacy Policy explains what information is collected, how it is used and protected,
              and what choices you have when using MailMind.
            </p>
          </section>

          <section className="legal-section">
            <h2>2. Account Registration &amp; Authentication</h2>
            <p>
              When you register for a MailMind account, we collect your full name, email address,
              and a password. Passwords are never stored in plain text; they are hashed using
              PBKDF2WithHmacSHA256 with a unique random salt before being saved.
            </p>
            <p>
              Authentication uses signed JSON Web Tokens (JWT). Your browser stores the session
              token locally so you remain signed in until the token expires or you sign out. All
              workspace API requests require a valid token, and each user can only access records
              belonging to their own account.
            </p>
          </section>

          <section className="legal-section">
            <h2>3. Personal Information &amp; Workspace Data Collected</h2>
            <ul>
              <li><strong>Account details:</strong> Full name, email address, account role, and creation/update timestamps.</li>
              <li><strong>Email records &amp; drafts:</strong> Sender name/email, recipient(s) (To, CC, BCC), subject, message body (plain text or HTML), category, read/important flags, folder (e.g., Inbox or Sent), and timestamps.</li>
              <li><strong>Tasks &amp; action items:</strong> Task title, optional description, due date, priority, completion status, and optional reference to a source email record.</li>
              <li><strong>Connected email account metadata:</strong> Connected Gmail address, provider name, connection status, granted OAuth scope, and token expiration timestamp.</li>
              <li><strong>Security &amp; operational logs:</strong> Basic request/error metadata (such as HTTP status codes and rate-limiting timestamps) used to protect authentication and email sending endpoints.</li>
            </ul>
          </section>

          <section className="legal-section">
            <h2>4. Google OAuth 2.0 &amp; Gmail API Access</h2>
            <p>
              Connecting a Gmail account is optional. If you choose to connect your own Gmail account
              in <strong>Settings → Connected Email Accounts</strong>, MailMind uses Google&apos;s
              official OAuth 2.0 authorization flow with a single-use CSRF state token bound to your
              MailMind account.
            </p>
            <ul>
              <li>
                <strong>Scope requested for Gmail sending:</strong>{' '}
                <code>https://www.googleapis.com/auth/gmail.send</code> (along with basic{' '}
                <code>openid</code> and <code>email</code> scopes to identify the connected Gmail address).
              </li>
              <li>
                <strong>No password sharing:</strong> MailMind never asks for, receives, or stores
                your Gmail password or a shared App Password.
              </li>
              <li>
                <strong>Sending emails on your behalf:</strong> MailMind only sends an email when
                you explicitly compose and click <strong>Send via Gmail</strong>. Each user sends
                exclusively from their own connected Gmail account; MailMind never sends from another
                user&apos;s account or a shared global sender.
              </li>
              <li>
                <strong>Limited use commitment:</strong> Information obtained from Google APIs is
                used solely to provide the email-sending functionality requested by you inside
                MailMind and is not sold or used for advertising.
              </li>
            </ul>
          </section>

          <section className="legal-section">
            <h2>5. Secure Storage &amp; Encryption of OAuth Tokens</h2>
            <p>
              When you authorize Gmail access, MailMind stores your Google OAuth access token and
              refresh token encrypted at rest in the database using <strong>AES-256-GCM</strong>{' '}
              with a unique random initialization vector (IV) per token. The encryption key is
              supplied through backend environment configuration and is never exposed to the browser
              or returned in API responses.
            </p>
            <p>
              If an access token expires, the backend uses the encrypted refresh token to obtain a
              new access token so you do not have to re-authorize on every send. If authorization is
              revoked at Google, sending fails with a reconnection prompt and does not silently fall
              back to another account.
            </p>
            <p>
              While MailMind applies these technical safeguards, no internet-connected system can
              guarantee absolute security, and MailMind does not claim formal third-party security
              certifications (such as SOC 2 or ISO 27001).
            </p>
          </section>

          <section className="legal-section">
            <h2>6. Local Email Intelligence Processing</h2>
            <p>
              By default, MailMind analyzes email records using a built-in, rule-based{' '}
              <strong>Local Email Intelligence</strong> engine running directly on the backend
              server (summarization, priority detection, deadline/meeting parsing, and suggested
              tasks). In this default mode, email content is not sent to external generative AI
              services.
            </p>
            <p>
              Optional third-party AI integration (OpenAI) is only used if explicitly enabled by the
              server operator with an API key.
            </p>
          </section>

          <section className="legal-section">
            <h2>7. Data Storage, Security &amp; Retention</h2>
            <p>
              Account data, email records, tasks, and encrypted OAuth tokens are stored in the
              application&apos;s <strong>MySQL</strong> database. Queries are scoped by the
              authenticated user&apos;s ID to enforce strict isolation between accounts.
            </p>
            <p>
              <strong>Retention period:</strong> Data is retained while your account remains active
              or until you delete specific emails/tasks or disconnect your Gmail account. Formal
              backup and post-deletion retention schedules are{' '}
              <strong>[RETENTION PERIOD — TO BE CONFIRMED BY OPERATOR]</strong>.
            </p>
          </section>

          <section className="legal-section">
            <h2>8. Disconnecting a Gmail Account</h2>
            <p>
              You can disconnect your Gmail account at any time from{' '}
              <strong>Settings → Connected Email Accounts</strong>. Disconnecting clears the stored
              encrypted access and refresh tokens from MailMind, sets the account status to{' '}
              <code>DISCONNECTED</code>, and makes a best-effort request to revoke the token with
              Google. You can also revoke MailMind&apos;s access directly from your{' '}
              <a
                href="https://myaccount.google.com/permissions"
                target="_blank"
                rel="noopener noreferrer"
                className="legal-inline-link"
              >
                Google Account permissions page
              </a>.
            </p>
          </section>

          <section className="legal-section">
            <h2>9. User Data Deletion &amp; Account Deletion</h2>
            <p>
              Inside MailMind, you can directly delete individual email records and tasks at any
              time, and disconnect your Gmail account to remove stored OAuth tokens.
            </p>
            <p>
              At this time, a self-service &ldquo;Delete Account&rdquo; button is not yet provided
              in the UI. To request full deletion of your MailMind account and associated records,
              please contact <strong>[PRIVACY / SUPPORT EMAIL — TO BE CONFIRMED]</strong>.
            </p>
          </section>

          <section className="legal-section">
            <h2>10. Third-Party Infrastructure &amp; Services</h2>
            <p>MailMind relies on the following third-party services to operate:</p>
            <ul>
              <li><strong>Google (OAuth 2.0 &amp; Gmail API):</strong> Authenticates your Gmail connection and sends emails when you authorize <code>gmail.send</code>.</li>
              <li><strong>Vercel:</strong> Hosts the React frontend application and serves web traffic.</li>
              <li><strong>Render:</strong> Hosts the Spring Boot backend API service.</li>
              <li><strong>Aiven:</strong> Hosts the managed MySQL database storing application data.</li>
            </ul>
            <p>
              Each provider processes technical data (such as IP addresses, request logs, or hosted
              application data) under its own privacy policy and terms.
            </p>
          </section>

          <section className="legal-section">
            <h2>11. Your Rights &amp; Contact Information</h2>
            <p>
              Depending on your jurisdiction, you may have the right to access, correct, export, or
              request deletion of your personal data, and to withdraw consent for Gmail integration
              at any time by disconnecting your account.
            </p>
            <p>
              For privacy questions, data requests, or account deletion requests, please contact:{' '}
              <strong>[CONTACT EMAIL — TO BE CONFIRMED]</strong>.
            </p>
          </section>

          <div className="legal-footer-nav">
            <a href="/terms" className="legal-inline-link" onClick={(e) => handleLink(e, '/terms')}>
              Read Terms of Service →
            </a>
            <a href="/" className="secondary-btn compact-btn" onClick={(e) => handleLink(e, '/')}>
              <ArrowLeft size={14} /> Return to MailMind
            </a>
          </div>
        </article>
      </main>
    </div>
  )
}

export default PrivacyPolicyPage
