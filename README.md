# Zebra Alex - Investec Private Banking AI Assistant & Multiplatform Suite

An offline-first Kotlin Multiplatform (KMP) application suite for Investec Private Banking, supporting **Android (including foldable devices)** and **Wear OS (App & Glance Wear Widget)**. It combines secure local Room caching, AndroidKeyStore AES-256-GCM credential encryption, biometric widget auto-locking, interactive financial analytics, adaptive foldable layouts, a responsive Jetpack Glance home screen widget, a Glance Wear smartwatch widget, and an on-device AI assistant ("Alex") powered by Google LiteRT-LM using Gemma 4.

<p align="center">
  <img src="./images/image1.jpg" width="32%">
  <img src="./images/image2.jpg" width="32%">
  <img src="./images/image3.jpg" width="32%">
</p>
<p>
  <img src="./images/image4.jpg" width="32%">
</p>

---

## 🚀 Key Features

- **📊 Financial Insights & Analytics Visualizations**:
  - Interactive financial analytics dashboard ([AnalyticsScreen.kt](app/src/main/java/com/example/ui/analytics/AnalyticsScreen.kt)) featuring custom Jetpack Compose Canvas charts:
    - **Asset Allocation Donut Chart**: Account liquidity distribution with real-time percentages and legend breakdown.
    - **Income vs. Expense Cash Flow Bar Chart**: Grouped bar comparison of total inflows (Credits) vs. outflows (Debits) with savings rate metrics.
    - **Spending Category Breakdown**: Visual progress bars categorizing expenses into *Retail & Groceries*, *Food & Dining*, *Bills & Utilities*, *Transfers*, and *Income & Deposits*.
    - **Daily Cash Stream Trend Chart**: Smooth Bezier area chart tracking net cash stream fluctuations over time.
    - **Top Merchant Outflow Rankings**: Ranked expense breakdown by merchant frequency and volume.
    - **Account Selector Filter**: Toggle analytics between *All Accounts* or individual linked accounts.
- **📱 Adaptive Foldable & Large-Screen UI (Galaxy Z Fold 8 Optimized)**:
  - Unified adaptive window and hinge posture detection ([FoldableWindowState.kt](app/src/main/java/com/example/ui/adaptive/FoldableWindowState.kt)) tailoring layouts across **Cover Screen (`COMPACT_COVER`)**, **Main Inner Screen (`MEDIUM_UNFOLDED` / `EXPANDED_UNFOLDED`)**, **Book Mode**, and **Samsung Flex / Tabletop Mode**.
  - Automatic navigation adaptation via Material 3 `NavigationSuiteScaffold` (bottom `NavigationBar` on compact cover screens, `NavigationRail` on unfolded/hinged postures) and multi-pane Bento layouts.
- **🧩 Responsive Jetpack Glance Home Screen Widget**:
  - Android home screen widget ([BankWidgetProvider.kt](app/src/main/java/com/example/receiver/BankWidgetProvider.kt)) displaying primary account details, available balance, sync status, and color-coded transaction history.
  - Adapts dynamically across `COVER_COMPACT`, `STANDARD_MEDIUM`, and `MAIN_EXPANDED` (2-column wide layout on unfolded inner displays).
- **⌚ Wear OS Smartwatch App & Glance Wear Widget**:
  - Native Wear OS UI built with **Wear Compose Material 3 Expressive** (`AppScaffold`, `ScreenScaffold`, `TransformingLazyColumn`, `EdgeButton`, `SwitchButton`, `RadioButton`, dynamic color theming, and `LocalAmbientModeManager`) and **Navigation 3** (`NavDisplay` + `SwipeDismissableSceneStrategy`).
  - Quick-glance Wear OS Widget built with **Glance Wear & Remote Compose** ([BankWearWidget.kt](wear/src/main/java/com/example/wear/widget/BankWearWidget.kt)) adapting across `CONTAINER_TYPE_SMALL` and `CONTAINER_TYPE_LARGE` containers with one-tap balance refresh.
  - Transient background credential sync from the handheld Android app via Google Play Services Wearable DataLayer ([WearSettingsSyncHelper.kt](shared/src/androidMain/kotlin/com/example/data/sync/WearSettingsSyncHelper.kt)), deleting synced DataItems immediately after Wear OS consumes them.
