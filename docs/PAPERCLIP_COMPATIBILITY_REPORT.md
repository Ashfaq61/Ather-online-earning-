# AETHER AI × Paperclip (`paperclipai/paperclip`) — Audit & Compatibility Report

**Target Repository:** `https://github.com/paperclipai/paperclip`  
**Audit Date:** 2026-12-04  
**Integration Mode:** Hybrid Private Control Plane (Paperclip Core + Aether AI Custom Earning Workflows)  
**Firebase Status:** Strictly Prohibited & Excluded (PostgreSQL + Self-Hosted Auth Only)

---

## 1. Repository & License Audit

| Attribute | Verified Specification | Compatibility with AETHER AI |
|---|---|---|
| **Source Repository** | `github.com/paperclipai/paperclip` | Open-source self-hosted agent company control plane |
| **License** | **MIT License** | Permissive for commercial use, private hosting, and custom extensions |
| **Release Baseline** | Latest 2026 release line (`2026.1202.0+` with always-on MCP discovery) | Compatible via REST + MCP + adapter bridge |
| **Node.js Requirement** | `>= 24.11.0` (`engines.node`) | Configured in `/backend/package.json` & cloud Docker/deploy manifest |
| **Package Manager** | `pnpm@9.15.4` (`pnpm` workspaces) | Configured in `/backend/deploy` & cloud build instructions |
| **Database Engine** | **PostgreSQL 17** (external `DATABASE_URL`; embedded PGlite for local dev) | Fully aligns with Aether AI's Firebase-free PostgreSQL architecture |
| **ORM & Schema** | Drizzle ORM (`packages/db`) in upstream; parameterized SQL (`pg`) in Aether Bridge | Clean schema interoperability with zero Firebase dependencies |
| **Auth Model** | Upstream **Better Auth** (sessions/API keys) + Private Bearer Token on Aether Bridge | Encrypted token stored in Android Keystore (`AES-256-GCM`); private HTTPS server |

---

## 2. Core Paperclip Architecture vs. AETHER AI Capabilities

| Domain Primitive | Provided Natively by Paperclip | Custom AETHER AI Extension Required |
|---|---|---|
| **Company & Multi-Tenancy** | `/api/companies` (top-level boundary) | Mapped to `AETHER AI` company org unit |
| **CEO & Department Hierarchy** | `/api/agents` org chart & reporting lines | CEO + 8 specialist departments (`Research`, `Accounts`, `Freelance`, `Digital Products`, `AI Factory`, `Marketing`, `Finance`, `Security`) |
| **Goals & Projects** | `/api/goals`, `/api/projects` linked upward | Maps Aether CEO strategic objectives & Pakistan eligibility targets to Paperclip goals |
| **Issues & Atomic Checkout** | `/api/issues` + atomic lock (`paperclipCheckoutIssue`) | Prevents duplicate execution across specialist agents locally & in cloud |
| **Heartbeats** | Event/timer wakeups (`/api/agents/:id/heartbeat`) | Dispatches Aether custom earning tools instead of raw shell chat loops |
| **Hard Monthly Budgets** | `budgetMonthlyCents` / `spentMonthlyCents` 100% hard pause | Integrated with `ResourceAutonomyMonitor` + provider cost telemetry |
| **MCP Integration** | `@paperclipai/mcp-server` (always-on MCP tools) | Bridged with `McpAndA2aBus` permission checks & credential isolation |
| **Runtime Adapters** | Claude Code, Codex, Cursor, OpenClaw, Hermes, HTTP webhooks | Extended with OpenRouter, Groq, Hugging Face Inference, Ollama, and Playwright browser workers |

---

## 3. Custom Earning Workflows Built Outside Paperclip Core

Paperclip is an orchestration control plane—it does **not** perform earning operations natively. Aether AI implements these custom workflows in isolated modules:

1. **Online Earning Platform Research:** Live GitHub REST API & Hugging Face Hub search, license analysis, Pakistan payment-rail verification (`Payoneer`, local PKR wire), and ToS compliance audits.
2. **Browser & Computer-Use Automation:** Controlled Android WebView DOM verifier + cloud Playwright headless Chromium inspection with SSRF protection (loopback/metadata IP blocking).
3. **Android Accessibility & Notification Automation:** Explicit opt-in `AetherAccessibilityService`, `AetherNotificationService`, and `ForegroundService` (`dataSync`), with OTP redaction and Emergency Stop kill-switch.
4. **AI Software Development Sandbox:** Isolated `sandbox/<branch>` generation, syntax/static checks, vulnerability/secret scanning, deterministic bug detection, and clean rollback snapshots.
5. **Digital Product Creation & Packaging:** Templates, SaaS utilities, pricing tracking, documentation, and mandatory human approval gate before publishing.
6. **Customer Acquisition & Support CRM:** Client lead pipeline, proposal drafting, support tickets, and human-gated refund approvals.
7. **Verified Financial Reporting:** Strict double-check separation between `INCOME_VERIFIED`, `INCOME_PENDING`, and `EXPENSE` with zero fabricated revenue.

---

## 4. Security & Privacy Architecture

- **Private Control Plane:** Paperclip & Aether Bridge bind strictly to loopback (`127.0.0.1`) behind a TLS-terminating Caddy/Nginx HTTPS reverse proxy with private firewall rules—never exposing admin APIs unauthenticated.
- **Zero Hardcoded Secrets:** Cloud tokens and database URLs live strictly in server environment variables (`.env`), and Android stores the operator Bearer token exclusively inside **Android Keystore (`AES/GCM/NoPadding`)**.
- **Human-in-the-Loop Governance:** Financial transactions, external client proposals, product launches, and KYC/CAPTCHA/OTP actions require explicit human approval even when Paperclip heartbeats run autonomously.
- **Native Android Control Center Preserved:** The 15-module AETHER AI Jetpack Compose Android app remains the primary operator console; it never replaces the native app with Paperclip's React web dashboard.
