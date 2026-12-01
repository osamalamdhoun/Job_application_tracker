# Job application tracker

A Spring Boot API and React frontend for tracking job applications, reminders, and interviews.

## Prerequisites

- Docker Desktop (or another Docker-compatible runtime) with Docker Compose, running locally.
- Node.js 22 or later and npm for the frontend.
- Internet access on the first run to download Docker images and npm and Maven dependencies.
- Java 21 and Maven are only required if you run or test the backend outside Docker.

## Run the backend and frontend

Run these commands from the repository root. The Compose file starts PostgreSQL, the backend, and the frontend.

1. Start the full stack:

   ```powershell
   docker compose up --build -d
   docker compose logs -f backend
   ```

   Wait for the backend to start, then press `Ctrl+C` to stop following the logs. The containers keep running. The API is available at http://localhost:8080; check http://localhost:8080/api/health or http://localhost:8080/actuator/health. Flyway applies database migrations on startup. API documentation is at http://localhost:8080/swagger-ui/index.html.

2. Open http://localhost:3000, register or sign in, and use the application board. For frontend development with Vite, stop the Compose frontend (`docker compose stop frontend`), then in a second terminal:

   ```powershell
   Copy-Item frontend/.env.example frontend/.env
   npm --prefix frontend install
   npm --prefix frontend run dev
   ```

   On macOS or Linux, use `cp frontend/.env.example frontend/.env` in place of `Copy-Item`. Open http://localhost:3000, register an account, and sign in to the protected dashboard. The UI component demo is at http://localhost:3000/ui-demo.

3. To stop, press `Ctrl+C` in the frontend terminal, then run:

   ```powershell
   docker compose down
   ```

   PostgreSQL data remains in the `postgres18_data` Docker volume. The PostgreSQL 18 volume is separate from any older PostgreSQL 16 volume; existing data requires a separate migration. The Compose credentials and JWT secret defaults are for local development.

The default frontend `.env` points `VITE_API_URL` to `http://localhost:8080`. The backend's local CORS default allows `http://localhost:3000` and `http://192.168.160.1:3000`. If the frontend runs on another origin, set `CORS_ORIGINS` for the backend to that exact browser origin and recreate the backend container. `VITE_API_URL` is a build-time value; it must be reachable from the browser, not just from inside a container.

The backend returns refresh tokens in JSON rather than an HttpOnly cookie. The frontend keeps the access token in memory and the refresh token in sessionStorage to restore the session after reload; closing the tab clears it. JavaScript running on the page can read that token, including injected scripts.

## Run the backend locally without Compose

Install Java 21 and Maven, then start the Compose PostgreSQL service from the repository root:

```powershell
docker compose up -d postgres
```

The database is published at `127.0.0.1:5432` with database and user `jobtracker` and password `jobtracker`. Alternatively, run PostgreSQL 18 yourself and set `DB_URL`, `DB_USER`, and `DB_PASSWORD` as needed. If port 5432 is already in use, stop the conflicting service or change the host port in `docker-compose.yml` and set `DB_URL` to match.

```powershell
mvn -f backend/pom.xml spring-boot:run
```

