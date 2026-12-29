# MailMind — Multi-User Email Intelligence & Productivity Platform

MailMind is a full-stack, multi-user web application that helps users organize email records, extract deadlines and meetings, assess priority, and convert actionable items into tracked tasks — **completely free**, using a built-in Java rule-based **Local Email Intelligence Engine** (with optional OpenAI support and automatic fallback).

---

## Problem Statement

Modern inboxes mix critical deadlines, meeting schedules, and routine updates. Paid AI email assistants require ongoing API credits and send private email content to third-party servers. MailMind provides a private, multi-user workspace with zero-cost offline email intelligence and integrated task tracking.

---

## Key Features

- **Multi-User Authentication & Session Security**
  - Register with full name, email, password, and confirm password (email uniqueness & password strength enforced)
  - Login, persistent JWT sessions, automatic logout on token expiration / HTTP `401`
  - Password hashing using **PBKDF2WithHmacSHA256** (120,000 iterations, random 16-byte salt, constant-time verification)
  - Per-IP sliding-window rate limiting on `/api/auth/login` and `/api/auth/register`
- **Strict Multi-User Data Isolation**
  - Every email, task, AI analysis, and dashboard metric belongs to the authenticated user (`user_id` FK)
  - Backend never trusts a frontend-supplied user ID — all ownership checks use the verified JWT principal
  - Cross-user access attempts explicitly return **HTTP `403 Forbidden`**
- **Email Record Management**
  - Add/save email records & drafts privately in MySQL *(note: external SMTP sending is not enabled)*
  - View details, multi-field search, important/star toggle, read/unread toggle, and delete
- **Local Email Intelligence Engine (`LOCAL INTELLIGENCE — FREE`)**
  - Extractive email summarization (strips greetings/signatures, preserves key requests, dates, and meetings)
  - Priority classification (`HIGH` / `MEDIUM` / `LOW`) with clear reasoning
  - Context-aware date classification (`DEADLINE`, `MEETING`, `APPOINTMENT`, `OTHER`)
  - Structured meeting detection (title/context, date, time)
  - Action-item extraction separated from informational meeting sentences
  - Suggested task generation with context-matched deadlines and duplicate prevention
  - Optional OpenAI mode (`MAILMIND_AI_PROVIDER=openai`) with automatic fallback on missing key, HTTP `429`, or network errors
- **Complete Task Management**
  - Create, view, edit inline, delete, filter (All / Pending / Completed), priorities, due dates, descriptions
  - One-click creation from email intelligence suggestions with duplicate prevention
- **Live Dashboard**
  - Real MySQL counts: Total Emails, Unread Emails, Important Emails, Pending Tasks, Completed Tasks, Upcoming Deadlines
  - Quick actions, Recent Emails, Upcoming Deadlines, Action Items, and Intelligence status

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 4.0.11, Spring Data JPA, Hibernate 7, Spring WebMVC, Jakarta Validation, Maven |
| **Database** | MySQL 8.0 |
| **Auth & Security** | RFC 7519 HS256 JWT (Java `HmacSHA256`), PBKDF2WithHmacSHA256 password hashing, Servlet `OncePerRequestFilter`, Rate Limiting |
| **Frontend** | React 19, Vite 8, Axios, Lucide React, Responsive CSS |

---

## Architecture

```text
React 19 (Vite :5173)
   │  Axios + Authorization: Bearer <JWT>
   ▼
Spring Boot 4 REST API (:8080)
   ├── JwtAuthenticationFilter (verifies JWT on all protected /api/** routes)
   ├── Controllers (Auth, Email, Task, Dashboard, Ai, Health)
   ├── Services (Ownership checks, Business Logic, LocalEmailIntelligenceService, Optional OpenAI)
   ├── Repositories (Spring Data JPA, parameterized queries scoped by owner.id)
   ▼
MySQL 8.0 (:3306) — database: mailmind
   ├── users
   ├── emails (FK: user_id → users.id)
   └── tasks  (FK: user_id → users.id, optional FK: email_id → emails.id)
```

---

## Folder Structure

