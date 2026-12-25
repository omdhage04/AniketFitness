# AniketFitness

Full-stack personal training and gym management Progressive Web App (PWA) built with **Spring Boot 4.2 (Java 21)**, **MySQL 8**, and **React 19 + TypeScript + Vite 8**.

---

## Key Features

### Client App
- **Authentication:** Passwordless 6-digit Email OTP (via Brevo API) and Google OAuth2 sign-in with onboarding (`CompleteProfileScreen`) for age, phone, gender, and medical conditions.
- **Today's Workout & Exercise Logging:** View assigned daily workouts with cached exercise form images, tap-to-zoom lightbox, log sets/reps/weight, and submit workouts (one-shot lock per day).
- **Weekly Schedule & History:** View upcoming scheduled workouts, update availability (`CONFIRMED` / `UNAVAILABLE`), and browse past completed sessions.
- **Progress Tracking:** Monthly weight check-ins, body measurements, progress photos, and health reports (1st–5th monthly window for weight/measurements/photos; compressed on upload with magic-byte validation).
- **24-Hour Private Coaching Videos:** Server-verified embedded YouTube playback (`/client/watch/{shareId}`) with automatic expiry.
- **Membership, Payments & Coach Contact:** Membership status with 2-day overdue grace period and Delay Payment extensions, UPI payment shortcuts (PhonePe, Paytm, Google Pay + QR), and direct WhatsApp coach contact.
- **Notifications & PWA:** In-app notifications, Web Push (VAPID) reminders (including daily 8:00 AM IST membership reminders), offline-capable Service Worker caching, and iOS install guide.

### Trainer / Admin App
- **Dashboard Overview:** Live counts for total/assigned clients, active memberships, delayed payments, grace-period members, today's sessions, plans, exercises, and videos.
- **Client Management:** Search and filter active/all clients, inspect full analytics (sessions, volume, attendance, weight trend, measurements, photos, health reports, medical notes), assign clients, activate/deactivate 30-day memberships, and grant Delay Payment extensions.
- **Multi-Step Send Workout Flow:**
  1. **Clients** (defaults to `Active Only`, with client avatar, medical condition, and last workout)
  2. **Workouts** (searchable, categorized workout catalog with thumbnails, quick `Today` / `Tomorrow` / `Any Date` picker, and direct send)
  3. **Weekly / Options** (multi-day weekly scheduling, duration, and coach notes)
- **Workout & Exercise Catalog:** 11 pre-seeded core workouts across **Chest, Back, Shoulders, Arms, and Legs** with studio images under `/workouts/`. Double-tap or click **Edit** on any workout to customize sets, reps, rest seconds, and cues (`GET`/`PUT /api/trainer/plans/{planId}`).
- **Attendance & Video Library:** Mark attendance (`PRESENT`, `ABSENT`, `CANCELLED`), add YouTube coaching videos, and share them with clients for 24 hours.

---

## Tech Stack

| Layer | Technology |
|---|---|
| **Backend** | Java 21, Spring Boot 4.2.0, Spring Web MVC, Spring Security, Spring OAuth2 Client, Spring Data JPA, Spring JDBC |
| **Database** | MySQL 8 (`aniket` schema, `BINARY(16)` UUID keys) |
| **Frontend** | React 19, TypeScript 5.7, Vite 8, Tailwind CSS 4 |
| **Email & Push** | Brevo REST API (OTP email), Web Push (`nl.martijndwars:web-push` + VAPID) |
| **Media & Storage** | Local filesystem (`uploads/`) with Apache PDFBox & Java ImageIO compression, MIME + magic-byte validation (`FileSecurityUtil`), 6-month progress photo retention cleanup |
| **PWA Caching** | `service-worker.js` cache-first strategy for `/workouts/**` + `Cache-Control: public, max-age=31536000` |

---

## Project Structure

