---
updated: 2026-12-11
tags: [gf]
---
# معماری

## لایه‌ها
UI (Compose) → ViewModel (`StateFlow`) → Repository → Adapter → منبع (WebView یا HTTP) و کش Room.

- **UI**: دو صفحه (`SearchRoute`، `JobDetailRoute(jobJson)`) — [[modules/ui-search]]، [[modules/ui-detail]]
- **ViewModel‌ها** با `AppViewModels.Factory` از `AppContainer` ساخته می‌شوند — [[modules/app-core]]
- **Repository**: `JobRepository` (آگهی‌ها)، `ReviewRepository` (تجربه‌ها)
- **Adapter pattern**: هر سایت یک کلاس که صفحهٔ خودش را به مدل مشترک
  (`JobPage`/`JobPosting`/`JobDetail` یا `CompanyReviews`) تبدیل می‌کند. سایت جدید = Adapter جدید
  + ثبت در `AppContainer`. — [[modules/job-sites]]، [[modules/reviews]]

## جریان داده
1. جستجو: `SearchViewModel` برای هر سایت وصل‌شده `JobRepository.search(siteId, q, page)` را صدا می‌زند.
2. `JsonCache.cachedThenFresh` اول نسخهٔ کش (`Loaded.Cached`) و بعد نسخهٔ تازه (`Loaded.Fresh`) را emit می‌کند.
3. نسخهٔ تازه: `WebPageLoader` صفحهٔ سایت را در یک WebView خارج از صفحه باز می‌کند، اسکریپت JS
   Adapter را اجرا می‌کند و JSON خام (`{challenge, pending, hasNext, items}`) برمی‌گرداند؛ Adapter آن
   را به DTO و بعد مدل دامنه تبدیل می‌کند.
4. اگر سایت بررسی امنیتی (Arvan/ArCaptcha) نشان دهد، `challenge=true` می‌شود و `VerificationOverlay`
   همان WebView را به کاربر نشان می‌دهد تا **خودش** حلش کند؛ بعد استخراج ادامه پیدا می‌کند.
5. تجربه‌ها با OkHttp + Jsoup خوانده می‌شوند (صفحه‌های استاتیک) و بر اساس نام نرمال‌شدهٔ شرکت کش می‌شوند.

## سرویس‌های بیرونی
- jobinja.ir، jobvision.ir، e-estekhdam.com، irantalent.com — از طریق WebView (کوکی WebView برای لوگوها هم به Coil داده می‌شود)
- tajrobewiki.com، tajrobe.github.io — HTTP مستقیم
- ورود کاربر: Chrome Custom Tab؛ اپ کوکی Chrome را نمی‌بیند، پس «وصل بودن» فقط تأیید خود کاربر است (`AccountStore`)؛ حالت مهمان بدون ورود هم تب می‌سازد

## تصمیم‌های مهم
- WebView به‌جای API چون سایت‌ها SPA هستند یا API عمومی ندارند؛ برای هر سایت یک WebView و یک Mutex.
- حالت پس‌زمینه (`interactive = false`): اگر بررسی امنیتی لازم باشد، `ChallengeRequiredException` و آن سایت رد می‌شود.
- **هیچ‌وقت CAPTCHA حل یا دور زده نمی‌شود**؛ کاربر خودش حل می‌کند.
- تم ثابت (بدون dynamic color)، آبی حرفه‌ای + سبز موفقیت، طبق ui-ux-pro-max؛ UI اجباراً RTL.
- اعلان‌ها: WorkManager دوره‌ای ۲۰ دقیقه‌ای (حداقل مجاز ۱۵ دقیقه) — [[modules/alerts]]