```text
MailMind/
├── backend/
│   ├── src/main/java/com/mailmind/backend/
│   │   ├── config/        (CorsConfig, SecurityConfig)
│   │   ├── controller/    (Auth, Email, Task, Dashboard, Ai)
│   │   ├── dto/           (Request/Response Java 21 records)
│   │   ├── entity/        (User, Email, Task)
│   │   ├── exception/     (GlobalExceptionHandler + typed exceptions)
│   │   ├── repository/    (UserRepository, EmailRepository, TaskRepository)
│   │   ├── security/      (JwtService, PasswordService, JwtAuthenticationFilter, AuthRateLimiter, CurrentUserProvider, AuthenticatedUser)
│   │   └── service/       (Auth, Email, Task, Dashboard, LocalEmailIntelligence, Ai)
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── application-prod.properties
│   ├── src/test/java/     (Unit tests for Auth, JWT, Password, Data Isolation, Email, Task, AI, Local Engine)
│   └── .env.example
├── frontend/
│   ├── src/
│   │   ├── components/    (AuthScreen, EmailRow, TaskRow, EmailDetailModal, ComposeModal)
│   │   ├── services/      (api.js — Axios + JWT interceptor + 401 auto-logout)
│   │   ├── utils/         (formatters.js)
│   │   ├── App.jsx
│   │   ├── App.css
│   │   └── index.css
│   └── .env.example
├── API_DOCUMENTATION.md
├── DEPLOYMENT.md
└── README.md
```

---

## Prerequisites

- Java 21 JDK
- Node.js 18+ and npm
- MySQL 8.0

---

## Local Setup & Startup

### 1. Database Setup (MySQL)

```sql
CREATE DATABASE IF NOT EXISTS mailmind;
CREATE USER IF NOT EXISTS 'mailmind_app'@'localhost' IDENTIFIED BY 'your_strong_password';
GRANT ALL PRIVILEGES ON mailmind.* TO 'mailmind_app'@'localhost';
FLUSH PRIVILEGES;
```

> **Note for existing databases created before multi-user auth:** Hibernate `ddl-auto=update` adds nullable `user_id` columns to `emails` and `tasks`. Existing rows created before auth have `user_id = NULL` and are inaccessible (403) until assigned to a registered user:
> ```sql
> UPDATE emails SET user_id = 1 WHERE user_id IS NULL;
> UPDATE tasks  SET user_id = 1 WHERE user_id IS NULL;
> ```

### 2. Configure Backend Environment (`backend/.env`)

Copy `backend/.env.example` to `backend/.env` and set your values (never commit `.env`):

```properties
PORT=8080
DB_URL=jdbc:mysql://localhost:3306/mailmind
DB_USERNAME=mailmind_app
DB_PASSWORD=your_strong_password
JWT_SECRET=replace_with_a_random_secret_at_least_32_characters_long
JWT_EXPIRATION=86400000
CORS_ALLOWED_ORIGINS=http://localhost:5173
MAILMIND_AI_PROVIDER=local
OPENAI_API_KEY=
```

### 3. Start Backend

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

### 4. Configure & Start Frontend

```powershell
cd frontend
npm install
npm run dev
```

Open **http://localhost:5173**, register your first account, and start organizing emails.

---

## Testing

```powershell
# Backend unit tests
cd backend
.\mvnw.cmd test "-Dtest=PasswordServiceTest,JwtServiceTest,AuthServiceTest,DataIsolationTest,EmailServiceTest,TaskServiceTest,AiServiceTest,LocalEmailIntelligenceServiceTest"

# Frontend lint & production build
cd frontend
npm run lint
npm run build
```

---

## Security Highlights

- Zero hardcoded database passwords, API keys, or JWT secrets
- PBKDF2WithHmacSHA256 password hashing with random salt & constant-time comparison
- RFC 7519 HS256 JWT validation with constant-time signature checks
- Fail-closed servlet auth filter protecting all `/api/**` routes except `/api/health`, `/api/auth/login`, `/api/auth/register`
- Per-IP rate limiting on authentication endpoints
- Strict ownership checks (`403 Forbidden` on cross-user access)
- Parameterized JPA queries preventing SQL injection
- Environment-based CORS origins
- `.env` and `.env.*` excluded from Git at root, `backend/`, and `frontend/`

---

## Documentation & Screenshots

- [API_DOCUMENTATION.md](./API_DOCUMENTATION.md) — Full REST API reference
- [DEPLOYMENT.md](./DEPLOYMENT.md) — Production deployment checklist and hosting requirements
- **Screenshots:** *(Add screenshots of Login/Register, Dashboard, Email Intelligence Modal, and Tasks after running locally.)*
