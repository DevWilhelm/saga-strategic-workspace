# SAGASIA CRM: deployment plan (DigitalOcean Droplet, Singapore)

One Ubuntu server runs everything:

- **Nginx** on port 80 serves the website and forwards `/api/*` to the backend.
- **Backend** (Spring Boot, Java 25) runs under PM2 and listens only on `127.0.0.1:8080`, never on the internet.
- **PostgreSQL 16** runs on the same server and listens only on localhost.
- **Uploaded files** go to the server's disk (`/var/lib/sagasia/uploads`).

```
Browser ──http──▶ Nginx :80 ─┬─ /          → /var/www/sagasia/current  (React build)
                             └─ /api/*     → 127.0.0.1:8080            (Spring Boot, PM2)
                                                   │
                                                   └──▶ PostgreSQL 16 (localhost)
```

This replaces the App Platform setup. `.do/app.yaml` and `backend/Dockerfile` are not used by this plan. CI still builds the Docker image as a check.

Placeholders used below: `<DROPLET_IP>`, `<YOUR_HOME_IP>`, `<SSH_KEY_FINGERPRINT>`. Never write real passwords into this file or into git.

---

## Budget (limit: $50 / month)

| Item | Plan | $/month |
|---|---|---|
| Droplet | Basic Regular, 2 vCPU / 4 GiB / 80 GiB SSD (`s-2vcpu-4gb`), sgp1 | 24.00 |
| Droplet backups | Weekly (20% of droplet price) | 4.80 |
| Monitoring, Cloud Firewall | Free | 0.00 |
| **Total** | | **28.80** |

- **Room left: about $21.** Later options:
  - a Spaces bucket for files and off-server database copies, $5;
  - a managed PostgreSQL database, from about $15.

  Adding both stays under $50.
- **Why 4 GiB:** Java and PostgreSQL share the server. On 2 GiB plans ($12 / $18) the backend runs short of memory under load.
- **Prices:** DigitalOcean list prices on 2026-11-18. Check again with `doctl compute size list` before creating.
- **Guardrail:** in the control panel go to **Billing → Billing alerts** and set an alert at **$40**. `doctl` can't set this.

---

## Step 0: Before you start (your PC)

1. **Install and sign in to `doctl`.** It was not found on Wilhelm's PC on 2026-11-18:
   ```bash
   winget install DigitalOcean.Doctl
   ```
   ```bash
   doctl auth init
   ```
   ```bash
   doctl account get
   ```
2. **SSH key.** Create one if you don't have `~/.ssh/id_ed25519.pub`:
   ```bash
   ssh-keygen -t ed25519 -C "sagasia-deploy"
   ```
   Upload it to DigitalOcean and note the fingerprint:
   ```bash
   doctl compute ssh-key import sagasia-deploy --public-key-file ~/.ssh/id_ed25519.pub
   ```
   ```bash
   doctl compute ssh-key list
   ```
3. **New secrets.** Generate these and keep them in a password manager, never in chat or git:

   | Secret | How to make it |
   |---|---|
   | Database password | `openssl rand -hex 24` |
   | Token secret | `openssl rand -base64 48` |
   | First admin password | `openssl rand -hex 8`; it needs letters and numbers. Change it after the first sign-in. |

   Don't reuse any value from your laptop's `backend/.env`.

---

## Step 1: Create the Droplet (Singapore)

1. **Check the size and image are available:**
   ```bash
   doctl compute size list | grep s-2vcpu-4gb
   ```
   ```bash
   doctl compute image list-distribution | grep ubuntu-24-04
   ```
2. **Create the droplet** with weekly backups and monitoring:
   ```bash
   doctl compute droplet create sagasia-crm \
     --region sgp1 \
     --size s-2vcpu-4gb \
     --image ubuntu-24-04-x64 \
     --ssh-keys <SSH_KEY_FINGERPRINT> \
     --enable-backups \
     --enable-monitoring \
     --tag-names sagasia \
     --wait
   ```
   Ubuntu 24.04 LTS ships PostgreSQL 16, the same version you use locally and in CI.
3. **Get the IP address:**
   ```bash
   doctl compute droplet list --format Name,PublicIPv4,Region,Status
   ```
