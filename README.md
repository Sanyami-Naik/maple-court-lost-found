# Maple Court Lost & Found

Maple Court helps residents recover lost belongings without publishing a list of valuables or the details needed to claim them. Front desk staff record found items, check possible matches and record collection. Residents can track their own reports from submission through pickup.

## How it works

1. A resident signs up, signs in and submits a category, location, loss date and private identifying detail. The server assigns ownership from the session.
2. Staff enter found items with a category, location, date and description. Only front desk accounts can access inventory and match suggestions.
3. Staff compare the private detail with the physical item and confirm verification before approval. The server requires that confirmation and rechecks eligibility. Staff make the ownership decision.
4. Approval reserves one item for one report. Staff record collection at the desk to close both records.

### Matching rules

- Only `SUBMITTED` reports and `AVAILABLE` items qualify. The location must match after trimming surrounding whitespace and ignoring case.
- The found date must be between the loss date and seven calendar days later, inclusive. For a loss on April 10, April 10–17 qualify. April 9 and 18 do not.
- Show all eligible same-category items first, ordered by found date and then ID. If any exist, the server also rejects direct approval of a fallback.
- Only when there are no exact matches can a found item categorized as `Other` qualify. A report categorized as `Other` matches only `Other`.

## Architecture

The Next.js 16 frontend uses React 19, TypeScript and the App Router. The browser calls same-origin `/api/*` paths. Next.js proxies them to a Java 21 Spring Boot 4 backend. Spring Security enforces roles, session authentication and CSRF protection. Passwords are hashed with BCrypt. Spring Data JPA persists records in PostgreSQL.

| Directory | Responsibility |
| --- | --- |
| `frontend/app` | Sign-in, resident and front desk screens |
| `frontend/lib` | Browser API requests |
| `src/main/java/com/community/lostfound` | Controllers, security, services, persistence and webhook delivery |
| `src/test/java/com/community/lostfound` | Backend automated tests |

### Database relationships

An `AppUser` can own many `LostReport` records. New reports require a resident. The owner column allows older reports without an owner. Each `ApprovedMatch` links exactly one report and one `FoundItem`. Unique foreign keys prevent either record from appearing in a second match. Approval locks both rows within a transaction.

| Record | Initial | Approved | Picked up |
| --- | --- | --- | --- |
| LostReport | SUBMITTED | READY_FOR_PICKUP | COLLECTED |
| FoundItem | AVAILABLE | RESERVED | COLLECTED |
| ApprovedMatch | No row | Approval timestamp | Collection timestamp added |

### Pickup notifications

After approval commits, the backend sends a `PICKUP_READY` JSON event to the configured HTTPS receiver using bearer authentication. The event includes match and report IDs, status, timestamp, resident contact information and item category. It excludes the private identifying detail. Use a trusted receiver for any downstream email delivery.

Rollback prevents delivery. Missing configuration or recipient email skips delivery. The listener rejects unsafe endpoints, follows no redirects and sets a two-second connection timeout and a three-second request timeout. Transport errors and non-2xx responses are logged without undoing approval. There is no automatic retry. Staff can check the report status if a notification fails.

## Local setup

Use JDK 21 or a compatible newer JDK, Node.js 24 with npm, and a dedicated development PostgreSQL database. The Maven wrapper is included. Set `JAVA_HOME` to the JDK. Commands below use PowerShell from the project root.

Use [.env.example](.env.example) as a checklist. Set real values in the appropriate process environment or local IDE run configuration. Spring Boot does not automatically load a root `.env` file. Keep database and webhook settings out of the frontend environment.

| Variable | Process | Value |
| --- | --- | --- |
| `SUPABASE_DB_URL` | Backend | Required PostgreSQL JDBC URL |
| `SUPABASE_DB_USER` | Backend | Required database username |
| `SUPABASE_DB_PASSWORD` | Backend | Required database password |
| `MAPLE_PICKUP_WEBHOOK_URL` | Backend | Optional HTTPS receiver URL |
| `MAPLE_PICKUP_WEBHOOK_TOKEN` | Backend | Optional bearer token for that receiver |
| `BACKEND_URL` | Next.js server | Backend origin without `/api`. Defaults to `http://127.0.0.1:8080` |

Leave both webhook variables unset for local runs. The backend uses Hibernate schema update on startup, so check the database target before launching.

Start the backend in one terminal.

```powershell
.\mvnw.cmd spring-boot:run
```

Start the frontend in a second terminal.

```powershell
cd frontend
npm ci
npm run dev
```

Open [Maple Court](http://localhost:3000). Public registration creates a resident account. Staff workflows require a separately provisioned `FRONT_DESK` account.

## Verification

Compile the backend from the root. Run the full test suite only with a disposable PostgreSQL database and webhook settings unset. The context test starts Spring and can update the configured schema.

```powershell
.\mvnw.cmd compile
.\mvnw.cmd test
```

The tests cover role restrictions, session and CSRF handling, registration, report ownership, matching priority, approval checks, match explanations and webhook failure handling. Matching service tests mock repository results. PostgreSQL query boundaries, concurrent reservations and the complete pickup lifecycle need separate integration checks.

Run frontend checks from the root after installing dependencies.

```powershell
cd frontend
npm run lint
npm run build
```

The production build runs TypeScript checks and fetches Geist fonts from Google Fonts. There is no dedicated frontend automated test suite.

## Deployment considerations

### Render backend

Use the repository root as the Docker build context and `./Dockerfile` as the Dockerfile path. The image runs the Spring Boot JAR as a non-root user. It defaults to `SERVER_ADDRESS=0.0.0.0` and `SERVER_PORT=10000`. Set those variables on the service to override the image settings. Running Spring Boot directly still defaults to `127.0.0.1:8080`.

Supply the three `SUPABASE_DB_*` variables at runtime. Set both webhook variables only when notification delivery is intended. Keep credentials out of build arguments and image layers. The image build skips tests. Run the suite separately against a disposable database.

For an HTTP health check, use `/api/auth/session`. This public GET checks the web layer. It does not verify database connectivity. Spring Security denies the root path.

### Frontend and database

- Set `BACKEND_URL` in the Next.js build environment before `npm run build`. Rebuild after changing it. Keep the variable server-side. The proxy preserves the `/api` prefix and remaining path.
- Run Next.js with `npm start` after building. The rewrite needs a server. The backend binds to loopback by default. For separate hosts or containers, configure `SERVER_ADDRESS` on a reachable private interface and restrict network access.
- Review schema changes before using a production database. The project uses Hibernate `ddl-auto=update` and has no versioned migration workflow.
