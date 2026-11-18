# Sagasia CRM Backend — New Device Setup Guide

This guide walks you through setting up and running the Sagasia CRM Spring Boot backend from scratch on a brand-new development machine (Linux, macOS, or Windows).

---

## 1. Prerequisites & System Requirements

Before you begin, ensure your machine has the following installed:

| Tool | Required Version | Verification Command | Installation Link / Notes |
|---|---|---|---|
| **Java Development Kit (JDK)** | **Java 25 LTS** | `java -version` | [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25) or `sudo apt install openjdk-25-jdk` |
| **PostgreSQL** | **15+ (16 recommended)** | `psql --version` | Local install or Docker container (see below) |
| **Git** | Latest | `git --version` | Standard git package |
| **Maven** | *(Optional)* | `./mvnw -v` | **Not required** — project includes Maven Wrapper (`./mvnw`) |

> [!IMPORTANT]
> The backend requires **Java 25**. Verify that `java -version` reports `25.x.x` and `JAVA_HOME` points to the JDK 25 directory.

---

## 2. Database Setup (PostgreSQL)

The backend connects to PostgreSQL for development and production persistence. You can either use a local PostgreSQL installation or Docker.

### Option A: Local PostgreSQL Service (Recommended for native dev)

1. **Install and start PostgreSQL:**
   - **Ubuntu/Debian**:
     ```bash
     sudo apt update
     sudo apt install postgresql postgresql-contrib
     sudo systemctl enable --now postgresql
     ```
   - **macOS (Homebrew)**:
     ```bash
     brew install postgresql@16
     brew services start postgresql@16
     ```
   - **Windows**:
     Download and install PostgreSQL 16 from [postgresql.org](https://www.postgresql.org/download/windows/).

2. **Create the user and database:**
   Run `psql` as postgres superuser:
   ```bash
   sudo -u postgres psql
   ```
   Execute the following SQL commands:
   ```sql
   -- Create role/user
   CREATE USER root WITH PASSWORD '<your-db-password>' CREATEDB SUPERUSER;

   -- Create database owned by root
   CREATE DATABASE sagasia_crm OWNER root;

   -- Grant all privileges
   GRANT ALL PRIVILEGES ON DATABASE sagasia_crm TO root;

   -- Exit
   \q
   ```

3. **Verify the connection:**
   ```bash
   PGPASSWORD='<your-db-password>' psql -h 127.0.0.1 -U root -d sagasia_crm -c "SELECT current_database(), current_user;"
   ```
   You should see `sagasia_crm` and `root`.

---

### Option B: Docker Container (Quickest, no local service needed)

If you have Docker installed, you can spin up the required PostgreSQL instance with one command:

```bash
docker run -d \
  --name sagasia-postgres \
  -e POSTGRES_USER=root \
  -e POSTGRES_PASSWORD='<your-db-password>' \
  -e POSTGRES_DB=sagasia_crm \
  -p 5432:5432 \
  --restart unless-stopped \
  postgres:16
```

To stop or start the container later:
```bash
docker stop sagasia-postgres
docker start sagasia-postgres
```

---

## 3. Environment Configuration (`.env`)

The backend automatically loads environment variables from a `.env` file in the `backend/` directory using `springboot4-dotenv`. Real environment variables override `.env` values, and the test profile ignores `.env`.

1. Navigate to the `backend/` directory:
   ```bash
   cd backend
   ```

2. Copy the sample environment template:
   ```bash
   cp .env.example .env
   ```

3. Inspect/adjust `backend/.env` if your local settings differ:

```properties
# Database Configuration
DB_HOST=127.0.0.1
DB_PORT=5432
DB_NAME=sagasia_crm
DB_USERNAME=root
DB_PASSWORD=<your-db-password>

# Security & JWT Token Signing
APP_SECURITY_TOKEN_SECRET=<at-least-32-random-characters>
APP_SECURITY_TOKEN_EXPIRATION_MINUTES=120

# Initial Admin Seed Account
APP_SECURITY_SEED_ADMIN_EMAIL=admin@sagasia.com
APP_SECURITY_SEED_ADMIN_PASSWORD=<your-admin-password>

# CORS Allowed Origins (Frontend Dev Servers)
APP_CORS_ALLOWED_ORIGIN=http://localhost:3000,http://127.0.0.1:3000,http://localhost:5173,http://127.0.0.1:5173,http://localhost:5173/

# Server Port
SERVER_PORT=8080
```

> [!TIP]
> `DB_PASSWORD`, `APP_SECURITY_TOKEN_SECRET` and `APP_SECURITY_SEED_ADMIN_PASSWORD` have no defaults: the backend won't start until they are set. Use the database password you chose in Step 2, a random token secret of at least 32 characters (for example `openssl rand -base64 48`), and your own admin password. Never commit `backend/.env`.

---

## 4. Run & Test the Backend

Ensure the Maven wrapper is executable (Linux / macOS):
```bash
chmod +x mvnw
```

### A. Run Automated Tests
All 62 unit and integration tests run against an **in-memory H2 database** (`mem:sagasia_test`), so tests pass even if PostgreSQL is temporarily offline:

```bash
./mvnw test
```
*Expected result:* `BUILD SUCCESS`, 62 tests run, 0 failures, 0 errors.

### B. Start the Development Server
To start the Spring Boot application with DevTools hot-reloading:

```bash
./mvnw spring-boot:run
```
*(On Windows cmd/PowerShell, use `mvnw.cmd spring-boot:run`)*

### C. Verify Startup
Once started, the console will log:
```
Started SagasiaApplication in X.X seconds ...
Tomcat started on port 8080 (http) with context path '/'
```

The database schema is automatically initialized (`ddl-auto=update`), and the initial administrator account is automatically seeded.

---

## 5. Endpoints & Development Tools

Once the server is running on `http://localhost:8080`:

| Resource | URL | Description |
|---|---|---|
| **Swagger UI** | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) | Interactive API explorer & documentation |
| **OpenAPI Spec (JSON)** | [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs) | Machine-readable OpenAPI v3 schema |
| **Health Check** | [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health) | Application health status (`{"status":"UP"}`) |

