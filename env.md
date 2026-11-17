<!--
  Variable names only. Never put real values in this file: it is committed.
  Local values go in backend/.env (git-ignored); deployed values go in the host's secret store.
  DB_PASSWORD, APP_SECURITY_TOKEN_SECRET and APP_SECURITY_SEED_ADMIN_PASSWORD have no built-in
  defaults: the backend will not start without them.
-->

# Database
DB_HOST=127.0.0.1
DB_PORT=5432
DB_NAME=sagasia_crm
DB_USERNAME=root
DB_PASSWORD=<your local database password>
DB_SSL_MODE=prefer

# Security
APP_SECURITY_TOKEN_SECRET=<random string, at least 32 characters>
APP_SECURITY_TOKEN_EXPIRATION_MINUTES=120
APP_SECURITY_CLIENT_IP_HEADER=

# Admin Seed
APP_SECURITY_SEED_ADMIN_EMAIL=admin@sagasia.com
APP_SECURITY_SEED_ADMIN_PASSWORD=<strong password for the first Super Admin>

# CORS
APP_CORS_ALLOWED_ORIGIN=http://localhost:3000,http://127.0.0.1:3000,http://localhost:5173,http://127.0.0.1:5173,http://localhost:5173/

# Server
SERVER_PORT=8080
API_DOCS_ENABLED=true

APP_UPLOAD_DIR=uploads

