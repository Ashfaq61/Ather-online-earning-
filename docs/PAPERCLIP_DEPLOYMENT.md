# AETHER AI × Paperclip Private Cloud Deployment & Operations

This guide deploys the **Paperclip orchestration server** (`github.com/paperclipai/paperclip`, MIT license) alongside the **AETHER AI Cloud Engine** on a private Linux/cloud host using **PostgreSQL 17**, **Node.js `24.11+`**, **pnpm `9.15.4`**, and **HTTPS TLS**. **Firebase is completely excluded.**

---

## 1. Security & Privacy Architecture

1. **Private Binding Only:**
   - Paperclip (`:3100`) and AETHER AI backend (`:8080`) bind strictly to `127.0.0.1` inside Docker Compose (`backend/deploy/paperclip-compose.yml`).
   - Do **not** expose ports `3100` or `5432` to the public internet.
   - Recommend placing your private VPS behind **Tailscale / WireGuard** or strict security-group CIDR allowlists, fronted by **Caddy** on `443/tcp` (HTTPS).
2. **No Public Admin Routes:**
   - `Caddyfile` blocks `/paperclip-admin*`, `/api/companies*`, and `/api/auth*` at the edge.
   - Only authenticated AETHER AI Bridge routes (`/api/paperclip/*`, `/api/mcp/*`, `/api/a2a/*`, `/api/ceo/*`, etc.) are reachable over HTTPS using `Authorization: Bearer <AETHER_ADMIN_TOKEN>`.
3. **Secrets Outside Source Code:**
   - Configure `POSTGRES_PASSWORD`, `AETHER_ADMIN_TOKEN`, `PAPERCLIP_API_TOKEN`, and AI provider keys in `/backend/.env` (chmod `600`).

---

## 2. Deployment Steps

1. Prepare `/backend/.env` from `/backend/.env.example`:
   ```bash
   cp backend/.env.example backend/.env
   chmod 600 backend/.env
   ```
   Populate strong random secrets for `AETHER_ADMIN_TOKEN`, `PAPERCLIP_API_TOKEN`, and `POSTGRES_PASSWORD`.
2. Start PostgreSQL 17, upstream Paperclip (`Node 24.11` / `pnpm@9.15.4`), AETHER backend, and Caddy HTTPS proxy:
   ```bash
   docker compose -f backend/deploy/paperclip-compose.yml up -d
   ```
3. Verify local health:
   ```bash
   curl -s http://127.0.0.1:8080/health
   ```

---

## 3. Backups & Rollback

- **Create verified SHA-256 backup (optionally AES-256 GPG encrypted):**
  ```bash
  bash backend/deploy/backup-postgres.sh
  ```
- **Rollback to a verified backup snapshot:**
  ```bash
  bash backend/deploy/restore-postgres.sh ./backups/aether_paperclip_YYYYMMDDTHHMMSSZ.sql.gz
  ```

---

## 4. Connecting the AETHER AI Android Control Center

1. Open **AETHER AI** on Android -> **Settings & API Configuration**.
2. In **Cloud Autonomous Engine**, enter your HTTPS URL (for example, `https://aether.private.example`).
3. In **Paperclip Private Control Plane**, enter the `AETHER_ADMIN_TOKEN` (stored inside **Android Keystore AES-256-GCM**) and tap **Save & Sync Paperclip**.
4. Tap **Check Paperclip Status** to confirm PostgreSQL persistence, company budget caps, and the 9-agent org hierarchy.
