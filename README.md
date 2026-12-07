# Nyxgram

**Nyxgram** (`app.nyxgram.android`) is a custom open-source Android Telegram client featuring a built-in **WTBS Keyword Auto-Send Engine** and **Background Keep-Alive Service**.

## Key Features

- **Native Keyword Auto-Send Engine**
  - Local per-account rule management (positive keywords, negative/exclusion keywords, custom reply templates with `{sender}`, `{product_name}`, `{price}`, and *Serba-Serbi* catch-all mode).
  - Multi-stage WTBS filtering: Strict WTB Intent Filter, Paid Promote Detector, Ignore Filter (bots, `JGN REPLY`, admin test traps, base notices), Channel Posts Only toggle, and `@BASEWIB` minimum-price guard.
  - Anti-spam protections: random jitter delay, per-chat cooldown, per-minute reply cap, message deduplication, subtle text variation, and Dry-Run / Notification-only mode.
  - Local JSON Export/Import and activity logs under **Settings → Nyxgram Settings → Nyxgram Auto-Send**.
- **Background Keep-Alive**
  - Dedicated `NyxAutoSendService` Foreground Service (`dataSync`) with partial wakelock and `ConnectionsManager` background pause bypass while Auto-Send is active.
- **Automated Cloud Builds (GitHub Actions)**
  - Runs JUnit tests (`AutoSendEngineTest`) and builds signed release APKs (`universal`, `arm64-v8a`, `x86_64`) automatically via `.github/workflows/build.yml`.

## Building via GitHub Actions

1. Add the following **Repository Secrets** under **Settings → Secrets and variables → Actions**:
   - `API_ID` — your Telegram API ID from https://my.telegram.org
   - `API_HASH` — your Telegram API Hash from https://my.telegram.org
   - *(Optional)* `GOOGLE_SERVICES_JSON` (base64-encoded Firebase `google-services.json` for `app.nyxgram.android` & `app.nyxgram.android.beta`; a placeholder config is generated automatically if omitted)
   - *(Optional)* `KEYSTORE_JKS`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` for custom release signing
2. Push to `main` or trigger **Build Nyxgram APK** from the **Actions** tab.
3. Download the **`nyxgram-apks`** artifact once the workflow completes.

## Local Compilation

1. Clone recursively:
   ```bash
   git clone --recursive <repository-url>
   ```
2. Add `apiId`, `apiHash`, and keystore properties (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) to `local.properties`.
3. Place `google-services.json` (configured for `app.nyxgram.android` and `app.nyxgram.android.beta`) in `TMessagesProj_App/`.
4. Run unit tests and assemble release APKs:
   ```bash
   ./gradlew :TMessagesProj:testDebugUnitTest --tests "app.nyxgram.autosend.AutoSendEngineTest"
   ./gradlew :TMessagesProj_App:assembleRelease
   ```

## License

Licensed under the **GNU General Public License v2 or later** (see [LICENSE](LICENSE)), derived from Telegram for Android and open-source community modifications.