Run the frontend as described above. The default Spring profile is `local`, with a development JWT secret and CORS origin. The `prod` profile requires `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (at least 32 UTF-8 bytes), `CORS_ORIGINS`, `SES_SMTP_HOST`, `SES_SMTP_USERNAME`, `SES_SMTP_PASSWORD`, and `SES_FROM_EMAIL`; `SES_SMTP_PORT` defaults to 587. Refresh tokens rotate on use; logout revokes the supplied refresh token. Access tokens expire after 15 minutes and remain valid until expiry after logout. Login is limited to 10 requests per IP per minute per application instance.

## Tests and builds

With Java 21, Maven, and a running Docker daemon, run the backend tests from the repository root:

```powershell
mvn -f backend/pom.xml verify
```

Backend integration tests use Testcontainers and a temporary PostgreSQL image. Docker must be accessible to Maven; Docker Compose does not need to be running. Results are in `backend/target/surefire-reports/`. The backend Docker image skips tests during its build.

Install frontend dependencies as above, then run:

```powershell
npm --prefix frontend test
npm --prefix frontend run build
npx --prefix frontend playwright install chromium
npm --prefix frontend run test:e2e
```

The frontend tests use Vitest, React Testing Library, and MSW. To generate the frontend API types, start the backend at `localhost:8080` and run `npm --prefix frontend run generate:api`. The checked-in `frontend/src/api/schema.d.ts` is currently a temporary hand-written auth subset; review and commit generated changes.

For a standalone frontend container, build and run:

```powershell
docker build -t job-tracker-frontend --build-arg VITE_API_URL=http://localhost:8080 frontend
docker run --rm -p 3000:80 job-tracker-frontend
```

The browser must be able to reach the configured API URL. The default backend CORS configuration allows this `http://localhost:3000` origin. See [frontend/README.md](frontend/README.md) for frontend details.


### Email parsing and calendar

`POST /api/parsing/email` accepts `subject`, `from`, and `body` and returns a suggestion. Confirm it with `POST /api/parsing/apply`, providing `applicationId`, `suggestedStatus`, and, for an interview, `interviewAt` (an ISO-8601 instant with offset) and optional `interviewLink`. The application must belong to the signed-in user. An interview confirmation creates an interview reminder. Check suggestions before applying them; the rules recognize ISO dates with an offset and English month-name dates with UTC or GMT, and leave ambiguous dates unset. Company and title matching is best effort and only returns an application ID for a unique match.

Create or rotate a private feed token with authenticated `POST /api/calendar/token`; the response contains the token only at creation. Subscribe to `/api/calendar/feed.ics?token=<token>`. Authenticated `DELETE /api/calendar/token` revokes it. Rotating also invalidates the previous token. Treat the subscription URL as a secret. Authenticated `GET /api/applications/{id}/reminders/{rid}.ics` downloads one event. Calendar events are one hour long because the current reminder model does not store an end time; completed or cancelled reminders are excluded from the feed.

## Architecture and production readiness

```mermaid
flowchart LR
  Browser --> CF[CloudFront - planned]
  CF --> S3[Private S3 frontend - planned]
  CF --> ALB[ALB - planned]
  ALB --> ECS[ECS Fargate - planned]
  ECS --> DB[(Private PostgreSQL - planned)]
  ECS --> SES[SES - planned]
  ECS --> CW[CloudWatch - planned]
```

The repository currently runs locally with Docker Compose as described above; the AWS architecture remains incomplete. The API exposes authentication under `/api/auth`, application board endpoints under `/api/applications`, reminders under `/api/reminders`, and email parsing under `/api/parsing`. See Swagger UI locally for the complete contract. The proposed deployment workflow and prerequisites are in [.github/DEPLOYMENT.md](.github/DEPLOYMENT.md).

### What this project demonstrates

JWT authentication, relational modeling of applications and reminders, a drag-and-drop board UI, and scheduled reminder jobs.

### Production readiness checklist

- [x] Document the RDS [backup and restore procedure](docs/rds-backup-restore.md); a restore drill is still required.
- [x] Add Dependabot and Trivy configuration; CI results must be reviewed.
- [x] Add an authenticated [k6 board script](load-tests/board.js). Run with `k6 run -e BASE_URL=http://localhost:8080 -e ACCESS_TOKEN=<short-lived-token> load-tests/board.js` against a dedicated test account; thresholds are initial targets, not a proven baseline.
- [ ] Verify request limits, security headers, correlation IDs, structured logs, metrics, and graceful shutdown end to end.
- [ ] Complete and validate AWS infrastructure, WAF auth throttling and CloudWatch alarms; test notifications.
- [ ] Run and record a restore drill and the k6 load test against an appropriate environment.
- [ ] Verify deployment, smoke test, and rollback in dev.
