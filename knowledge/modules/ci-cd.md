---
updated: 2026-12-11
tags: [gf]
---
# ci-cd

## هدف
بیلد و تست خودکار، و انتشار نسخهٔ امضاشده در GitHub Releases.

## فایل‌ها
- `.github/workflows/ci.yml` — هر push به `main` و PR: `assembleDebug testDebugUnitTest` روی ubuntu + JDK 17؛ APK دیباگ در Artifacts.
- `.github/workflows/release.yml` — تگ `v*` یا اجرای دستی: keystore از Secret، `assembleRelease bundleRelease`، انتشار APK و AAB با `softprops/action-gh-release`. `versionName` از تگ، `versionCode = 100 + run_number`.
- `app/build.gradle.kts` — `signingConfigs.release` از env یا `keystore.properties`؛ `VERSION_NAME`/`VERSION_CODE` از env.
- `README.md` — راهنمای Secretها و انتشار.

## Secretهای مخزن (ست شده)
`ANDROID_KEYSTORE_BASE64`، `ANDROID_KEYSTORE_PASSWORD`، `ANDROID_KEY_ALIAS`، `ANDROID_KEY_PASSWORD`.
keystore و رمزش فقط در `~/.android-keystores/` روی مک کاربر است (بیرون از git) — باید پشتیبان داشته باشد.

## نکته‌ها
- مخزن: `github.com/javiddeveloper/carrear-analyzer`.
- `v1.0.0` یک بار حذف و روی کامیت `6befdb3` دوباره ساخته شد.
- هشدار GitHub: actionهای v4 (`setup-java`، `checkout`، ...) قدیمی‌اند؛ هنوز بیلد را خراب نمی‌کنند.