4. **Cloud Firewall.** This allows SSH only from your IP, and web traffic from anywhere:
   ```bash
   doctl compute firewall create --name sagasia-fw \
     --tag-names sagasia \
     --inbound-rules "protocol:tcp,ports:22,address:<YOUR_HOME_IP>/32 protocol:tcp,ports:80,address:0.0.0.0/0,address:::/0 protocol:tcp,ports:443,address:0.0.0.0/0,address:::/0" \
     --outbound-rules "protocol:tcp,ports:all,address:0.0.0.0/0,address:::/0 protocol:udp,ports:all,address:0.0.0.0/0,address:::/0 protocol:icmp,address:0.0.0.0/0,address:::/0"
   ```
   If your home IP changes, update the SSH rule: `doctl compute firewall update …` or the control panel.

**Done when:** `ssh root@<DROPLET_IP>` logs in without a password.

---

## Step 2: Update Ubuntu, install Nginx, Java 25, PostgreSQL, PM2

Run these on the server as `root`.

**2.1 Update and reboot**
```bash
apt update && apt -y full-upgrade && reboot
```
Log in again after a minute. Security updates install automatically from now on (`unattended-upgrades` is on by default).

**2.2 Swap (safety net for memory spikes)**
```bash
fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile && echo '/swapfile none swap sw 0 0' >> /etc/fstab
```

**2.3 Nginx and the server firewall**
```bash
apt install -y nginx
ufw allow OpenSSH && ufw allow 'Nginx Full' && ufw --force enable
```

**2.4 Java 25 (Temurin, same as your PC and CI)**
```bash
apt install -y wget gpg
wget -qO - https://packages.adoptium.net/artifactory/api/gpg/key/public | gpg --dearmor -o /etc/apt/trusted.gpg.d/adoptium.gpg
echo "deb https://packages.adoptium.net/artifactory/deb $(. /etc/os-release; echo $VERSION_CODENAME) main" > /etc/apt/sources.list.d/adoptium.list
apt update && apt install -y temurin-25-jdk
java -version
```
Expect `25.x`.

**2.5 PostgreSQL 16**

This step was on the "defer" list, but it is **required**: the backend refuses to start without a database.
```bash
apt install -y postgresql
sudo -u postgres psql
```
Inside `psql`:
```sql
CREATE ROLE sagasia_app LOGIN;
\password sagasia_app
CREATE DATABASE sagasia_crm OWNER sagasia_app;
\q
```
`\password` asks for the database password from Step 0. Typing it here keeps it out of the shell history. PostgreSQL listens only on localhost by default; leave it that way. The backend creates all tables itself (Flyway) on first start.

**2.6 PM2 (Node.js process manager)**
```bash
apt install -y nodejs npm
npm install -g pm2
pm2 -v
```

**2.7 App user and folders**
```bash
adduser --system --group --home /opt/sagasia sagasia
mkdir -p /opt/sagasia/api/releases /var/www/sagasia/releases /var/lib/sagasia/uploads /var/backups/sagasia /etc/sagasia
chown -R sagasia:sagasia /opt/sagasia /var/lib/sagasia
chown postgres:postgres /var/backups/sagasia
```

**2.8 Backend settings file**

Create `/etc/sagasia/api.env` with `nano /etc/sagasia/api.env`:
```ini
SPRING_PROFILES_ACTIVE=prod
SERVER_ADDRESS=127.0.0.1
SERVER_PORT=8080

DB_HOST=127.0.0.1
DB_PORT=5432
DB_NAME=sagasia_crm
DB_USERNAME=sagasia_app
DB_PASSWORD=<database password from Step 0>
DB_SSL_MODE=disable

APP_SECURITY_TOKEN_SECRET=<token secret from Step 0>
APP_SECURITY_SEED_ADMIN_EMAIL=<real admin email>
APP_SECURITY_SEED_ADMIN_PASSWORD=<first admin password from Step 0>

# Nginx passes the visitor's IP in this header. Without it, login throttling
# sees every visitor as 127.0.0.1 and one person's typos lock out everyone.
APP_SECURITY_CLIENT_IP_HEADER=X-Real-IP

# Must match the address in the browser exactly (scheme + host, no trailing slash).
# Change to https://workspace.sagasiaconsulting.com when the domain and HTTPS are added.
APP_CORS_ALLOWED_ORIGIN=http://<DROPLET_IP>

API_DOCS_ENABLED=false
APP_STORAGE_PROVIDER=local
APP_UPLOAD_DIR=/var/lib/sagasia/uploads
```
Then lock it down:
```bash
chown root:sagasia /etc/sagasia/api.env && chmod 640 /etc/sagasia/api.env
```

`DB_SSL_MODE=disable` is safe here because the database is on the same machine. The `prod` profile otherwise defaults to `require`, which is meant for a managed database.