```text
AniketFitness/
├── README.md
└── aniketfitness/
    ├── pom.xml
    ├── mvnw / mvnw.cmd
    ├── database/
    │   ├── schema-mysql.sql
    │   └── migrations/
    ├── frontend/
    │   ├── package.json
    │   ├── vite.config.ts
    │   ├── public/
    │   │   └── workouts/               # 11 workout images copied to static/workouts/ on build
    │   └── src/
    │       ├── App.tsx                 # Session routing & PWA install handling
    │       ├── AuthApp.tsx             # Landing, Login, Signup, OTP Verify, Welcome screens
    │       ├── CompleteProfileScreen.tsx
    │       ├── Dashboard.tsx           # Client dashboard
    │       ├── TrainerDashboard.tsx    # Trainer/Admin dashboard & Send Workout wizard
    │       ├── WatchVideoScreen.tsx    # Restricted 24h video player
    │       ├── BrandLogo.tsx
    │       ├── components/             # Icon, IosInstallSheet
    │       └── utils/                  # iosPwa helpers
    └── src/
        ├── main/java/com/aniket/aniketfitness/
        │   ├── Config/                 # SchemaMigrationRunner, SessionAuthorizationInterceptor, WebConfig
        │   ├── Controller/             # Authentication, ClientApiController, TrainerApiController,
        │   │                           # ClientProgressController, WorkoutSessionController, VideoController,
        │   │                           # DashboardController, ControllerMapping
        │   ├── Service/                # MembershipStatus/Reminder, MonthlyWindow, FileCompression,
        │   │                           # PhotoRetention, OtpEmail, WebPush, Video, Query services
        │   ├── security/               # SecurityConfig, SessionAuthenticationFilter, OAuth2LoginSuccessHandler
        │   ├── model/                  # JPA entities
        │   ├── repository/             # Spring Data & JDBC repositories
        │   ├── dto/                    # SharedVideoDto
        │   └── util/                   # FileSecurityUtil, YouTubeUtil
        ├── main/resources/
        │   ├── application.properties
        │   ├── application-prod.properties
        │   └── static/                 # Built frontend assets, icons, splash screens, service-worker.js, workouts/
        └── test/java/com/aniket/aniketfitness/
```

---

## Prerequisites

- **Java 21** (JDK)
- **MySQL 8** running locally or remotely
- **Node.js 20+** and `npm` (for building the frontend)

---

## Configuration

Copy or create `aniketfitness/src/main/resources/application-local.properties` (already gitignored) or supply environment variables:

| Variable | Default | Description |
|---|---|---|
| `PORT` | `6060` | Server HTTP port |
| `DB_URL` | `jdbc:mysql://localhost:3306/aniket` | MySQL JDBC URL |
| `DB_USERNAME` | `root` | Database username |
| `DB_PASSWORD` | *(empty)* | Database password |
| `JPA_DDL_AUTO` | `update` | Hibernate schema mode (`validate` in `application-prod.properties`) |
| `JPA_SHOW_SQL` | `false` | Log SQL statements |
| `BREVO_API_KEY` | *(empty)* | Brevo API key for OTP emails |
| `OTP_SENDER_EMAIL` | `craftexsoftware@gmail.com` | Verified sender address for OTP emails |
| `OTP_SENDER_NAME` | `Aniket Fitness` | Display name for OTP emails |
| `GOOGLE_CLIENT_ID` | *(empty)* | Google OAuth2 client ID |
| `GOOGLE_CLIENT_SECRET` | *(empty)* | Google OAuth2 client secret |
| `VAPID_PUBLIC_KEY` | *(empty)* | Web Push VAPID public key |
| `VAPID_PRIVATE_KEY` | *(empty)* | Web Push VAPID private key |
| `VAPID_SUBJECT` | `mailto:craftexsoftware@gmail.com` | Web Push VAPID contact subject |
| `app.monthly-window.enforce` | `true` | Enforce 1st–5th monthly check-in window |
| `app.photos.retention-months` | `6` | Auto-purge progress photos older than N months |

