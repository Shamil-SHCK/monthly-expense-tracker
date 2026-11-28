# Expense Tracker (Offline & Privacy-First)

A 100% offline, privacy-first Android application built with **Kotlin** and **Jetpack Compose (Material 3)** to track daily income ("Money Came") and expenses, view monthly analytics, export PDF/CSV statements, and create password-encrypted backups.

---

## Security & Privacy Architecture

- **Zero Network Capability:** `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` are intentionally omitted from `AndroidManifest.xml`.
- **Cloud Backup Disabled:** `android:allowBackup="false"` with `data_extraction_rules.xml` and `backup_rules.xml` excluding all databases, preferences, and files from cloud backups and device transfers.
- **Screen Privacy:** `WindowManager.LayoutParams.FLAG_SECURE` is enabled in `MainActivity` to block screenshots, screen recording, and Recent Apps previews.
- **Full-Database Encryption:** Uses **SQLCipher for Android** (`net.zetetic:sqlcipher-android`) with **Room** for AES-256 database encryption.
- **Hardware-Backed Key Management:** A random 256-bit database passphrase is encrypted via **Google Tink** (`AES256_GCM` + `AndroidKeysetManager` backed by Android Keystore) and persisted in **Jetpack DataStore**.
- **Biometric App Lock:** Gated by `BiometricPrompt` (`BIOMETRIC_STRONG` or `DEVICE_CREDENTIAL`) on cold launch, after a 30-second background grace period, and via a manual **Lock Now** button.
- **Encrypted Backups (`.enc`):** Password-protected export/restore using `PBKDF2WithHmacSHA256` (120,000 iterations) and Tink `AesGcmJce` (AES-256-GCM) via Android's Storage Access Framework.

---

## Features

- **Dashboard:** Monthly summary cards (Net Balance, Money Came, Expenses), search & type filters (`All`, `Income`, `Expense`), Add/Edit transaction bottom sheet, and swipe-to-delete with Undo.
- **Exact Currency Precision:** All monetary values are stored in minor units (`Long`, e.g., paise/cents) without `Float` or `Double` arithmetic. Default currency symbol is `₹` (configurable in Settings).
- **Reports & Exports:**
  - 6-month Income vs. Expense bar chart (Compose `Canvas`).
  - Category breakdown for Expenses and Income.
  - **Export PDF:** Multi-page A4 monthly ledger using native `android.graphics.pdf.PdfDocument`.
  - **Export CSV:** RFC 4180 compliant CSV export via Storage Access Framework (no storage permissions required).
- **Settings:** Currency symbol selector, Biometric/Device Lock toggle, manual **Lock Now**, and Encrypted Backup/Restore.

---

## Tech Stack

- **Language & Build:** Kotlin (JDK 17), Gradle Kotlin DSL, Version Catalog (`gradle/libs.versions.toml`)
- **SDK:** Min SDK 26 (Android 8.0), Target SDK 35 (Android 15)
- **UI:** Jetpack Compose, Material 3, Navigation Compose
- **Architecture:** MVVM + Repository pattern with Hilt, Coroutines, and `StateFlow`
- **Storage & Security:** Room, SQLCipher (`net.zetetic:sqlcipher-android`), Google Tink, Jetpack DataStore, AndroidX Biometric

---

## Building Locally

1. Clone the repository:
   ```bash
   git clone https://github.com/Shamil-SHCK/monthly-expense-tracker.git
   ```
2. Open the project in **Android Studio** (or build from the command line with Android SDK 35 installed):
   ```bash
   ./gradlew assembleDebug
   ```
3. Run on an emulator or physical Android device:
   ```bash
   ./gradlew installDebug
   ```
