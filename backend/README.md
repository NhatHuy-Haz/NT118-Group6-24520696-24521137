# PETTIE backend

PETTIE is a Node.js/Express API for account authentication, user and pet profiles, pet-care tasks, and home summaries. It stores account, pet, OTP, and task data in PostgreSQL. Uploaded profile and pet images are stored on local disk.

## Technology

- Node.js, Express 5, and CommonJS
- PostgreSQL via `pg`
- JWT authentication and `bcryptjs` password hashing
- Firebase Admin SDK for Firebase ID-token verification
- Nodemailer for OTP email, Zod request validation, and Multer uploads
- Helmet, CORS, and `express-rate-limit` for HTTP middleware
- Nodemon for development

## Prerequisites

- Node.js 22 or newer (Firebase Admin SDK 14 requires Node.js 22+); npm
- PostgreSQL 13 or newer, with `createdb` and `psql` available, or an equivalent PostgreSQL administration tool
- Firebase Application Default Credentials for the `/v1/auth/firebase` endpoint
- SMTP credentials to deliver OTP email in every environment

## Install

Run these commands in PowerShell from the repository root:

```powershell
Set-Location .\backend
npm ci
Copy-Item .env.example .env
```

Edit `.env` with the local values described below. Keep the backend as the current working directory when starting the server; upload paths are relative to it.

## Environment configuration

The server loads `backend/.env`. See [`.env.example`](./.env.example) for the complete variable list and safe placeholders.

Required for database-backed operations:

- `DB_HOST`, `DB_NAME`, `DB_USER`, and `DB_PASSWORD`
- `JWT_SECRET` for access and password-reset tokens
- `OTP_SECRET` for OTP hashing

Use independent, randomly generated secrets of at least 32 characters. Generate one at a time in PowerShell with:

```powershell
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

`JWT_EXPIRES_IN` defaults to `7d`, and `DB_PORT` defaults to `5432`. `PORT` defaults to `3000`. OTP delivery requires `SMTP_HOST`, `SMTP_USER`, and `SMTP_PASS` in every environment; `SMTP_PORT` defaults to `587` (port `465` uses implicit TLS). Port `587` uses STARTTLS. Codes are never logged. Use provider SMTP credentials/app passwords and an authorized sender. A successful response means provider acceptance, not confirmed inbox delivery.

Firebase authentication uses the Firebase Admin SDK's Google Application Default Credentials (ADC); the application does not read `firebase_service.json` by name. Use the hosting platform's service identity where available, or set `GOOGLE_APPLICATION_CREDENTIALS` to the path of a service-account JSON file stored outside the repository. Do not put credential contents in `.env`.

## PostgreSQL setup

Create an empty database, then run the checked-in schema from the backend directory:

```powershell
createdb -U postgres pettie_db
psql -U postgres -d pettie_db -f ..\database\pettie_db.sql
```

Change the database name/user as needed and make the matching changes in `.env`. The SQL file creates the user, OTP, pet, task, and task-completion schema. It is intended for a new, empty database and is not an idempotent migration; do not rerun it on an initialized database. No pet species are seeded, so populate `pet_species` before creating pets. Chat and Home read appointments from PostgreSQL.

## Run

Development mode (restarts on file changes):

```powershell
npm run dev
```

Production mode (no build step is configured):

```powershell
$env:NODE_ENV = "production"
npm start
```

The server listens on `0.0.0.0` and uses `PORT` or `3000`. Check `http://localhost:3000/health` for the health response. `npm test` is currently a placeholder that exits with “no test specified”; no backend test suite is configured.

## API

Local API base URL: `http://localhost:3000`; versioned API base path: `/v1`.

- `GET /health` — health check
- `/v1/auth` — register, login, Firebase login, OTP send/verify, password reset, and logout
- `/v1/users` — authenticated profile read/update and avatar deletion
- `/v1/pet-species` and `/v1/pets` — authenticated species and pet profiles, allergies, and QR information
- `/v1/tasks` — authenticated task CRUD, completion history, and completion state
- `/v1/appointments` — authenticated appointment listing and detail
- `/v1/home/summary` — authenticated dashboard summary

Protected endpoints require a valid access credential in the `Authorization` header. Uploaded images are served under `/uploads`; the server accepts JPG/PNG avatars up to 2 MB and JPG/PNG/WEBP pet images up to 5 MB.

## Directory structure

