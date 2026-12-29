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
            <p className="legal-meta">Last updated: December 29, 2026</p>
          </div>

          <section className="legal-section">
            <h2>1. Introduction &amp; Operator Information</h2>
            <p>
              MailMind (&ldquo;the Service&rdquo;) is a multi-user email productivity and
              email-intelligence web application operated by the <strong>MailMind Project</strong>.
              This Privacy Policy explains what information is collected, how it is used and
              protected, and what choices you have when using MailMind.
            </p>
          </section>

          <section className="legal-section">
            <h2>2. Account Registration &amp; Authentication</h2>
            <p>
              When you register for a MailMind account, we collect your full name, email address,
              and a password. Passwords are never stored in plain text; they are hashed using
              PBKDF2WithHmacSHA256 with a unique random salt before being stored.
            </p>
            <p>
              Authentication uses signed JSON Web Tokens (JWT). Your browser stores the session
              token locally so you remain signed in until the token expires or you sign out. All
              protected API requests require a valid token, and each user can only access records
              belonging to their own account.
            </p>
          </section>

          <section className="legal-section">
            <h2>3. Personal Information &amp; Workspace Data Collected</h2>
            <ul>
              <li><strong>Account details:</strong> Full name, email address, account role, and creation/update timestamps.</li>
              <li><strong>Email records &amp; drafts:</strong> Sender name and email address, recipient(s) (To, CC, BCC), subject, message body (plain text or HTML), category, read/important flags, folder (such as Inbox or Sent), and timestamps.</li>
              <li><strong>Tasks &amp; action items:</strong> Task title, optional description, due date, priority, completion status, and optional reference to a source email record.</li>
              <li><strong>Connected email account metadata:</strong> Connected Gmail address, provider name, connection status, granted OAuth scope, and token expiration timestamp.</li>
              <li><strong>Security &amp; operational logs:</strong> Basic request and error metadata (such as HTTP status codes and rate-limiting timestamps) used to protect authentication and email-sending endpoints.</li>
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
                <strong>Permissions requested:</strong>{' '}
                <code>https://www.googleapis.com/auth/gmail.send</code> (along with{' '}
                <code>openid</code> and <code>email</code> scopes to verify and display the connected
                Gmail address).
              </li>
              <li>
                <strong>No password sharing:</strong> MailMind never asks for, receives, or stores
                your Gmail password or a shared App Password.
              </li>
              <li>
                <strong>Sending emails on your behalf:</strong> MailMind sends an email only when
                you explicitly compose a message and click <strong>Send via Gmail</strong>. Each
                user sends exclusively from their own connected Gmail account; MailMind never sends
                from another user&apos;s account or a shared global sender.
              </li>
              <li>
                <strong>Limited use:</strong> Information obtained from Google APIs is used solely
                to provide the email-sending features you request inside MailMind and is not sold
                or used for advertising.
              </li>
            </ul>
          </section>

          <section className="legal-section">
            <h2>5. Secure Storage &amp; Encryption of OAuth Tokens</h2>
            <p>
              When you authorize Gmail access, MailMind stores your Google OAuth access token and
              refresh token encrypted at rest in the database using <strong>AES-256-GCM</strong>{' '}
              with a unique random initialization vector (IV) per token. The encryption key is
              configured through backend environment variables and is never exposed to the browser
              or returned in API responses.
            </p>
            <p>
              If an access token expires, the backend uses the encrypted refresh token to obtain a
              new access token automatically. If authorization is revoked at Google, sending stops
              with a reconnection prompt and never silently falls back to another account.
            </p>
            <p>
              While MailMind uses these safeguards to protect user data, no internet-connected
              system can guarantee absolute security.
            </p>
          </section>

          <section className="legal-section">
            <h2>6. Local Email Intelligence Processing</h2>
            <p>
              By default, MailMind analyzes email records using a built-in, rule-based{' '}
              <strong>Local Email Intelligence</strong> engine running on the backend server
              (summarization, priority detection, deadline and meeting extraction, and suggested
              tasks). In this default mode, email content is not sent to external generative AI
              services.
            </p>
            <p>
              Optional third-party AI integration (OpenAI) is disabled by default and is only used
              if explicitly enabled by the server operator with a valid API key.
            </p>
          </section>

          <section className="legal-section">
            <h2>7. Data Storage &amp; Retention</h2>
            <p>
              Account information, email records, tasks, and encrypted OAuth credentials are stored
              in the application&apos;s <strong>MySQL</strong> database. Queries are scoped by the
              authenticated user&apos;s ID to enforce isolation between accounts.
            </p>
            <p>
              MailMind retains user account information and application data while the account
              remains active. Users may delete individual email records and tasks at any time inside
              the application.
            </p>
            <p>
              When a verified account-deletion request is received, personal information, associated
              email records, tasks, and stored OAuth credentials are removed from the active
              database. Copies of deleted information may temporarily remain in protected database
              backups until those backups expire or are rotated according to the hosting
              provider&apos;s retention schedule. MailMind cannot guarantee immediate erasure from
              every backup archive or independent third-party system.
            </p>
          </section>

          <section className="legal-section">
            <h2>8. Disconnecting a Gmail Account</h2>
            <p>
              You can disconnect your Gmail account at any time in{' '}
              <strong>Settings → Connected Email Accounts</strong>. Disconnecting clears the stored
              encrypted access and refresh tokens from MailMind, updates the connection status to{' '}
              <code>DISCONNECTED</code>, and makes a best-effort request to revoke the OAuth token
              with Google. You may also revoke access directly at any time from your{' '}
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
            <h2>9. Account Deletion</h2>
            <p>
              You can permanently delete your MailMind account directly inside the application from{' '}
              <strong>Settings → Danger Zone → Delete Account</strong>. After confirming your
              password and acknowledging that deletion is permanent, MailMind immediately removes
              your account, email records, tasks, and connected Gmail credentials from the active
              database and attempts to revoke your Google OAuth token.
            </p>
            <p>
              If you are unable to access your account and need manual deletion assistance, email{' '}
              <a href="mailto:omsawlani3@gmail.com" className="legal-inline-link">
                omsawlani3@gmail.com
              </a>{' '}
              from the email address associated with your account.
            </p>
          </section>

          <section className="legal-section">
            <h2>10. Third-Party Infrastructure &amp; Services</h2>
            <p>MailMind uses the following third-party providers to deliver the Service:</p>
            <ul>
              <li><strong>Google (OAuth 2.0 &amp; Gmail API):</strong> Authorizes Gmail connections and sends emails when you grant <code>gmail.send</code> permission.</li>
              <li><strong>Vercel:</strong> Hosts the React frontend application.</li>
              <li><strong>Render:</strong> Hosts the Spring Boot backend API.</li>
              <li><strong>Aiven:</strong> Hosts the managed MySQL database.</li>
            </ul>
            <p>
              Each provider processes technical and hosted data in accordance with its own privacy
              policy and security practices.
            </p>
          </section>

          <section className="legal-section">
            <h2>11. Your Rights &amp; Contact Information</h2>
            <p>
              Depending on applicable law, you may request access to, correction of, or deletion of
              your personal information, and you may withdraw Gmail sending permission at any time
              by disconnecting your Gmail account.
            </p>
            <p>
              For privacy inquiries, support, or account-deletion requests, contact the MailMind
              Project at{' '}
              <a href="mailto:omsawlani3@gmail.com" className="legal-inline-link">
                omsawlani3@gmail.com
              </a>.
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
