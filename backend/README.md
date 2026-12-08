# PETTIE backend

PETTIE runs an Express API backed by PostgreSQL. It serves Android requests under `/v1` and local media under `/uploads`.

## Install from a fresh clone

Install Node.js 22 or newer, npm, and PostgreSQL 13 or newer with the `createdb` and `psql` command-line tools. Start PostgreSQL and have a local database role with permission to create a database. The examples use PowerShell and the local `postgres` role.

From the repository root, install the locked dependencies and create your local environment file:

```powershell
cd backend
npm ci
Copy-Item .env.example .env
```

Run the remaining commands from `backend/`. [requirement.txt](./requirement.txt) lists the direct runtime and development dependencies for human reference. npm installs from [package.json](./package.json) and the committed [package-lock.json](./package-lock.json).

## Configure the environment

Edit `.env` with your local database settings. The pool reads the four required database variables during startup and opens connections on demand.

```dotenv
DB_HOST=localhost
DB_PORT=5432
DB_NAME=pettie_db
DB_USER=postgres
DB_PASSWORD=<local database password>
JWT_SECRET=<random secret for signing tokens>
OTP_SECRET=<separate random secret for hashing reset codes>
```

Set both secrets before testing authentication. Run `node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"` twice to generate independent values. Access tokens default to seven days (`JWT_EXPIRES_IN=7d`).

Feature-specific configuration can be supplied when you enable each integration:

| Feature | Settings |
| --- | --- |
| Password-reset email | Set `SMTP_HOST`, `SMTP_USER` and `SMTP_PASS` to your provider's SMTP settings. `SMTP_PORT` defaults to 587 (STARTTLS). Port 465 uses implicit TLS. |
| Firebase sign-in | Provide Google Application Default Credentials via the runtime identity or set `GOOGLE_APPLICATION_CREDENTIALS` to the absolute path of your own service-account file outside the checkout. |
| Pawly Assistant | Clear the example `GEMINI_API_KEY` value in your local copy. Set your own key for model-backed replies and optionally set `GEMINI_MODEL`. Local roster lookups use PostgreSQL. |
| Stripe checkout | Set `STRIPE_SECRET_KEY` for checkout and `STRIPE_WEBHOOK_SECRET` for signed webhooks. Match `STRIPE_CURRENCY` to clinic prices. Configure `DEPLOYED_BACKEND_ORIGIN` in `network.json` for browser redirects. |
| MoMo and ZaloPay sandbox | Set the provider credentials (`MOMO_PARTNER_CODE`, `MOMO_ACCESS_KEY`, `MOMO_SECRET_KEY` or `ZALOPAY_APP_ID`, `ZALOPAY_KEY1`, `ZALOPAY_KEY2`). Supply the appropriate create and query URLs with `MOMO_ENDPOINT` and `MOMO_QUERY_ENDPOINT` or `ZALOPAY_ENDPOINT` and `ZALOPAY_QUERY_ENDPOINT`. Set a provider-reachable `PAYMENT_CALLBACK_ORIGIN` in `network.json` or override individual URLs with `MOMO_REDIRECT_URL`, `MOMO_IPN_URL` or `ZALOPAY_CALLBACK_URL`. |

## Initialize PostgreSQL

Create an empty local development database. Use the same host, port, role and database name as in `.env`. The PostgreSQL tools prompt for the role password if required.

```powershell
createdb -h localhost -p 5432 -U postgres pettie_db
psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U postgres -d pettie_db -f ../database/pettie_db.sql
psql -h localhost -p 5432 -U postgres -d pettie_db -c "SELECT count(*) AS species FROM pet_species"
```

The SQL file creates the schema and loads sample data, including species, clinics, appointments and medical records. This is the complete fresh-clone initialization. The separate `scripts/seed-full.js` utility truncates existing data.

## Start and verify

Run `npm run dev` for automatic restart on edits, or `npm start` to launch `server.js` directly. Start from the backend directory so the server finds `uploads/`. The listener uses `LISTEN_HOST` and `LISTEN_PORT` from `network.json`. The environment variable `PORT` overrides the port.

In a second terminal, check the default local listener:

```powershell
Invoke-RestMethod http://localhost:3000/health | ConvertTo-Json -Compress
```

Expect `{"success":true,"data":{"status":"ok"}}`. This checks HTTP routing. The SQL query above checks the seeded database. Protected API endpoints under `http://localhost:3000/v1` require an access token.

For isolated backend tests, run `node --test test/*.test.js` from `backend/`. The npm test script is a placeholder. Database integration tests are opt-in through `OTP_TEST_DATABASE`, `CHAT_TEST_DATABASE` and `AVATAR_TEST_DATABASE`. Use a disposable initialized database for these tests.

## Connect the Android app

Edit `BACKEND_ORIGIN` in [network.json](./network.json). Supply only the scheme, host and port. The app adds `/v1/` for API requests and uses the origin for uploaded files.

| Android target | Example origin | Connectivity check |
| --- | --- | --- |
| Android Studio emulator | `http://10.0.2.2:3000` | Open `http://10.0.2.2:3000/health` in the emulator browser. |
| Physical device | `http://<computer-LAN-IP>:3000` | Join the same LAN, keep `LISTEN_HOST` at `0.0.0.0`, and allow incoming TCP on the server port through the computer's firewall. Open the same origin plus `/health` on the device. |

Match the origin's port to the running server. Rebuild and reinstall the Android app after editing the JSON. The app Gradle script embeds the origins in `BuildConfig` at build time. Restart the backend after changing listener or payment settings.

## Directory guide

```text
backend/
|-- .env.example          Environment template
|-- network.json          Shared listener and client origins
|-- package.json          npm scripts and dependency ranges
|-- package-lock.json     Locked npm dependency tree
|-- requirement.txt       Human-readable direct dependency list
|-- server.js             Express entry point, routes and static uploads
|-- scripts/              Manual seed, inspection, sample and smoke-test utilities
|-- src/
|   |-- config/           PostgreSQL pool and chat configuration
|   |-- controllers/      HTTP handlers
|   |-- middlewares/      Authentication, validation, uploads and error handling
|   |-- routes/           API routing for accounts, pets, tasks, clinics,
|   |                     appointments, payments, reviews, health, home and chat
|   |-- services/         Domain logic and integrations, including Authentication/ and Mail/
|   |-- utils/            Shared application error type
|   `-- validators/       Zod request schemas
|-- test/                 Node tests and manual chat scenarios
|-- uploads/              Media served from disk (contents omitted)
`-- README.md
database/
`-- pettie_db.sql         Schema and sample data
```
