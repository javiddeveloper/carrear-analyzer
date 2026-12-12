---
updated: 2026-12-12 18:40
tags: [gf, current]
---
# Current state

## Goal
اپ «کاریابی»: جستجوی آگهی در پنج سایت، تجربهٔ کارکنان، تحلیل آگهی و رزومه با هوش مصنوعی (GapGPT)
و پیگیری وضعیت رزومه‌ها با اعلان. الان: راه انداختن پیگیری واقعی درخواست‌ها با ورود داخل اپ.

## Status
- بازطراحی کامل (Vazirmatn، RTL/LTR، تب‌های جمع‌شونده، MetaPill، حرکت دور دکمه‌ها) انجام و پوش شده؛ تگ `v2.1.0`.
- جستجو: چیپ فیلتر و مرتب‌سازی، نشانک، پنهان کردن با کشیدن، انتخاب چندتایی و تحلیل گروهی (`AnalysisRunner`).
- جزئیات: تب‌های آگهی، دربارهٔ شرکت، تحلیل (اگر هست)، تجربه‌ها؛ «تحلیل مجدد».
- پروفایل: تم دستی، آگهی‌های نشان‌شده، حساب‌ها با برچسب واقعی پیگیری.
- پیگیری: `TrackingLoginDialog` آماده و روی امولاتور باز شد؛ کاربر هنوز در آن وارد نشده، پس خواندن واقعی تست نشده.
- release محلی ۱۰۷ ساخته شد ولی گوشی وصل نبود؛ تغییر ورود داخل اپ در ۱۰۷ نیست.

## Next steps
1. کاربر در «اتصال برای پیگیری» جابینجا و جاب‌ویژن وارد شود (ایمیل و رمز، نه گوگل)؛ لاگ `Applications:` را ببین.
2. گوشی را وصل کن و release ۱۰۸ (یا APK `v2.1.0` از GitHub Release) نصب کن.
3. نتیجهٔ اجرای Release `v2.1.0` روی GitHub را بررسی کن.
4. نظر کاربر دربارهٔ ایده‌های AI: میانگین حقوق نقش، «بهترین تطابق امروز».

## Open issues
- تحلیل گروهی واقعی هنوز اجرا نشده (توکن مصرف می‌کند).
- اطلاعات شرکت برای ای‌استخدام، کاربوم و ایران‌تلنت بررسی نشده.
- امولاتور Pixel_6a تقریباً پر است؛ نصب با تغییر موقت `sys_storage_threshold_*` (راه در [app-core](../knowledge/modules/app-core.md)).
- جابینجا گاهی بررسی امنیتی Arvan می‌خواهد؛ فقط کاربر رد می‌کند.
- مسیر JDK مخصوص macOS؛ keystore فقط در `~/.android-keystores/` و پشتیبان می‌خواهد.

## Key files
- `app/src/main/java/com/careear/analyzer/ui/profile/TrackingLogin.kt` — ورود داخل اپ برای پیگیری
- `app/src/main/java/com/careear/analyzer/data/AccountStore.kt` — `tracking`
- `app/src/main/java/com/careear/analyzer/data/applications/ApplicationRepository.kt` — خواندن و ثبت وضعیت پیگیری
- `app/src/main/java/com/careear/analyzer/ui/search/SearchScreen.kt` — چیپ‌ها، نشانک، انتخاب، `SavedJobsScreen`
- `app/src/main/java/com/careear/analyzer/data/shelf/JobShelf.kt` — نشان‌شده، پنهان، فیلتر، انتخاب‌ها، تم

## Recent sessions
- [[sessions/2026-12-12-1840]] — بازطراحی، فیلتر/نشانک، تحلیل گروهی، تم دستی، ورود داخل اپ برای پیگیری
- [[sessions/2026-12-11-2006]] — تحلیل AI، بهبود رزومه، تب درخواست‌ها، اصلاح تجربه‌ها
- [[sessions/2026-12-11-1255]] — ساخت پایگاه دانش

See [the project map](../knowledge/INDEX.md).