### Test Admin Login via cURL

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@sagasia.com","password":"<your-admin-password>"}'
```

*Expected response:*
```json
{
  "token": "eyJhbGciOi...",
  "refreshToken": "eyJhbGciOi...",
  "user": {
    "id": "...",
    "name": "Administrator",
    "email": "admin@sagasia.com",
    "role": "ADMIN",
    "status": "ACTIVE"
  }
}
```

---

## 6. Production Build & Packaging

To compile and package a self-contained executable JAR:

```bash
./mvnw clean package -DskipTests
```

The compiled JAR will be located at:
```bash
java -jar target/sagasia-0.0.1-SNAPSHOT.jar
```

---

## 7. Troubleshooting & FAQ

### Issue: `psql: error: connection to server at "127.0.0.1", port 5432 failed: Connection refused`
- **Cause**: PostgreSQL server is not running or not listening on port 5432.
- **Fix**: Check PostgreSQL service status:
  - Linux: `sudo systemctl status postgresql` (start with `sudo systemctl start postgresql`).
  - Docker: `docker ps` to ensure `sagasia-postgres` is running.

### Issue: `ERROR: new row for relation "users" violates check constraint "users_role_check"`
- **Cause**: An existing PostgreSQL database has an older check constraint created before `MEMBER` and `SUPER_ADMIN` were added to the `Role` enum.
- **Fix**: Update the check constraint in PostgreSQL:
  ```sql
  ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
  ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'MEMBER'));
  ```

### Issue: `class file has wrong version` or `Java version mismatch`
- **Cause**: You are running Java 24 or older instead of Java 25.
- **Fix**: Check `java -version`. Install JDK 25 and export `JAVA_HOME`:
  ```bash
  export JAVA_HOME=/path/to/jdk-25
  export PATH=$JAVA_HOME/bin:$PATH
  ```

### Issue: `CORS policy: No 'Access-Control-Allow-Origin' header` in browser console
- **Cause**: The frontend client port is not in `APP_CORS_ALLOWED_ORIGIN`.
- **Fix**: Add your client's URL to `backend/.env`:
  ```properties
  APP_CORS_ALLOWED_ORIGIN=http://localhost:5173,http://127.0.0.1:5173,http://localhost:3000
  ```
  and restart the backend.

