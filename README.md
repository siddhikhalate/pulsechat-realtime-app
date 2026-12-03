# PulseChat — Real-Time 1-to-1 & Group Chat Application

### 🔴 [Live Demo](https://frontend-zeta-murex-40.vercel.app) | [Swagger API Docs](https://pulsechat-backend-jnvi.onrender.com/swagger-ui.html)

**Seeded Recruiter Demo Accounts** (open two browser tabs to test live messaging immediately):
| Account | Username | Password | Role |
| :--- | :--- | :--- | :--- |
| Demo User 1 | `alex` | `Demo@1234` | Member of `General Lounge` |
| Demo User 2 | `priya` | `Demo@1234` | Member of `General Lounge` |

> **Note:** The backend runs on Render's free tier and sleeps after 15 minutes of inactivity. The first request may take ~30–50 seconds to wake up; subsequent messages are instant.

A production-style full-stack real-time messaging application built with **Java 17, Spring Boot 3, WebSocket STOMP, JWT Security, PostgreSQL, Redis, and React + TypeScript**.

[![CI/CD Pipeline](https://github.com/siddhikhalate/pulsechat-realtime-app/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/siddhikhalate/pulsechat-realtime-app/actions)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.3-brightgreen)
![React](https://img.shields.io/badge/React-18%20%2B%20TypeScript-blue)
[![Live Demo](https://img.shields.io/badge/Live%20Demo-Online-success)](https://frontend-zeta-murex-40.vercel.app)

---

## Preview

![PulseChat demo](docs/demo-chat.gif)

---

## Problem & Solution

**Problem:** Standard HTTP polling wastes bandwidth and feels sluggish for chat, while naive WebSocket demos often skip authentication, room-level authorization, message persistence, and presence tracking.  
**Solution:** PulseChat combines stateless **JWT authentication** (enforced on both REST APIs and STOMP WebSocket `CONNECT`/`SUBSCRIBE` frames), **PostgreSQL** for durable paginated chat history with duplicate-send protection, and **Redis TTL keys** for accurate online/offline presence.

---

## Features

- 🔐 **Auth & Security:** Register, BCrypt password hashing, stateless JWT login, and logout presence cleanup.
- 🔍 **User Directory & Search:** Search registered users by username or display name with live online status.
- 💬 **1-to-1 & Group Chat:** Canonical direct rooms (no duplicates) and multi-member group rooms with member management.
- ⚡ **Live STOMP Messaging:** Instant message delivery over WebSockets persisted to PostgreSQL.
- 📜 **Paginated History:** Load older messages cleanly without overwhelming initial page load.
- 🟢 **Redis Online Presence:** Green dot synced across clients using Redis TTL keys and periodic heartbeats.
- ✍️ **Typing Indicators:** Real-time `"User is typing..."` notifications scoped per room.
- 🔔 **Unread Message Badges:** Per-member `last_read_at` tracking with live unread counters.
- 🔄 **Auto-Reconnect:** Automatic STOMP reconnection with missed-message refresh.
- 🛡️ **Duplicate Protection:** Client UUID `clientMessageId` + DB unique constraint `(sender_id, client_message_id)` prevents duplicate messages on retries.

---

## Tech Stack

| Layer | Technology | Why Chosen |
| :--- | :--- | :--- |
| **Backend** | Java 17, Spring Boot 3.5.3 | Industry-standard enterprise REST + WebSocket framework |
| **Security** | Spring Security, JWT (`jjwt`), BCrypt | Stateless auth verified on every REST call and STOMP frame |
| **Real-Time** | Spring WebSocket + STOMP, `@stomp/stompjs` | Structured pub/sub destinations (`/topic/...`, `/app/...`) with heartbeats & reconnect |
| **Database** | PostgreSQL (Local dev / Neon cloud) | ACID persistence, relational room membership, indexed pagination |
| **Presence Cache** | Redis (Upstash TLS in cloud) | O(1) online tracking with automatic TTL expiry for crashed tabs |
| **Frontend** | React 18, TypeScript, Vite, Tailwind CSS | Type-safe component architecture with fast builds and responsive UI |
| **API Docs** | springdoc OpenAPI (Swagger UI) | Interactive endpoint testing with Bearer JWT Authorize button |
| **CI/CD & Cloud** | GitHub Actions, Docker, Render, Vercel | Free-tier automated testing, container build, and cloud hosting |

---

## Architecture Diagram

```mermaid
flowchart LR
    B1["Browser Tab 1 (React + TS)"] -->|HTTPS REST + WSS STOMP| BE["Spring Boot 3 Backend (Render / Docker)"]
    B2["Browser Tab 2 (React + TS)"] -->|HTTPS REST + WSS STOMP| BE
    BE -->|JPA / Hibernate| PG[("PostgreSQL (Neon / Local)")]
    BE -->|TLS Redis TTL| RD[("Redis Presence (Upstash)")]
```

---

## How Real-Time Messaging Works

```mermaid
sequenceDiagram
    participant U1 as Browser (Alex)
    participant WS as Spring STOMP Broker
    participant DB as PostgreSQL
    participant RD as Redis (TTL)
    participant U2 as Browser (Priya)

    U1->>WS: CONNECT (Authorization: Bearer JWT)
    WS->>RD: SET presence:user:1 "1" EX 60
    WS-->>U2: /topic/presence {userId:1, online:true}
    U1->>WS: SUBSCRIBE /topic/rooms.10 (membership verified)
    U1->>WS: SEND /app/chat.send {roomId:10, content, clientMessageId}
    Note over WS: Sender extracted from JWT Principal
    WS->>DB: INSERT INTO messages (idempotent check)
    WS-->>U1: Broadcast /topic/rooms.10
    WS-->>U2: Broadcast /topic/rooms.10
```

---

## Database Design

```mermaid
erDiagram
    USERS ||--o{ ROOM_MEMBERS : joins
    CHAT_ROOMS ||--o{ ROOM_MEMBERS : has
    CHAT_ROOMS ||--o{ MESSAGES : contains
    USERS ||--o{ MESSAGES : sends

    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar display_name
        varchar password_hash
        timestamp created_at
    }
    CHAT_ROOMS {
        bigint id PK
        varchar name
        varchar type
        varchar direct_key UK
        bigint created_by FK
        timestamp created_at
    }
    ROOM_MEMBERS {
        bigint id PK
        bigint room_id FK
        bigint user_id FK
        varchar role
        timestamp joined_at
        timestamp last_read_at
    }
    MESSAGES {
        bigint id PK
        bigint room_id FK
        bigint sender_id FK
        varchar content
        varchar client_message_id
        timestamp created_at
    }
```

---

## Security Design

1. **Passwords:** Hashed with `BCryptPasswordEncoder` before storage; password hashes are never returned in any DTO.
2. **Stateless REST Auth:** `JwtAuthenticationFilter` validates `Authorization: Bearer <token>` on every request and populates `UserPrincipal`. Missing/invalid tokens return `401 Unauthorized`.
3. **WebSocket STOMP Auth:** `StompAuthChannelInterceptor` validates the JWT on STOMP `CONNECT` and attaches `UserPrincipal` to the WebSocket session.
4. **Room Authorization:** Both REST endpoints (`RoomService.assertMember`) and STOMP `SUBSCRIBE` / `SEND` frames verify room membership. Non-members receive `403 Forbidden`.
5. **No Client Spoofing:** `SendMessageRequest` has no `senderId` field; the sender is always derived from the verified JWT `Principal`.

---

## Cloud & CI/CD

```mermaid
flowchart LR
    Dev["git push main"] --> CI["GitHub Actions CI"]
    CI --> BT["Backend: ./mvnw test"]
    CI --> FT["Frontend: npm test & npm run build"]
    BT --> CD["Deploy Hook (CD)"]
    FT --> CD
    CD --> Render["Render Backend (Docker)"]
    Dev --> Vercel["Vercel Frontend (Auto Git Deploy)"]
```

- **Backend:** Render free web service (Docker build from `backend/Dockerfile`)
- **Database:** Neon free PostgreSQL (TLS `sslmode=require`)
- **Presence:** Upstash free Redis (TLS `rediss://`)
- **Frontend:** Vercel Hobby static SPA (`frontend/vercel.json`)

---

## API Documentation

Interactive Swagger UI (live): [`https://pulsechat-backend-jnvi.onrender.com/swagger-ui.html`](https://pulsechat-backend-jnvi.onrender.com/swagger-ui.html)  
Local Swagger UI: `http://localhost:8080/swagger-ui.html`

| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Public | Backend health check |
| `GET` | `/actuator/health` | Public | Spring Boot Actuator health |
| `POST` | `/api/auth/register` | Public | Register account (`201 Created`) |
| `POST` | `/api/auth/login` | Public | Login and receive JWT (`200 OK`) |
| `GET` | `/api/auth/me` | JWT | Current authenticated user |
| `POST` | `/api/auth/logout` | JWT | Mark offline in Redis & broadcast |
| `GET` | `/api/users/search?query=` | JWT | Search users with online status |
| `GET` | `/api/presence` | JWT | Get currently online user IDs |
| `GET` | `/api/rooms` | JWT | List user rooms + unread counts |
| `POST` | `/api/rooms/direct` | JWT | Open/create 1-to-1 room |
| `POST` | `/api/rooms/group` | JWT | Create group room (`201 Created`) |
| `POST` | `/api/rooms/{id}/members` | JWT | Add member to group room |
| `POST` | `/api/rooms/{id}/read` | JWT | Reset unread count (`204`) |
| `GET` | `/api/rooms/{id}/messages` | JWT | Paginated message history |

---

## Run with Docker

Run the entire stack (PostgreSQL, Redis, Spring Boot backend, and React frontend) in one command:

```bash
docker compose up --build
```

Once started:
- **Frontend:** `http://localhost:5173`
- **Backend API:** `http://localhost:8080` (`GET /api/health`)
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **PostgreSQL:** `localhost:5432` | **Redis:** `localhost:6379` (optional via `REDIS_ENABLED=false`)

---

## Run Locally on Windows (PowerShell)

1. **Create the local PostgreSQL database** (one-time):
   ```powershell
   psql -U postgres -c "CREATE DATABASE pulsechat;"
   ```
2. **Start the Spring Boot backend** (from `C:\Project\Chat-app\backend`):
   ```powershell
   $env:DB_PASSWORD="your_postgres_password"
   $env:REDIS_ENABLED="false"   # Set true and provide REDIS_URL when using Upstash
   .\mvnw.cmd spring-boot:run
   ```
3. **Start the React frontend** (in a second PowerShell terminal, from `C:\Project\Chat-app\frontend`):
   ```powershell
   npm install
   npm run dev
   ```
4. Open `http://localhost:5173` in two browser tabs, click **Demo: Alex** in Tab 1 and **Demo: Priya** in Tab 2!

---

## Environment Variables

| Variable | Where | Purpose |
| :--- | :--- | :--- |
| `DB_URL` | Backend | PostgreSQL JDBC URL |
| `DB_USERNAME` | Backend | Database username |
| `DB_PASSWORD` | Backend | Database password |
| `REDIS_URL` | Backend | Upstash Redis TLS URL (`rediss://...`) |
| `REDIS_ENABLED` | Backend | Toggle Redis (`true` in prod, `false` if offline locally) |
| `JWT_SECRET` | Backend | HMAC-SHA256 signing key (32+ chars) |
| `JWT_EXPIRATION_MS` | Backend | JWT lifetime in milliseconds |
| `CORS_ALLOWED_ORIGINS` | Backend | Allowed frontend origin(s) for REST & WebSocket |
| `VITE_API_URL` | Frontend | Backend base URL |
| `VITE_WS_URL` | Frontend | Backend WebSocket URL (`ws://` or `wss://`) |
| `RENDER_DEPLOY_HOOK_URL` | GitHub Secret | Triggers Render deployment when CI passes |

---

## Tests

### Backend Tests (JUnit 5, Mockito, MockMvc, STOMP Integration)
Run from `backend/`:
```powershell
.\mvnw.cmd test
```
Verified local run output:
- `ChatBackendApplicationTests`: 1 passed
- `AuthAndSecurityIntegrationTest`: 3 passed (registration, 409 conflict, validation 400, JWT login, 401 unauthorized)
- `RoomAndMessageControllerTest`: 1 passed (1-to-1 & group rooms, 403 non-member guard, unread counter, pagination)
- `MessageServiceTest`: 3 passed (save, duplicate `clientMessageId` idempotency, non-member rejection)
- `RedisPresenceServiceTest`: 3 passed (TTL set, offline cleanup, expired TTL filtering)
- `WebSocketChatIntegrationTest`: 1 passed (unauthenticated STOMP rejected, JWT STOMP message delivery)
- **Total:** `12 tests run, 0 failures, 0 errors, 0 skipped`

### Frontend Tests (Vitest + React Testing Library)
Run from `frontend/`:
```powershell
npm test
```
Verified local run output:
- `LoginPage.test.tsx`: 2 passed (demo login navigation, error banner on failed login)
- `ProtectedRoute.test.tsx`: 1 passed (redirects unauthenticated visitor to `/login`)
- `ChatPage.test.tsx`: 1 passed (loads rooms & messages, pagination button, sends STOMP message)
- **Total:** `3 test files passed, 4 tests passed`

---

## Key Design Decisions

- **JWT on STOMP Frames:** `StompAuthChannelInterceptor` validates the Bearer JWT on STOMP `CONNECT` and enforces room membership on `SUBSCRIBE` before frames reach the broker.
- **Server-Derived Sender:** `SendMessageRequest` has no sender field; `ChatWebSocketController` resolves the sender exclusively from the verified JWT `Principal`.
- **Idempotent `clientMessageId`:** Clients generate a UUID `clientMessageId` per message, backed by a unique `(sender_id, client_message_id)` constraint so network retries never insert duplicates.
- **Redis TTL Presence:** `RedisPresenceService` stores `presence:user:{id}` keys with a 60s TTL refreshed by `/app/presence.ping` heartbeats so crashed tabs automatically drop offline.
- **Canonical Direct Rooms:** `RoomService` computes a deterministic `direct_key` (`DM:<minUserId>:<maxUserId>`) with a unique index on `chat_rooms` to prevent duplicate 1-to-1 conversations.

---

## Known Limitations

- Render's free tier spins down after 15 minutes of inactivity, so the first request after idle takes ~30–60 seconds to wake up.
- Uses Spring's simple in-memory STOMP broker (single-instance); multi-instance scaling would require an external broker relay (e.g., RabbitMQ) or Redis Pub/Sub fan-out.

---

## Future Improvements

- File/image attachments via signed S3/Cloudflare R2 URLs.
- Message edit/delete and emoji reactions.
- Read receipts per user (`seen by`).

---

## About Me

- **Name:** Siddhi Khalate
- **LinkedIn:** [linkedin.com/in/siddhi-khalate-04462a224](https://www.linkedin.com/in/siddhi-khalate-04462a224/)
- **Email:** Siddhi.khalate2000@gmail.com
- **Portfolio:** [portfolio-coral-one-77.vercel.app](https://portfolio-coral-one-77.vercel.app/)

### AI Assistance & Verification Note
Built step-by-step with AI mentoring for architecture, scaffolding, and test boilerplate. All backend unit, MockMvc security, and STOMP WebSocket integration tests, as well as frontend Vitest tests and production builds, were executed and verified locally, with every security rule (JWT on REST + WebSocket, server-derived sender, room membership checks) directly inspected and tested.
