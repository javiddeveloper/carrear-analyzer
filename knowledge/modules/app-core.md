---
updated: 2026-12-14
tags: [gf]
---
# app-core

## هدف
راه‌اندازی اپ، DI دستی، Activity اصلی و ناوبری.

## فایل‌ها
- `app/src/main/java/com/careear/analyzer/CareearApp.kt` — `Application`؛ `AppContainer` (همهٔ وابستگی‌ها: `JsonCache`، `WebPageLoader`، `JobRepository` با لیست Adapterها، `ReviewRepository`، `AccountStore`، `SearchHistoryStore`، `WatchStore`، `openQuery`)؛ `ImageLoader` Coil با کوکی/UA WebView و `respectCacheHeaders(false)`؛ ساخت کانال اعلان و `JobAlerts.sync`.
- `app/src/main/java/com/careear/analyzer/MainActivity.kt` — `singleTop`؛ `handleIntent` اکسترای `open_query` اعلان را به `container.openQuery` می‌دهد؛ NavHost.
- `app/src/main/java/com/careear/analyzer/ui/Routes.kt` — `SearchRoute`، `ApplicationsRoute`، `AnalysisRoute`، `ProfileRoute`، `JobDetailRoute(jobJson)`، `ResumeReviewRoute`، `AiSettingsRoute` و …
- `MainActivity.kt` — `TABS` نوار پایین: جستجو، درخواست‌ها، تحلیل‌ها، پروفایل؛ `openApplications` (از اعلان وضعیت) و `openJob`.
- `AppContainer` — `applicationStore`، `applications`، `aiClient`، `analysisRepository`، `resumeStore`؛ یک `WebPageLoader` مشترک برای جستجو و درخواست‌ها؛ `syncAlerts()` کار پس‌زمینه را با جستجوی تحت نظر یا سایت وصل با حساب روشن نگه می‌دارد؛ در debug، `WebView.setWebContentsDebuggingEnabled(true)`.
- `app/src/main/java/com/careear/analyzer/ui/AppViewModels.kt` — Factory ویومدل‌ها.
- `app/src/main/java/com/careear/analyzer/ui/CustomTabs.kt` — باز کردن لینک در Custom Tab.
- `app/src/main/AndroidManifest.xml` — `INTERNET`، `POST_NOTIFICATIONS`.

## وابستگی‌ها
[[modules/job-sites]]، [[modules/reviews]]، [[modules/storage]]، [[modules/alerts]]، [[modules/ui-search]]، [[modules/ui-detail]]

## نکته‌ها
- `container.setWatched(q, on)` علاوه بر ذخیره، کار WorkManager را روشن/خاموش می‌کند.
- **امولاتور پر**: اگر نصب خطای `INSUFFICIENT_STORAGE` داد، با تأیید کاربر حد را موقتاً پایین بیاور و بعد برگردان:
  `adb shell settings put global sys_storage_threshold_percentage 1` و
  `adb shell settings put global sys_storage_threshold_max_bytes 52428800`، نصب، سپس
  `adb shell settings delete global sys_storage_threshold_percentage` و `... sys_storage_threshold_max_bytes`.
- `adb bugreport` اجرا نشود: zip ده‌مگابایتی در ریشهٔ پروژه می‌سازد.
- اجرای اول بعد از نصب روی امولاتور پر ممکن است ANR «failed to complete startup» بدهد (کندی امولاتور، نه کد).
- `am kill` پروسه را نمی‌کشد؛ برای تست حالت kill از `adb shell run-as com.careear.analyzer kill <pid>` استفاده کن.

## تغییرات 2026-12-14
- `MainActivity` فقط عمودی (`android:screenOrientation="portrait"`).
- `AppContainer`: `sendLog`، `recordSend(job, kind, …)`؛ `applications` با `onNew` برای ثبت درخواست‌های تازه.
- versionCode دستی برای نصب محلی: این شاخه ۱۶۰+ (۱۶۵ آخرین)؛ جلسهٔ دیگر بازهٔ خودش را دارد.