- **🔒 Security Hardening & Biometric Widget Auto-Locking**:
  - **Zero Hardcoded Secrets**: Sandbox credentials are injected at build time via `local.properties` or environment variables (`.env.example`) rather than committed in source code.
  - **Hardware-Backed Credential Storage**: Custom AndroidKeyStore **AES-256-GCM** encrypted `SharedPreferences` wrapper ([SecurePreferences.kt](shared/src/androidMain/kotlin/com/example/data/repository/SecurePreferences.kt)) replacing the deprecated Jetpack `EncryptedSharedPreferences`.
  - **Strict Transport & Backup Policies**: Cleartext HTTP disabled via `network_security_config.xml` (`cleartextTrafficPermitted="false"`) and `android:allowBackup="false"` enforced across `:app` and `:wear`.
  - **Biometric Gate & Auto-Lock**: Access to sensitive financial data is gated by Android `BiometricPrompt`. [WidgetLockManager.kt](app/src/main/java/com/example/security/WidgetLockManager.kt) automatically re-locks the home screen widget 5 minutes after leaving the app (via `AlarmManager` + cancellable coroutine fallback) or immediately on screen-off via `WidgetSecurityService` / `WidgetLockReceiver`.
- **🤖 On-Device AI Financial Assistant ("Alex")**:
  - Powered by **Google LiteRT-LM** running local Gemma 4 models (`gemma-4-E2B-it.litertlm` or `gemma-4-E4B-it.litertlm`) on-device CPU, pre-warmed asynchronously with dynamic thread scaling (4–8 threads based on available cores) via [LiteRtEngineManager.kt](app/src/main/java/com/example/data/ai/LiteRtEngineManager.kt).
  - Equipped with profile-scoped [BankingToolSet.kt](app/src/main/java/com/example/data/ai/BankingToolSet.kt) tools to query accounts, balances, and recent transactions in natural language.
  - In-app [ModelDownloadManager.kt](app/src/main/java/com/example/data/ai/ModelDownloadManager.kt) restricts downloads to HTTPS on trusted hosts (`huggingface.co`, `storage.googleapis.com`) and restricts `/data/local/tmp/` ADB sideloading to debug builds only.
- **🌐 Kotlin Multiplatform (KMP) Shared Core & Investec OpenAPI**:
  - Centralized `shared/` KMP Android library providing unified Ktor 3 + OkHttp 5 API client, Room database caching, cross-platform utilities, and repository logic for both `:app` and `:wear`.
  - Supports Investec OpenAPI accounts, balances, 3-month transaction history, cards, beneficiary payments, and inter-account transfers.
  - Built with **AGP 9.5+**, **Kotlin 2.4+**, **Java 25**, **Hilt DI**, strict zero-warning compilation (`allWarningsAsErrors = true`), and full KDoc documentation.

---

## 🛠️ Project Structure

The codebase is organized into three Gradle modules:

