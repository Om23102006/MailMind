import { Mail, ArrowLeft, FileText } from 'lucide-react'

function TermsOfServicePage({ onNavigate }) {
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
            <a href="/privacy" className="legal-nav-link" onClick={(e) => handleLink(e, '/privacy')}>
              Privacy Policy
            </a>
            <a href="/terms" className="legal-nav-link active" onClick={(e) => handleLink(e, '/terms')}>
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
            <span className="legal-badge"><FileText size={13} /> Legal</span>
            <h1>Terms of Service</h1>
            <p className="legal-meta">
              Effective date: <strong>[CONFIRM EFFECTIVE DATE]</strong> · Last updated: December 29, 2026
            </p>
            <div className="legal-notice">
              <strong>Note:</strong> These Terms of Service reflect MailMind&apos;s current features
              and limitations. Bracketed fields (operator identity, contact email, and governing law)
              must be confirmed by the project owner before public commercial use.
            </div>
          </div>

          <section className="legal-section">
            <h2>1. Acceptance of Terms</h2>
            <p>
              By creating an account or accessing MailMind (&ldquo;the Service&rdquo;), you agree to
              be bound by these Terms of Service and our{' '}
              <a href="/privacy" className="legal-inline-link" onClick={(e) => handleLink(e, '/privacy')}>
                Privacy Policy
              </a>
              . If you do not agree with these terms, do not use the Service.
            </p>
          </section>

          <section className="legal-section">
            <h2>2. Description of MailMind Services</h2>
            <p>
              MailMind is a multi-user email productivity application that allows registered users to:
            </p>
            <ul>
              <li>Store, organize, search, and manage private email records and drafts.</li>
              <li>Analyze email text using built-in, rule-based Local Email Intelligence (summaries, priority assessment, deadline/meeting detection, and suggested tasks).</li>
              <li>Create, edit, filter, and track personal tasks and action items.</li>
              <li>Optionally connect their own Gmail account via Google OAuth 2.0 to send emails using the official Gmail API (<code>gmail.send</code>).</li>
            </ul>
          </section>

          <section className="legal-section">
            <h2>3. Account Registration &amp; Responsibilities</h2>
            <p>
              You must provide accurate information when creating an account and keep your login
              credentials confidential. You are responsible for all activity that occurs under your
              account. If you believe your account has been compromised, sign out, revoke any
              connected Gmail permissions, and contact the operator immediately.
            </p>
          </section>

          <section className="legal-section">
            <h2>4. Gmail Integration &amp; User-Authorized Email Sending</h2>
            <p>
              Connecting a Gmail account is optional and uses Google OAuth 2.0. By connecting your
              account, you authorize MailMind to send emails on your behalf through Google&apos;s
              Gmail API strictly when you initiate a send action.
            </p>
            <ul>
              <li>You remain solely responsible for the recipients, subject lines, content, and legality of every email sent from your connected Gmail account.</li>
              <li>You must comply with Google&apos;s Gmail Program Policies and sending limits.</li>
              <li>Drafts saved using <strong>Save as draft</strong> are stored only inside MailMind and are not delivered externally.</li>
              <li>You may disconnect your Gmail account at any time in <strong>Settings → Connected Email Accounts</strong> or via your Google Account permissions.</li>
            </ul>
          </section>

          <section className="legal-section">
            <h2>5. Acceptable Use</h2>
            <p>
              You agree to use MailMind only for lawful, legitimate personal, educational, or
              business productivity purposes and in compliance with all applicable laws and
              regulations.
            </p>
          </section>

          <section className="legal-section">
            <h2>6. Prohibited Activities</h2>
            <p>You may not use MailMind to:</p>
            <ul>
              <li>Send spam, bulk unsolicited email, phishing messages, malware, or deceptive communications.</li>
              <li>Impersonate another person, organization, or email sender address.</li>
              <li>Attempt to access, modify, or delete another user&apos;s account, emails, tasks, or OAuth tokens.</li>
              <li>Probe, bypass, or disrupt authentication, rate limits, CORS policies, or server infrastructure.</li>
              <li>Upload or transmit unlawful, abusive, or infringing content.</li>
            </ul>
          </section>

          <section className="legal-section">
            <h2>7. Security &amp; Account Responsibilities</h2>
            <p>
              MailMind implements standard security measures including salted password hashing,
              JWT-based authentication, per-user data isolation, rate limiting, and AES-256-GCM
              encryption for stored OAuth tokens. However, you are responsible for securing your own
              device, browser session, and Google account (including enabling 2-Step Verification on
              your Google account).
            </p>
          </section>

          <section className="legal-section">
            <h2>8. Service Availability &amp; Limitations</h2>
            <p>
              MailMind is provided on an <strong>&ldquo;as is&rdquo; and &ldquo;as available&rdquo;</strong>{' '}
              basis without uptime guarantees. Third-party infrastructure (such as Vercel, Render,
              Aiven, and Google APIs) may experience delays, maintenance, rate limits, or outages
              outside our control.
            </p>
            <p>
              Local Email Intelligence uses deterministic, rule-based text processing and may miss
              context or misclassify ambiguous dates or priorities. Always verify critical deadlines
              and email contents before acting on them.
            </p>
          </section>

          <section className="legal-section">
            <h2>9. Intellectual Property</h2>
            <p>
              The MailMind application code, interface design, branding, and documentation belong to{' '}
              <strong>[OPERATOR / LEGAL NAME — TO BE CONFIRMED]</strong> (excluding third-party
              open-source libraries and trademarks such as Google/Gmail). You retain ownership of the
              email content and tasks you store in your private workspace.
            </p>
          </section>

          <section className="legal-section">
            <h2>10. Limitation of Liability</h2>
            <p>
              To the maximum extent permitted by applicable law, the operator of MailMind shall not
              be liable for any indirect, incidental, special, or consequential damages — including
              lost data, undelivered or misdirected emails, or missed deadlines — arising from your
              use of or inability to use the Service.
            </p>
          </section>

          <section className="legal-section">
            <h2>11. Termination</h2>
            <p>
              You may stop using MailMind and disconnect your Gmail account at any time. We reserve
              the right to suspend or terminate accounts that violate these Terms, abuse the email
              sending functionality, or pose a security risk to other users or the Service.
            </p>
          </section>

          <section className="legal-section">
            <h2>12. Changes to Terms &amp; Governing Law</h2>
            <p>
              These Terms may be updated from time to time as MailMind evolves. The &ldquo;Last
              updated&rdquo; date at the top of this page will reflect revisions. Continued use of
              the Service after updates constitutes acceptance of the revised Terms.
            </p>
            <p>
              <strong>Governing law:</strong> [JURISDICTION / GOVERNING LAW — TO BE CONFIRMED].
            </p>
          </section>

          <section className="legal-section">
            <h2>13. Contact Information</h2>
            <p>
              If you have questions about these Terms of Service, please contact:{' '}
              <strong>[CONTACT EMAIL — TO BE CONFIRMED]</strong>.
            </p>
          </section>

          <div className="legal-footer-nav">
            <a href="/privacy" className="legal-inline-link" onClick={(e) => handleLink(e, '/privacy')}>
              ← Read Privacy Policy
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

export default TermsOfServicePage