---

## Step 3: Build and upload

Run these on your PC in Git Bash, from the project folder. Build from an up-to-date `main`:
```bash
git checkout main && git pull
```

**3.1 Backend (API)**
```bash
cd backend
./mvnw -B clean package
ls target/sagasia-*.jar
cd ..
```
This runs the tests too; add `-DskipTests` only if CI is already green for this exact commit.

**3.2 Frontend (app)**

Pass the settings on the command line. Your `frontend/.env.local` says `VITE_USE_MOCK=true`, and a plain `npm run build` would ship a site full of **fake data**.

`MSYS_NO_PATHCONV=1` is required in Git Bash. Without it, Git Bash turns `/api` into `C:/Program Files/Git/api` before Vite sees it. The site then loads, but every sign-in fails with "Can't reach the CRM server" (this happened on the first deploy, 2026-11-19).
```bash
cd frontend
npm ci
MSYS_NO_PATHCONV=1 VITE_USE_MOCK=false VITE_API_BASE_URL=/api npm run build
grep -l 'baseURL' dist/assets/*.js | xargs grep -l '`/api`' >/dev/null \
  && ! grep -rlE "localhost:8080|Program Files" dist \
  && echo "build OK" || echo "STOP: wrong API address in build"
tar -czf ../frontend-dist.tgz -C dist .
cd ..
```

**3.3 Upload**
```bash
scp backend/target/sagasia-*.jar root@<DROPLET_IP>:/opt/sagasia/api/releases/api-$(date +%Y%m%d-%H%M).jar
scp frontend-dist.tgz root@<DROPLET_IP>:/tmp/
```

**3.4 Install the release (on the server)**
```bash
# Backend: point "current" at the newest jar
cd /opt/sagasia/api && ln -sfn "$(ls -t releases/api-*.jar | head -1)" current.jar && chown -h sagasia:sagasia current.jar

# Frontend: unpack into a dated folder, then point "current" at it
R=/var/www/sagasia/releases/web-$(date +%Y%m%d-%H%M)
mkdir -p $R && tar -xzf /tmp/frontend-dist.tgz -C $R && ln -sfn $R /var/www/sagasia/current && rm /tmp/frontend-dist.tgz
```
Older releases stay in `releases/`. Rolling back means pointing `current` at the previous one (see **Rollback**).

---

## Step 4: Run the API with PM2 and connect Nginx

**4.1 Start script.** It loads the settings and starts Java. Create `/opt/sagasia/api/run.sh`:
```bash
#!/bin/bash
set -a; . /etc/sagasia/api.env; set +a
exec java -XX:MaxRAMPercentage=50 -XX:+ExitOnOutOfMemoryError -jar /opt/sagasia/api/current.jar
```
```bash
chmod 750 /opt/sagasia/api/run.sh && chown sagasia:sagasia /opt/sagasia/api/run.sh
```
`MaxRAMPercentage=50` gives Java about 2 GiB and leaves the rest for PostgreSQL and Nginx.

**4.2 Start it under PM2 as the `sagasia` user, and start it again after reboots**
```bash
sudo -u sagasia pm2 start /opt/sagasia/api/run.sh --name sagasia-api --interpreter bash
sudo -u sagasia pm2 save
pm2 startup systemd -u sagasia --hp /opt/sagasia
sudo -u sagasia pm2 install pm2-logrotate
```
Then check it:
```bash
sudo -u sagasia pm2 logs sagasia-api --lines 50
```
Wait for `Started SagasiaApplication`, then:
```bash
curl -s http://127.0.0.1:8080/actuator/health
```
Expect `{"status":"UP"...}`.

> PM2 is built for Node.js apps but runs Java fine through `run.sh`. systemd, which is built into Ubuntu, would do the same job without Node.js. Either works; this plan uses PM2 as requested.

**4.3 Nginx site.** Create `/etc/nginx/sites-available/sagasia`:
```nginx
server {
    listen 80 default_server;
    listen [::]:80 default_server;
    server_name _;            # becomes workspace.sagasiaconsulting.com later

    server_tokens off;
    root /var/www/sagasia/current;
    index index.html;

    client_max_body_size 50m; # the app accepts uploads up to 50 MB

    gzip on;
    gzip_types text/css application/javascript application/json image/svg+xml;

    # API -> Spring Boot (keeps the /api prefix)
    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 120s;
    }

    # Built files have a hash in their name: cache them for a year
    location /assets/ {
        expires 1y;
        add_header Cache-Control "public, immutable";
        try_files $uri =404;
    }

    # Every other path is a page of the React app
    location / {
        add_header Cache-Control "no-cache";
        try_files $uri /index.html;
    }
}
```
Enable it:
```bash
ln -s /etc/nginx/sites-available/sagasia /etc/nginx/sites-enabled/sagasia
rm -f /etc/nginx/sites-enabled/default
nginx -t && systemctl reload nginx
```
`/actuator/health` is deliberately not exposed to the internet; only Nginx and you, on the server, can reach it.

