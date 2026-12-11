---
updated: 2026-12-11 12:55
tags: [gf, current]
---
# Current state

## Goal
اپ جستجوی شغل «کاریابی»: آگهی‌های چهار سایت ایرانی در تب‌های جدا، تجربهٔ کارکنان شرکت کنار هر آگهی،
کش آفلاین و اعلان آگهی جدید در پس‌زمینه. الان: تأیید اینکه ای‌استخدام و ایران‌تلنت (تازه اضافه‌شده)
روی امولاتور درست کار می‌کنند.

## Status
- Knowledge base created.
- چهار سایت (جابینجا، جاب‌ویژن، ای‌استخدام، ایران‌تلنت) پیاده‌سازی و روی `main` پوش شده‌اند (`6befdb3`).
- Release `v1.0.0` با APK و AAB امضاشده روی GitHub منتشر شده؛ CI پاس است.
- اعلان پس‌زمینه در حالت kill روی امولاتور تست و تأیید شده.
- ای‌استخدام روی امولاتور تست شده؛ ایران‌تلنت فقط روی صفحهٔ واقعی سایت (اسکریپت‌ها) تست شده.
- نسخهٔ جدید روی امولاتور نصب و اجرا شد، ولی جابینجا برای «developer» CAPTCHA نشان داد و کار همان‌جا ماند.

## Next steps
1. کاربر CAPTCHA جابینجا را روی امولاتور کامل کند (حل CAPTCHA با Claude نیست).
2. تب‌های ای‌استخدام و ایران‌تلنت را روی امولاتور ببین (جستجوی «developer»؛ ایران‌تلنت برای «android» نتیجه ندارد) و صفحهٔ جزئیات هر دو را چک کن.
3. actionهای قدیمی در workflowها را به‌روز کن (`actions/setup-java@v5` و نسخه‌های Node 24).

## Open issues
- امولاتور Pixel_6a تقریباً پر است (~۳۲۰ MB آزاد)؛ نصب `INSUFFICIENT_STORAGE` می‌دهد. راه موقت (با تأیید کاربر) در [app-core](../knowledge/modules/app-core.md).
- مسیر JDK در دستورهای بیلد مخصوص macOS است (JBR داخل Android Studio).
- keystore release و رمزش فقط در `~/.android-keystores/` روی مک کاربر است؛ پشتیبان لازم دارد. رمز در گفتگوی قبلی نمایش داده شده؛ کاربر می‌تواند keystore تازه بخواهد.
- جستجوی ای‌استخدام گسترده است (آگهی‌های نامرتبط هم می‌آیند). کارت‌هایش تاریخ ندارند.
- TODO/FIXME در کد: ندارد.

## Key files
- `app/src/main/java/com/careear/analyzer/CareearApp.kt` — ثبت Adapterها و DI
- `app/src/main/java/com/careear/analyzer/data/adapter/irantalent/IranTalentAdapter.kt` — تازه، روی امولاتور تست نشده
- `app/src/main/java/com/careear/analyzer/data/adapter/eestekhdam/EEstekhdamAdapter.kt` — تازه
- `.github/workflows/release.yml` — انتشار با تگ

## Recent sessions
- [[sessions/2026-12-11-1255]] — ساخت پایگاه دانش

See [the project map](../knowledge/INDEX.md).
