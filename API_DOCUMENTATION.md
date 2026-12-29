# MailMind REST API Documentation

Base URL (local): `http://localhost:8080/api`

All protected endpoints require the HTTP header:

```text
Authorization: Bearer <JWT_TOKEN>
```

Error responses use a consistent JSON format:

```json
{
  "timestamp": "2026-12-28T12:00:00",
  "status": 401,
  "error": "Unauthorized",
  "message": "Authentication is required. Please log in.",
  "path": "/api/emails",
  "validationErrors": null
}
```

---

## 1. Health Check (Public)

### `GET /api/health`
Returns backend status.

- **Response `200 OK`:**
  ```json
  { "status": "UP", "application": "MailMind", "message": "MailMind backend is running successfully" }
  ```

---

## 2. Authentication (`/api/auth`)

### `POST /api/auth/register` *(Public, Rate-limited)*
Creates a new user account and returns a JWT token.

- **Request Body:**
  ```json
  {
    "fullName": "Alice Smith",
    "email": "alice@example.com",
    "password": "StrongPassword1",
    "confirmPassword": "StrongPassword1"
  }
  ```
- **Validation:** Full name (2–120 chars), valid unique email (`409 Conflict` if exists), password ≥ 8 chars with uppercase + lowercase + digit, `password === confirmPassword`.
- **Response `201 Created`:**
  ```json
  {
    "token": "<jwt>",
    "tokenType": "Bearer",
    "expiresIn": 86400000,
    "user": { "id": 1, "fullName": "Alice Smith", "email": "alice@example.com", "role": "USER", "createdAt": "..." }
  }
  ```

### `POST /api/auth/login` *(Public, Rate-limited)*
Authenticates an existing user.

- **Request Body:** `{ "email": "alice@example.com", "password": "StrongPassword1" }`
- **Response `200 OK`:** Same `AuthResponseDTO` as register.
- **Errors:** `401 Unauthorized` on invalid credentials, `429 Too Many Requests` when rate limit exceeded.

### `GET /api/auth/me` *(Protected)*
Returns the currently authenticated user profile (never includes password hash).

### `POST /api/auth/logout` *(Protected)*
Confirms logout. Client discards the stateless JWT token.

---

## 3. Dashboard (`/api/dashboard`) *(Protected)*

### `GET /api/dashboard/stats`
Returns real MySQL counts strictly scoped to the authenticated user:

```json
{
  "totalEmails": 12,
  "unreadEmails": 3,
  "importantEmails": 4,
  "pendingTasks": 5,
  "completedTasks": 2,
  "totalTasks": 7,
  "upcomingDeadlines": 2
}
```

---

## 4. Emails (`/api/emails`) *(Protected, Ownership-Enforced)*

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/emails` | List user's emails (optional `?folder=`, `?important=true`, `?read=false`). |
| `GET` | `/api/emails/important` | List user's important emails. |
| `GET` | `/api/emails/search?q=keyword` | Case-insensitive search across user's sender name, sender email, subject, and body. |
| `GET` | `/api/emails/{id}` | Get email details (`404` if missing, `403` if owned by another user). |
| `POST` | `/api/emails` | Save a new email record/draft (`201 Created`). |
| `PATCH` | `/api/emails/{id}/important` | Toggle important (or set explicitly with `?value=true/false`). |
| `PATCH` | `/api/emails/{id}/read` | Mark read/unread (`?value=true` or `false`). |
| `DELETE` | `/api/emails/{id}` | Delete email (`204 No Content`). |

---

## 5. Tasks (`/api/tasks`) *(Protected, Ownership-Enforced)*

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/tasks` | List user's tasks (optional `?completed=true/false`). |
| `GET` | `/api/tasks/{id}` | Get task details (`404`/`403`). |
| `POST` | `/api/tasks` | Create a task (`201 Created`). Prevents duplicate `(emailId, title)` per user (`400 Bad Request`). Validates source `emailId` ownership (`403`). |
| `PUT` | `/api/tasks/{id}` | Update task `title`, `description`, `dueDate`, `priority`, `completed`. |
| `PATCH` | `/api/tasks/{id}/complete` | Toggle completion (or `?value=true/false`). |
| `DELETE` | `/api/tasks/{id}` | Delete task (`204 No Content`). |

---

## 6. Email Intelligence (`/api/ai`) *(Protected, Ownership-Enforced)*

### `GET /api/ai/status`
Returns the active engine (`Local Intelligence` by default, or `OpenAI` if configured). Never exposes API keys.

### `POST /api/ai/emails/{id}/analyze`
Analyzes an email owned by the authenticated user (`403` for another user's email).

- **Response `200 OK`:**
  ```json
  {
    "emailId": 1,
    "analysisMode": "LOCAL",
    "fallbackUsed": false,
    "fallbackReason": null,
    "summary": "Complete MailMind project documentation. Submit documentation by 30 December 2026.",
    "priority": "HIGH",
    "priorityReason": "Contains urgent/important keyword \"urgent\"; time-sensitive deadline detected (30 Dec 2026).",
    "deadlines": ["Submit documentation by 30 December 2026 (30 Dec 2026)"],
    "actionItems": ["Complete MailMind project documentation", "Submit documentation by 30 December 2026"],
    "meetingDetails": ["Project review meeting — Date: 29 Dec 2026, Time: 11:00 AM"],
    "suggestedTasks": [
      {
        "title": "Complete MailMind project documentation",
        "dueDate": "2026-12-30",
        "priority": "HIGH",
        "alreadyExists": false
      }
    ],
    "suggestedReply": "",
    "model": "local-rule-engine-v2",
    "classifiedDates": [
      {
        "type": "DEADLINE",
        "label": "Submit documentation by 30 December 2026 (30 Dec 2026)",
        "date": "2026-12-30",
        "context": "Submit documentation by 30 December 2026"
      },
      {
        "type": "MEETING",
        "label": "Meeting: 29 Dec 2026",
        "date": "2026-12-29",
        "context": "Project review meeting on 29 December 2026 at 11:00 AM"
      }
    ]
  }
  ```
