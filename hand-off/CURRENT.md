---
updated: 2026-12-19 01:50
tags: [gf, current]
---
# Current state

## Goal
اپ «کاریابی»: جستجوی آگهی در سایت‌های ایرانی، تلگرام و لینکدین؛ تحلیل یکپارچهٔ آگهی، رزومه، تجربه‌ها و تیم لینکدین با هوش مصنوعی؛ مرجع حقوق سال جاری؛ پیشنهاد فریلنسری و پیگیری درخواست‌ها.

## Status
- **لینکدین:** منبع جستجو (آگهی + پست استخدام)، فیلتر اختصاصی، صفحهٔ شرکت و افراد، پروفایل کامل با تایم‌لاین و پیام کانکت AI، ترجمهٔ فارسی، وارد کردن رزومه از لینکدین، کامنت‌ها با متن پست بازشونده (Expandable)، افراد تازه‌استخدام‌شدهٔ قابل کلیک در تب اول آگهی، رفع باگ عکس ارتباط مشترک و حفظ کامل استیت/اسکرول هنگام Back.
- **تحلیل کلی AI:** ادغام کامل اسنپ‌شات لینکدین (رشد، افراد تازه‌استخدام‌شده، سابقه و ماندگاری هم‌گروهی‌ها، روحیات از روی کامنت‌ها و سطح حرفه‌ای بودن تیم) در تحلیل اصلی + تب جدید **«لینکدین»** در گزارش تحلیل.
- **حقوق پیشنهادی:** انتقال کارت به بالای خلاصهٔ تحلیل، نمایش عدد واقعی، سینک زندهٔ حقوق سال جاری از جاب‌ویژن (`JobPost/List` + لیست رسمی پوزیشن‌ها) و باتم‌شیت انتخاب پوزیشن (Android، Java و...) یا ورود دستی بازه.
- **UI و تست:** یکسان‌سازی `Space` و `AppTextField` در کل اپ؛ ۱۷۲ تست واحد سبز؛ نسخهٔ دیباگ روی گوشی (`SM_S711B`) تست شده. تگ جدید: `v2.3.0`.

## Next steps
1. کارلنسر: پیام‌های اعلان سایت (کاربر واردشده) را آگهی حساب نکند — «پلن خود را ارتقا دهید».
2. تست واقعی تحلیل یک آگهی (با لینکدین لاگین‌شده) و بررسی کیفیت تب «لینکدین» و عدد حقوق پیشنهادی.
3. کاربوم / ای‌استخدام: آستانهٔ «صفحهٔ بعد» (۲۰) با اندازهٔ واقعی صفحه چک شود.

## Open issues
- جابینجا گاهی بررسی امنیتی (Arvan / reCAPTCHA) می‌خواهد؛ فقط کاربر رد می‌کند.
- versionCode دستی در بیلدهای لوکال release ممکن است بالاتر از CI باشد (بیلد فعلی روی گوشی debug با `versionCode=1` است).
- مسیر JDK مخصوص macOS (`Android Studio.app/Contents/jbr/Contents/Home`)؛ keystore فقط در `~/.android-keystores/` و پشتیبان می‌خواهد.

## Key files
- `app/src/main/java/com/careear/analyzer/data/linkedin/` — `LinkedInSession`، `LinkedInTeamAnalyzer`، `ConnectNote`، `LinkedInResume`
- `app/src/main/java/com/careear/analyzer/data/salary/JobvisionSalary.kt` — کلاینت حقوق جاب‌ویژن و `SalaryBenchmarkStore`
- `app/src/main/java/com/careear/analyzer/ui/analysis/SalaryPanel.kt` — کارت حقوق پیشنهادی و باتم‌شیت انتخاب/دستی
- `app/src/main/java/com/careear/analyzer/ui/linkedin/` — `LinkedInCompanyTab`، `LinkedInPersonScreen`، `LinkedInAnalysisTab`
- `app/src/main/java/com/careear/analyzer/data/analysis/` — `AnalysisRepository`، `AnalysisRunner`، `AnalysisPayload`، `AnalysisText`

## Recent sessions
- [[sessions/2026-12-19-0150]] — لینکدین، تحلیل تیم/کامنت‌ها در تحلیل کلی، حقوق جاب‌ویژن + باتم‌شیت، افراد تازه‌استخدام‌شده و رفع باگ عکس/اسکرول
- [[sessions/2026-12-14-2208]] — رزومه‌ها و پایگاه دانش، دکمه‌های اعلان، تحلیل قابل حذف/اشتراک، «ارسال‌ها»، تلگرام و دیوار
- [[sessions/2026-12-12-1840]] — بازطراحی، فیلتر/نشانک، تحلیل گروهی، تم دستی، ورود داخل اپ برای پیگیری
- [[sessions/2026-12-11-2006]] — تحلیل AI، بهبود رزومه، تب درخواست‌ها، اصلاح تجربه‌ها
- [[sessions/2026-12-11-1255]] — ساخت پایگاه دانش

See [the project map](../knowledge/INDEX.md).
