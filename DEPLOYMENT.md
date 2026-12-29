# MailMind Deployment Guide

This guide explains how to deploy MailMind safely when you are ready. **Do not commit real secrets or `.env` files to Git.**

---

## 1. Deployment Architecture

```text
[Browser] ──HTTPS──▶ [Static Frontend Host (React/Vite dist/)]
                              │
                              │ HTTPS + Authorization: Bearer <JWT>
                              ▼
                     [Java 21 Backend Host (Spring Boot JAR)]
                              │
                              │ JDBC (TLS recommended)
                              ▼
                     [Managed MySQL 8.0 Database]
```

---

## 2. Hosting & Cost Transparency

Hosting tiers and pricing change frequently. Always verify current limits before signing up:
- **Frontend (static hosting):** Many static hosts (e.g., Netlify, Vercel, Cloudflare Pages) offer free tiers for personal/student React builds — verify current terms.
- **Backend (Java 21 container / JAR hosting):** Some platforms (e.g., Render, Railway, Fly.io) offer limited free/trial tiers or low-cost monthly plans — free tiers may sleep when idle or require a payment method.
- **Database (MySQL 8.0):** Managed MySQL providers (e.g., Aiven, PlanetScale, Railway, TiDB Cloud) vary widely on free-tier availability and storage/connection limits — check current pricing before provisioning.
- **Email Intelligence:** **Free** — `MAILMIND_AI_PROVIDER=local` runs completely inside the Java backend with zero external API costs. Optional OpenAI usage requires paid API credits.

---

## 3. Build Artifacts

### Backend (Runnable JAR)
```powershell
cd backend
.\mvnw.cmd package -DskipTests
```
Output: `backend/target/backend-0.0.1-SNAPSHOT.jar`
Run command:
```bash
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

### Frontend (Static Production Bundle)
```powershell
cd frontend
npm ci
npm run build
```
Output directory: `frontend/dist/`

---

## 4. Required Environment Variables

### Backend

| Variable | Required | Example | Purpose |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Yes | `prod` | Activates `application-prod.properties` |
| `PORT` | Optional | `8080` | Server port (usually injected by host) |
| `DB_URL` | Yes | `jdbc:mysql://db-host:3306/mailmind?useSSL=true` | MySQL 8 JDBC URL |
| `DB_USERNAME` | Yes | `mailmind_app` | MySQL username |
| `DB_PASSWORD` | Yes | *(secret)* | MySQL password |
| `JWT_SECRET` | Yes | *(32+ random chars)* | Signing key for HS256 JWT tokens |
| `JWT_EXPIRATION` | Optional | `86400000` | Token lifetime in ms (24 hours) |
| `CORS_ALLOWED_ORIGINS` | Yes | `https://your-frontend.example.com` | Comma-separated exact origins (no trailing slash) |
| `MAILMIND_AI_PROVIDER` | Optional | `local` | `local` (free) or `openai` (optional) |
| `OPENAI_API_KEY` | Optional | *(secret)* | Only needed if `MAILMIND_AI_PROVIDER=openai` |
| `OPENAI_MODEL` | Optional | `gpt-4o-mini` | Optional OpenAI model override |

Generate a strong `JWT_SECRET` locally:
```powershell
# PowerShell (64 random hex characters)
-join ((1..32) | ForEach-Object { '{0:x2}' -f (Get-Random -Maximum 256) })
```

### Frontend (Build-Time)

| Variable | Required | Example |
|---|---|---|
| `VITE_API_BASE_URL` | Yes | `https://your-backend.example.com/api` |

---

## 5. Connecting Frontend, Backend & CORS

1. Deploy the **MySQL 8.0** database first and note the connection URL, username, and password.
2. Deploy the **backend** JAR with `SPRING_PROFILES_ACTIVE=prod`, database vars, `JWT_SECRET`, and `MAILMIND_AI_PROVIDER=local`.
3. Note the backend HTTPS URL (e.g., `https://mailmind-api.example.com`).
4. Deploy the **frontend** with `VITE_API_BASE_URL=https://mailmind-api.example.com/api` set **before** running `npm run build`.
5. Update the backend's `CORS_ALLOWED_ORIGINS` to match the exact frontend HTTPS origin (no trailing slash, comma-separated if multiple) and restart the backend.

---

## 6. Post-Deployment Verification Checklist

1. `GET https://your-backend/api/health` returns `200 OK` with `"status": "UP"`.
2. `GET https://your-backend/api/emails` **without** a token returns `401 Unauthorized`.
3. Open your frontend HTTPS URL:
   - Register **User A**, save an email record, run **Analyze Email** (`LOCAL INTELLIGENCE — FREE`), add a task, refresh page (session persists).
   - Register **User B** in an incognito window: confirm User B sees **0 emails**, **0 tasks**, and cannot access User A's records (`403 Forbidden` via API).
4. Confirm browser DevTools console shows zero CORS or mixed-content errors.
5. Verify no secrets appear in the frontend bundle or Git history.
