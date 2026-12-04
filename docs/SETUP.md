# Aether AI — Setup, Deployment & Testing Guide

## 1. Android Application Overview
Aether AI is an autonomous intelligence organization control center built in Kotlin and Jetpack Compose with:
- **Local Persistence:** Room (`aether_ai_empire.db`) + DataStore preferences.
- **Credential Vault:** Android Keystore (`AES/GCM/NoPadding`) encrypting user-supplied API keys for Google Gemini Direct API, OpenRouter, Groq, Hugging Face, DeepSeek, Ollama, and OpenAI-compatible endpoints.
- **Direct AI Provider Engine (Zero Firebase):** Connects directly to each provider's REST API without Firebase or `google-services.json`, including real model discovery, error diagnostics, and intelligent failover.
- **Open-Source Discovery:** Real live HTTP queries against GitHub REST API and Hugging Face Hub API.
- **Android Automation:** Opt-in `AetherAccessibilityService`, `AetherNotificationService`, `AetherForegroundService` (`dataSync`), and `WorkManager` periodic checks.

## 2. Building & Installing the Android APK
```bash
# Debug APK
gradle :app:assembleDebug

# Unit & Robolectric Tests
gradle :app:testDebugUnitTest

# Signed Release Build (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
gradle :app:assembleRelease
```

## 3. Enabling Android Automation Permissions
1. Open **Android Automation** from the Aether AI navigation drawer.
2. Tap **Open Settings** next to **Accessibility Service** and enable **Aether AI** explicitly.
3. Tap **Open Settings** next to **Notification Listener** if you want permitted notification monitoring.
4. Grant **Post Notifications** so the visible foreground status indicator can display while automation runs.

## 4. Deploying the Cloud Autonomous Engine (`/backend`)
1. Provision a PostgreSQL instance and run `/backend/sql/schema.sql`.
2. Copy `/backend/.env.example` to `/backend/.env` and set `DATABASE_URL`, `AETHER_ADMIN_TOKEN`, and desired AI provider keys.
3. Install dependencies and start:
   ```bash
   cd backend
   npm install
   npx playwright install chromium
   npm run build
   npm start
   ```
4. Enter your deployed HTTPS backend URL in **Settings & API Hub -> Cloud Autonomous Engine** inside the Android app and tap **Save & Ping**.
