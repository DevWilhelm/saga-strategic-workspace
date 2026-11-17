# Deploying SAGASIA CRM to DigitalOcean

One App Platform app serves everything from one domain:

| Path | Component | Built from |
|---|---|---|
| `/api/*` | `backend`: Spring Boot service | `backend/Dockerfile` |
| `/*` | `frontend`: static React site | `npm ci && npm run build` in `frontend/` |

Data lives outside the app:

- **Database:** DigitalOcean Managed PostgreSQL 16. Flyway creates and updates the tables when the backend starts.
- **Files:** a private DigitalOcean Spaces bucket. The backend streams downloads, so the bucket is never public.

The app's settings are in [`.do/app.yaml`](../.do/app.yaml). Secrets are never in that file: set them in the control panel.

## Before the first deploy

### 1. Spaces bucket and key

1. Create a Space in **Singapore (sgp1)**, for example `sagasia-crm-files`. Leave **File listing** restricted (private).
2. Create a Spaces access key that only reaches this bucket. Keep the key and secret for step 4.

### 2. Managed PostgreSQL

1. Create a **PostgreSQL 16** cluster named `sagasia-db` in **Singapore**. The smallest plan is enough to start.
2. In the cluster's **Users & Databases** tab, add the database `sagasia_crm` and the user `sagasia_app`.
3. Make `sagasia_app` the owner of the database, so Flyway can create tables. Since PostgreSQL 15, ordinary users can't create tables in `public` by default. Connect as `doadmin` (the cluster's **Connection details** show how) and run:

   ```sql
   ALTER DATABASE sagasia_crm OWNER TO sagasia_app;
   \c sagasia_crm
   ALTER SCHEMA public OWNER TO sagasia_app;
   ```

4. Backups are on by default for managed clusters (daily, with point-in-time restore for 7 days). Check that under **Backups**.

### 3. Create the app

With [`doctl`](https://docs.digitalocean.com/reference/doctl/) signed in to the team's account:

```bash
doctl apps create --spec .do/app.yaml
```

Or in the control panel: **Create App** → **GitHub** → this repository → **Edit App Spec**, then paste the file.

The first deploy fails until step 4 is done, on purpose: the backend refuses to start without a real token secret.

### 4. Set the secrets

In the app: **Settings** → **backend** → **Environment Variables**. Replace every `SET_IN_CONTROL_PANEL`:

| Variable | Value |
|---|---|
| `APP_SECURITY_TOKEN_SECRET` | A random value of at least 32 characters, e.g. from `openssl rand -base64 48`. Encrypt it. |
| `APP_SECURITY_SEED_ADMIN_EMAIL` | Email of the first Super Admin |
| `APP_SECURITY_SEED_ADMIN_PASSWORD` | A strong temporary password. Encrypt it. |
| `S3_BUCKET` | The Space's name from step 1 |
| `S3_ACCESS_KEY` / `S3_SECRET_KEY` | The Spaces key from step 1. Encrypt both. |

Save. App Platform redeploys.

### 5. First sign-in

1. Open the app's URL and sign in with the seed admin email and password.
2. Change that password at once (**Profile**). The seed password only creates the account on an empty database; later deploys don't reset it.
3. Create the team's user accounts.

## Checks after each deploy

- [ ] Sign in works, and the dashboard loads with data.
- [ ] Upload a small file to an account, download it, then delete it. This checks Spaces.
- [ ] `https://<app-url>/v3/api-docs` returns 404, not the API description.
- [ ] Sign in with a wrong password twice, then sign in correctly. Repeated failures from one person must not lock out others. The backend counts them by the `do-connecting-ip` header that App Platform sets; this is the first place to look if everyone gets "too many attempts".
- [ ] **Activity** shows no restarts after the deploy.

## Settings reference

The production profile (`SPRING_PROFILES_ACTIVE=prod`, set in the Dockerfile and the spec) differs from local development:

| Setting | Production | Local default |
|---|---|---|
| Schema changes | Flyway only; Hibernate validates (`ddl-auto=validate`) | Hibernate `update` |
| Database TLS | `sslmode=require` | `prefer` |
| File storage | `s3` (Spaces) | `local` folder |
| API docs (`/swagger-ui.html`, `/v3/api-docs`) | Off (`API_DOCS_ENABLED=false`) | On |
| Access token lifetime | 30 minutes (the frontend refreshes it) | 120 minutes |
| Client IP for sign-in throttling | `do-connecting-ip` header | Connection address |
| Error details sent to the browser | None | None |

Every value can be overridden by its environment variable. The full list is in `backend/.env.example`.

## Rolling back

- **Code:** in the app's **Activity**, pick an earlier deployment and **Rollback**.
- **Database:** Flyway migrations only move forward. A rollback keeps the newer tables, which older code usually tolerates. If a migration itself was wrong, write a new migration that fixes it. Never edit one that has already run.
- **Data loss or corruption:** restore the cluster from a backup under **Backups**. This creates a new cluster; point the app's `db` component at it.

## Costs to expect (Singapore, list prices)

| Item | Plan |
|---|---|
| Backend | 1 vCPU / 1 GB shared container |
| Frontend | Static site (free tier covers it) |
| PostgreSQL | Smallest single-node managed cluster |
| Spaces | Base plan, 250 GB storage included |

Check current prices on DigitalOcean's pricing page before ordering.