- **`shared/`**: KMP Shared Data & Sync Module (`minSdk 26`, `compileSdk 37`)
  - [InvestecApiService.kt](shared/src/commonMain/kotlin/com/example/data/api/InvestecApiService.kt) — Thread-safe Ktor HTTP client cache and Investec OpenAPI service endpoints.
  - [Models.kt](shared/src/commonMain/kotlin/com/example/data/model/Models.kt) — Room entities and Kotlinx Serialization DTOs for accounts, balances, transactions, beneficiaries, payments, transfers, and cards.
  - [BankDatabase.kt](shared/src/commonMain/kotlin/com/example/data/local/BankDatabase.kt) — Multiplatform Room database and DAOs.
  - [BankRepository.kt](shared/src/commonMain/kotlin/com/example/data/repository/BankRepository.kt) — Offline-first sync coordinator, credential resolution, profile filtering, and payment/transfer actions.
  - [SecurePreferences.kt](shared/src/androidMain/kotlin/com/example/data/repository/SecurePreferences.kt) — AndroidKeyStore AES-256-GCM encrypted `SharedPreferences` implementation.
  - [AndroidKeyValueSettings.kt](shared/src/androidMain/kotlin/com/example/data/repository/AndroidKeyValueSettings.kt) — Unified non-blocking settings wrapper combining `SecurePreferences`, `DataStore`, and build-injected sandbox defaults.
  - [PlatformUtils.kt](shared/src/commonMain/kotlin/com/example/data/repository/PlatformUtils.kt) — Cross-platform date range, timestamp, and lock abstractions.
  - [WearSettingsSyncHelper.kt](shared/src/androidMain/kotlin/com/example/data/sync/WearSettingsSyncHelper.kt) — Transient Wearable DataLayer credential sync between handheld and watch.
- **`app/`**: Handheld Android Application (`minSdk 36`, `targetSdk 37`)
  - [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt) — Biometric authentication gate, adaptive `NavigationSuiteScaffold`, widget lock lifecycle, and Home / Analytics / AI Chat routing.
  - [FoldableWindowState.kt](app/src/main/java/com/example/ui/adaptive/FoldableWindowState.kt) — WindowSizeClass & hinge posture detection (`Flat`, `BookMode`, `TabletopMode`) and adaptive split layouts.
  - [DashboardScreen.kt](app/src/main/java/com/example/ui/dashboard/DashboardScreen.kt) & [DashboardViewModel.kt](app/src/main/java/com/example/ui/dashboard/DashboardViewModel.kt) — Profile selector, account cards, transaction feed, payments/transfers, and API settings.
  - [AnalyticsScreen.kt](app/src/main/java/com/example/ui/analytics/AnalyticsScreen.kt) & [AnalyticsViewModel.kt](app/src/main/java/com/example/ui/analytics/AnalyticsViewModel.kt) — Financial insights dashboard and Compose Canvas charts.
  - [ChatScreen.kt](app/src/main/java/com/example/ui/chat/ChatScreen.kt), [ChatViewModel.kt](app/src/main/java/com/example/ui/chat/ChatViewModel.kt), [LiteRtEngineManager.kt](app/src/main/java/com/example/data/ai/LiteRtEngineManager.kt), [ModelDownloadManager.kt](app/src/main/java/com/example/data/ai/ModelDownloadManager.kt), & [BankingToolSet.kt](app/src/main/java/com/example/data/ai/BankingToolSet.kt) — On-device Gemma 4 chat assistant and model management.
  - [BankWidgetProvider.kt](app/src/main/java/com/example/receiver/BankWidgetProvider.kt) & [WidgetLockManager.kt](app/src/main/java/com/example/security/WidgetLockManager.kt) — Responsive Jetpack Glance home screen widget and biometric lock/timeout coordination.
- **`wear/`**: Wear OS Smartwatch Application (`minSdk 30`, `targetSdk 37`)
  - [BankWearWidget.kt](wear/src/main/java/com/example/wear/widget/BankWearWidget.kt) — Glance Wear & Remote Compose widget (`SMALL` / `LARGE`) with masked account summary and one-tap refresh.
  - [WearBankingAppUi.kt](wear/src/main/java/com/example/wear/presentation/WearBankingAppUi.kt) — Wear Compose Material 3 Expressive + Navigation 3 UI entry point.
  - `presentation/transactions/` — Account Picker, Transactions List, Transaction Detail, and Connection Settings screens.
  - [WearSettingsListenerService.kt](wear/src/main/java/com/example/wear/service/WearSettingsListenerService.kt) — Wearable DataLayer listener receiving settings pushes from the handheld app.