Never commit credentials or `application-local.properties`.

---

## Database Setup

1. Create the MySQL database:
   ```sql
   CREATE DATABASE IF NOT EXISTS aniket CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
2. Apply `aniketfitness/database/schema-mysql.sql` on a fresh database.
3. On startup, `SchemaMigrationRunner` idempotently ensures newly added columns (`workout_plan.category`, `client_membership.delay_*`) and seeds the 11 standard workout plans if not yet present.

---

## Build & Run

### 1. Build the Frontend
Outputs directly into `aniketfitness/src/main/resources/static/`:

```bash
cd aniketfitness/frontend
npm install
npx tsc --noEmit
npm run build
```

*(On Windows PowerShell with restricted script execution, use `npm.cmd` and `npx.cmd`.)*

### 2. Run Tests & Start the Backend

```bash
cd aniketfitness
./mvnw clean test        # Windows: .\mvnw.cmd clean test
./mvnw spring-boot:run   # Windows: .\mvnw.cmd spring-boot:run
```

The app will be available at `http://localhost:6060`.

---

## Core API Overview

- **Auth:** `GET /auth/csrf-token`, `POST /auth/login/send-otp`, `POST /auth/login/verify-otp`, `POST /auth/signup/send-otp`, `POST /auth/signup/verify-otp`, `GET /oauth2/authorization/google`
- **Client (`/api/client/**` & `/client/**`):**
  - `GET /api/client/session`, `POST /api/client/onboarding`, `GET /api/client/dashboard`, `POST /api/client/profile`, `POST /api/client/logout`
  - `POST /api/client/avatar`, `GET /api/client/avatar`, `GET /api/client/coach-avatar/{coachId}`, `GET /api/client/exercises/{exerciseId}/photo`
  - `POST /api/client/progress/weight`, `POST /api/client/measurements`, `POST /api/client/photos`, `POST /api/client/reports`
  - `POST /client/workout-session/submit`, `POST /api/client/schedule/{id}/update`
  - `GET /api/client/videos/{shareId}/play`, `POST /api/client/notifications/read`
  - `GET /api/client/push/vapid-key`, `POST /api/client/push/subscribe`, `POST /api/client/push/unsubscribe`
- **Trainer / Admin (`/api/trainer/**`):**
  - `GET /api/trainer/dashboard`, `GET /api/trainer/clients/{clientId}`, `POST /api/trainer/clients/{clientId}/assign`, `POST /api/trainer/clients/{clientId}/membership`
  - `POST /api/trainer/exercises`, `POST /api/trainer/exercises/{exerciseId}/photo`, `POST /api/trainer/exercises/{exerciseId}/delete`
  - `POST /api/trainer/plans`, `GET /api/trainer/plans/{planId}`, `PUT /api/trainer/plans/{planId}`, `POST /api/trainer/plans/{planId}/delete`
  - `POST /api/trainer/schedule`, `POST /api/trainer/schedule/{scheduleId}/attendance`
  - `POST /api/trainer/videos`, `POST /api/trainer/videos/{videoId}/share`, `POST /api/trainer/videos/{videoId}/delete`

All state-changing requests require a valid CSRF token (`X-CSRF-TOKEN` fetched from `/auth/csrf-token`) and an authenticated session.

---

## Security Notes

- Session cookies are `HttpOnly` with `SameSite=Lax` and a **24-hour** timeout (`Secure=true` in `application-prod.properties`).
- Role-based access control enforces `ADMIN`, `TRAINER`, and `CLIENT` boundaries across Spring Security and `SessionAuthorizationInterceptor`.
- All uploaded files are validated for size (max 10 MB), MIME type, and magic-byte signatures, stored outside static web roots in `uploads/`, and served with path-traversal containment checks.
- OTP email templates HTML-escape all dynamic values before delivery.