**4.4 Nightly database backup** (kept 14 days; the weekly droplet backup copies these off the server)
```bash
cat > /etc/cron.d/sagasia-db-backup <<'EOF'
15 2 * * * postgres pg_dump -Fc sagasia_crm > /var/backups/sagasia/db-$(date +\%F).dump && find /var/backups/sagasia -name 'db-*.dump' -mtime +14 -delete
EOF
```

---

## Checks after the first deploy

Open `http://<DROPLET_IP>`:

- [ ] Sign in with the seed admin. Then **Profile → Change password** immediately.
- [ ] **Settings → Categories** and **Settings → Industries**: add the real ones. A new database has none, and accounts can't be created without them.
- [ ] Create the team's user accounts.
- [ ] Click every menu item; press **F5** on a deep page such as an account. It must reload, not show 404.
- [ ] Upload a small file to an account, download it, delete it.
- [ ] `http://<DROPLET_IP>/v3/api-docs` and `/swagger-ui.html` do **not** show the API (404 or the app's page).
- [ ] Wrong password twice, then the right one: you get in.
- [ ] `sudo -u sagasia pm2 status` shows `online` with 0 restarts.
- [ ] `sudo reboot`, wait 1 minute: the site comes back by itself.

---

## Deferred (with notes)

| Item | Status | What to do |
|---|---|---|
| **HTTPS** | Deferred, but **don't wait long** | Without HTTPS, passwords and client data cross the internet unencrypted. Until it's done, use the site for testing only: no real client data, no reused passwords. When the domain is ready: `apt install -y certbot python3-certbot-nginx && certbot --nginx -d workspace.sagasiaconsulting.com`. It's free and renews itself. |
| **Domain** | Deferred | Subdomain: **`workspace.sagasiaconsulting.com`**, so the live company site isn't touched. Add an **A record** `workspace → <DROPLET_IP>` wherever that domain's DNS is managed. Then set `server_name workspace.sagasiaconsulting.com;` in Nginx, change `APP_CORS_ALLOWED_ORIGIN` to `https://workspace.sagasiaconsulting.com`, and run `sudo -u sagasia pm2 restart sagasia-api`. **If the origin doesn't match the address in the browser, every sign-in fails with "Request failed with status code 403".** |
| **PostgreSQL** | **Not deferrable**, done in Step 2.5 | Optional later: move to a managed database (about $15/mo, automatic backups and failover). Set `DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD` and `DB_SSL_MODE=require`, restore with `pg_restore`, restart. |
| **Off-server file backups** | Optional | Spaces ($5/mo): copy `/var/lib/sagasia/uploads` and the nightly dumps there, or switch `APP_STORAGE_PROVIDER=s3`. |

---

## Releasing a new version later

1. CI is green on `main`.
2. Do Step 3: build, upload and install, which creates new dated releases.
3. Restart and check:
   ```bash
   sudo -u sagasia pm2 restart sagasia-api
   ```
   ```bash
   sudo -u sagasia pm2 logs sagasia-api --lines 30
   ```
   Then run the checks above, sign-in and one page at least.

Database changes ship inside the jar as Flyway migrations and apply on start. The nightly dump from step 4.4 is the safety copy; take a fresh one first for risky releases:
```bash
sudo -u postgres pg_dump -Fc sagasia_crm > /var/backups/sagasia/db-before-release.dump
```

## Rollback

```bash
# API: point back to the previous jar, restart
cd /opt/sagasia/api && ls -t releases/          # second line = previous
ln -sfn releases/<previous>.jar current.jar && sudo -u sagasia pm2 restart sagasia-api

# Website: point back to the previous build (no restart needed)
ls -t /var/www/sagasia/releases/ && ln -sfn /var/www/sagasia/releases/<previous> /var/www/sagasia/current
```
If a release changed the database and must be undone, restore the dump taken before it:
```bash
pg_restore --clean -d sagasia_crm
```
Run that as the `postgres` user, with the release dump. Old jars can't always read a newer schema, so roll back the API and the database together.

---

