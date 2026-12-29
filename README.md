# PocketLedger — Offline-First Android Expense Manager

Calm, local-first, zero-login Android Expense Manager (`com.pocketledger.app`) built with **Kotlin, Jetpack Compose, Material 3, Room (SQLite), DataStore, WorkManager, and BiometricPrompt** — **zero `INTERNET` permission**.

## Direct APK Download (v1.1.0)
- **Download:** [PocketLedger-v1.1.0.apk](https://raw.githubusercontent.com/akashmadhu04/PocketLedger/main/releases/PocketLedger-v1.1.0.apk) (`2.9 MB`, Android 8.0+ / API 26–34)
- **Package:** `com.pocketledger.app` • **Version:** `1.1.0` (`versionCode 110`)
- **SHA-256:** `dcecdbe98b15480ecb3ea9d0a94e3b4c39fdc7dc09a02dfae2ee3a99b88daeec`

## Features
- **Exact Integer Money Math:** All amounts stored strictly as `Long` minor units (paise/cents) with `en-IN` Indian grouping (`₹1,00,000.00`).
- **Home & Quick-Add:** Safe-to-Spend daily pacing, 4 high-signal KPIs, custom `tnum` keypad, progressive disclosure, split transactions, receipt attachments, and Undo Snackbar.
- **Dues & Advisor (`v1.1.0`):**
  - **People (Receivables & Payables):** Track money paid for friends, split bills, office reimbursements, money lent with return dates, and money you owe — with partial repayments and 1-tap polite reminders.
  - **Loans & EMIs:** Exact `BigDecimal`-backed reducing-balance EMI calculator (including 0% No-Cost EMIs), amortization preview, and extra monthly prepayment savings simulator.
  - **Credit Cards:** Utilization gauge, monthly APR cost, and Minimum-Due Trap comparison.
  - **Friend-Style Offline Advisor:** Calm local tips (net dues balance, overdue nudges, office claim reminders, high-APR card alerts, EMI-to-income check, Snowball vs Avalanche comparison).
- **Budgets, Bills, Goals & Stats:** Zero-based envelopes with Cover Overspending, recurring bills with 29th–31st clamping & local reminders, zero-baseline Canvas charts, biometric/PBKDF2 PIN lock, and Home Screen widget.
- **Data Portability:** Full SAF JSON backup/restore and CSV export.
- **Crash Safety:** Non-obfuscated safe shrinking (`LocalLifecycleOwner` kept explicitly) + isolated `CrashReportActivity` diagnostic viewer.
