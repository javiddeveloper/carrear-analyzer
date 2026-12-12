---
updated: 2026-12-12
tags: [gf]
---
# applications

## هدف
پیگیری وضعیت رزومه‌های فرستاده‌شده در سایت‌ها، تب «درخواست‌ها» و اعلان تغییر وضعیت.

## فایل‌ها
- `data/applications/Application.kt` — `Stage` (ارسال‌شده، دیده‌شده، مصاحبه، استخدام، ردشده، بسته‌شده)، `TrackedApplication` (با `history`)، `toJob()` (شناسهٔ آگهی = بخش بعد از `/jobs/` در لینک)، `SiteResult`.
- `data/applications/ApplicationSources.kt` — اسکریپت‌هایی که داخل صفحهٔ خود سایت با `WebPageLoader.extract` اجرا می‌شوند:
  - جابینجا: `GET /api/v10/jobs/applied?page=N` با کوکی و `X-Requested-With`، ۳ صفحهٔ اول (۷۵ مورد)، `machine_status` → `Stage`.
  - جاب‌ویژن: `POST candidateapi.jobvision.ir/api/v1/Application/GetListOfApplications` با توکن `localStorage.CandidateClient_v2.authzData`؛ تا توکن تازه نیامده `pending: true, waiting: 'token'`.
- `data/applications/ApplicationStore.kt` — `filesDir/applications.json`؛ `merge` تغییرها را برمی‌گرداند؛ اولین همگام‌سازی هر سایت فقط خط مبناست.
- `data/applications/ApplicationRepository.kt` — `refresh(interactive)`، `problems` (نیاز به ورود یا خطا)، `signedIn()` (فقط سایت‌های وصل با حساب، نه مهمان).
- `ui/applications/ApplicationsScreen.kt`، `ApplicationsViewModel.kt` — بنر ورود، خلاصهٔ دونات، فیلتر وضعیت، کارت با چیپ رنگی سایت؛ لمس = جزئیات آگهی داخل اپ.
- `work/ApplicationAlerts.kt` — کانال `application_status` (اهمیت بالا)، متن‌هایی مثل «X رزومهٔ شما را دید»؛ لمس = تب درخواست‌ها (`open_applications`).

## وابستگی‌ها
[[modules/job-sites]] (`WebPageLoader`)، [[modules/alerts]] (همان worker و فاصله)، [[modules/ui-common]] (`SiteLoginDialog`)

## نکته‌ها
- در جابینجا fetch اول ریدایرکت می‌شود؛ فقط پاسخ غیر JSON یعنی خروج.
- کار پس‌زمینه وقتی روشن است که جستجوی تحت نظر **یا** سایت وصل‌شده با حساب باشد (`AppContainer.syncAlerts`).
- کاربوم، ای‌استخدام و ایران‌تلنت پشتیبانی نمی‌شوند.

## تغییرات 2026-12-12
- ورود کروم برای اپ خوانا نیست؛ `TrackingLoginDialog` (در `ui/profile/TrackingLogin.kt`) صفحهٔ ورود خود سایت را داخل اپ باز می‌کند و کوکی/localStorage مشترک WebView را پر می‌کند.
- `AccountStore.tracking`: سایت‌هایی که آخرین خواندن موفق بوده؛ `ApplicationRepository.refresh` با Ok روشن و با `NeedsLogin` خاموشش می‌کند.
- `ApplicationsViewModel.startTrackingLogin/finishTrackingLogin` (بعد از ورود، اتصال با حساب + refresh).
- `ApplicationStore(file)` + سازندهٔ Context؛ درخواست تازه‌ای که از قبل دیده شده اعلان می‌دهد (تست: `ApplicationStoreTest`).
