# Aether AI — Setup, Deployment & Testing Guide

## 1. Android Application Overview
Aether AI is an autonomous intelligence organization control center built in Kotlin and Jetpack Compose with:
- **Local Persistence:** Room (`aether_ai_empire.db`) + DataStore preferences.
- **Credential Vault:** Android Keystore (`AES/GCM/NoPadding`) encrypting user-supplied API keys for OpenRouter, Groq, Hugging Face, Ollama, and OpenAI-compatible endpoints.
- **Gemini / Firebase AI Logic Status:** Firebase setup was declined during initial provisioning, so Gemini (Firebase AI Logic) calls return a clearly labeled structural notice. Configure an external provider key in **Settings & API Hub** for live LLM inference, or enable Firebase AI Logic in AI Studio.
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
