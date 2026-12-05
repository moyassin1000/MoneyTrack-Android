# MoneyTrack Android
Commercial personal finance app under development. V1.0.0 Build 1 is an initial test build, not a production release.

Features: animated icon convergence splash; bilingual Arabic/English UI; local income/expense ledger with add/edit/delete; monthly dashboard and budget; category report; EGP/USD/EUR currency display (single ledger currency); dark mode. No cloud, ads, bank access or analytics in Build 1. Local data is not yet encrypted; do not use for sensitive real financial data until security work is completed.

Build with JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:assembleDebug :app:testDebugUnitTest :app:bundleRelease`. GitHub Actions uploads debug APK and unsigned release AAB. Play signing, privacy review, encrypted storage, monetization, expanded reports and other roadmap features are pending.