```text
backend/
├── src/                                  # Application source
│   ├── config/
│   │   └── db.js                         # PostgreSQL connection pool
│   ├── controllers/                      # HTTP handlers for API resources
│   │   ├── appointmentController.js      # Appointment responses
│   │   ├── authController.js             # Authentication and password flows
│   │   ├── homeController.js              # Home summary response
│   │   ├── petController.js               # Pet and allergy operations
│   │   ├── taskController.js              # Task and completion operations
│   │   └── userController.js              # User profile and avatar operations
│   ├── middlewares/                      # Authentication, validation, and uploads
│   │   ├── auth.js                        # JWT authentication
│   │   ├── errorHandler.js                # Not-found and error responses
│   │   ├── petUpdateAva.js                # Pet image upload/storage
│   │   ├── userUpdateAva.js               # User avatar upload/storage
│   │   ├── validate.js                    # Request-body validation
│   │   └── validateQuery.js               # Query-string validation
│   ├── routes/                           # URL-to-controller mappings
│   │   ├── appointmentRoutes.js           # Appointment endpoints
│   │   ├── authRoutes.js                  # Authentication endpoints
│   │   ├── homeRoutes.js                  # Home summary endpoint
│   │   ├── petRoutes.js                   # Pet endpoints
│   │   ├── taskRoutes.js                  # Task endpoints
│   │   └── userRoutes.js                  # User endpoints
│   ├── services/                         # Data and domain operations
│   │   ├── Authentication/
│   │   │   └── authService.js             # Password, JWT, OTP, and Firebase auth
│   │   ├── Mail/
│   │   │   ├── mailService.js             # SMTP OTP delivery
│   │   │   └── otpService.js              # OTP storage and verification
│   │   ├── appointmentService.js          # Mock appointment templates
│   │   └── taskService.js                 # PostgreSQL task operations
│   ├── utils/
│   │   └── AppErorr.js                    # Application error type
│   └── validators/                       # Zod request schemas
│       ├── authSchemas.js                 # Authentication payloads
│       ├── petSchemas.js                  # Pet payloads
│       ├── taskSchemas.js                 # Task and query payloads
│       └── userSchemas.js                 # User profile payloads
├── uploads/                               # Runtime local image storage (not source data)
│   ├── avatars/                           # Uploaded user avatars
│   └── pets/                              # Uploaded pet images
├── .env.example                           # Environment variable template
├── .gitignore                             # Local dependencies, credentials, and uploads exclusions
├── firebase_service.json                  # Existing local Firebase credential file; sensitive
├── package.json                           # Dependencies and npm scripts
├── package-lock.json                      # Locked dependency tree
├── server.js                              # Express application entry point
└── README.md                              # Backend setup and operation guide
```

The PostgreSQL schema is in `../database/pettie_db.sql`, outside the backend directory. Runtime upload files need persistent storage and backups in deployments; the current implementation uses local disk, not a cloud storage provider.

## Developer and deployment notes

- Keep `.env`, Firebase credentials, and uploaded user data out of source control. The existing `firebase_service.json` is already tracked in Git; adding it to `.gitignore` does not untrack it or remove it from repository history. If it contains a valid key, rotate/revoke that credential and handle repository cleanup separately.
- `GOOGLE_APPLICATION_CREDENTIALS` is only needed when ADC is not supplied by the runtime. Never commit a service-account key.
- OTP requests cannot succeed without working SMTP credentials. Validity is exactly 120 seconds from issuance, with a separate 60-second resend cooldown. Responses include `issued_at` and `expires_at`; clients must preserve these deadlines instead of renewing them when reopening the screen. Failed email issuance rolls back the replacement, preserving the previous code.
- Ensure the deployment process starts with the backend directory as its working directory and mounts durable storage for `uploads/`.
- The current Express CORS middleware allows all origins. Restrict it in deployment if the service requires an origin allowlist.
- If PostgreSQL connections fail, verify the server is running, the database exists, and the `DB_*` values match `.env`. If Firebase login fails, verify ADC and project permissions; if OTP email fails, verify SMTP host, port, credentials, and the sanitized `[OTP]` provider error code. SMTP acceptance is not proof of inbox delivery; check provider records and the recipient spam folder.

### OTP regression checks

Run `node --test test/otp.test.js` from `backend` for isolated configuration/provider checks.
Set `OTP_TEST_DATABASE=1` to also exercise the HTTP routes and PostgreSQL using a uniquely named synthetic account that is removed afterward. This integration test simulates the email provider and never sends real mail. Registration currently signs users in directly; OTPs are used only for password reset.
## Pawly Assistant

The signed-in Android chat screen calls `POST /v1/chat`. Set `GEMINI_API_KEY` in the backend environment and restart the server after changing it. Optionally set `GEMINI_MODEL` to a model available to that key that supports Gemini function calling.

Account lookups use PostgreSQL. Local roster questions can be answered without a model. Other questions use the configured Gemini API key (`GEMINI_API_KEY`) on the free tier with real account data, and return 503 if the key is missing. Verify the project's actual RPM, TPM, and RPD limits in AI Studio. Each message can make up to three model requests.

Live lookups join active `pets` with `pet_species` and `pet_allergies`. Age comes from date of birth. Task dates use `tasks`, `task_pets`, and `task_completions` with once, daily, weekly, and same-day-of-month recurrence. The seven-date window includes today in Vietnam and the preceding six calendar dates. Appointment lookups join `appointments`, `clinic_services`, and `clinics`. Upcoming bookings require confirmed payment. Last visits come from medical_records.visit_date.