---

## ⚙️ Getting Started

### 1. Prerequisites
- **Android Studio** with **AGP 9.5+** and **JDK 25** configured.
- **Android SDK 37** (`compileSdk 37` / `targetSdk 37`; `:app` requires `minSdk 36`, `:wear` requires `minSdk 30`).
- An emulator or physical device supporting **Biometric Authentication** (plus a Wear OS emulator/device for `:wear`).

### 2. Configure OpenAPI Credentials (Sandbox or Live)
No API credentials are hardcoded in source code.

#### Developer Sandbox Mode
To enable **Sandbox Mode** (`https://openapisandbox.investec.com`), add the three keys from [.env.example](.env.example) into your gitignored `local.properties` file (or export them as environment variables) **before building**:
```properties
INVESTEC_SANDBOX_CLIENT_ID=<your-sandbox-client-id>
INVESTEC_SANDBOX_CLIENT_SECRET=<your-sandbox-client-secret>
INVESTEC_SANDBOX_API_KEY=<your-sandbox-api-key>
```
> **Note:** Both `:app` and `:wear` inject these values into `BuildConfig.SANDBOX_*` at compile time. If they are left unset and no credentials are stored in app settings, Sandbox sync will fail with `Incomplete credentials. Please update settings.`

#### Live Investec OpenAPI Mode
1. Open the app and tap the **Settings** (gear) icon in the top right.
2. Disable **Developer Sandbox Mode**.
3. Enter your **Client ID**, **Client Secret**, and **x-api-key** from the [Investec Developer Portal](https://developer.investec.com/).
4. Tap **Apply & Sync** to store them in AndroidKeyStore-encrypted preferences, sync to Wear OS, and fetch your live accounts and transactions.

### 3. Set Up Local Gemma 4 Model (LiteRT-LM)
The AI assistant runs on-device Google LiteRT-LM models:
1. **In-App Model Manager (Recommended)**: Open the **Chat** tab and tap the **Model Downloader** icon in the top app bar to download either **Gemma 4 (2B IT)** (`~1.5 GB`) or **Gemma 4 (4B IT)** (`~3.2 GB`) over HTTPS from Hugging Face.
2. **Manual ADB Sideload (Debug Builds Only)**: Push a `.litertlm` file to `/data/local/tmp/` for local testing:
   ```bash
   adb push gemma-4-E2B-it.litertlm /data/local/tmp/
   # or
   adb push gemma-4-E4B-it.litertlm /data/local/tmp/
   ```

### 4. Building Project Targets
- **Android Handheld App**: `./gradlew :app:assembleDebug`
- **Wear OS Smartwatch App**: `./gradlew :wear:assembleDebug`

---

## 🧪 Testing

The project includes JVM unit tests, Compose UI tests, **Robolectric** tests, and **Roborazzi** screenshot tests covering ViewModels, foldable window postures and layouts, widget locking, AI tool execution, model downloads, and the Wear OS app/widget:

```bash
# Run unit tests across handheld and Wear OS modules
./gradlew :app:testDebugUnitTest :wear:testDebugUnitTest
```

---

## 🗺️ Roadmap Status

- [x] **Android App & Responsive Jetpack Glance Widget**
- [x] **Kotlin Multiplatform (KMP) Shared Data Core (Android + Wear OS)**
- [x] **Financial Analytics & Compose Canvas Charts**
- [x] **Foldable & Large-Screen Adaptive UI (Galaxy Z Fold 8 Cover, Main, Book, & Flex Modes)**
- [x] **Wear OS Smartwatch App (M3 Expressive + Navigation 3) & Glance Wear Widget**
- [x] **Security Hardening (AndroidKeyStore AES-256-GCM, Zero Hardcoded Secrets, HTTPS Enforcement) & KDocs**

---

## PS

Excuse me if I break something
