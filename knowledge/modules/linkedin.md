---
updated: 2026-12-19
tags: [gf]
---
# linkedin

## هدف
جستجوی آگهی و پست‌های استخدام لینکدین، مشاهدهٔ شرکت/افراد/پروفایل/کامنت‌ها با ترجمهٔ فارسی، وارد کردن رزومه از لینکدین، تولید یادداشت اتصال AI، و تحلیل یکپارچهٔ تیم لینکدین در تحلیل اصلی آگهی.

## فایل‌ها
- `data/adapter/sources/LinkedInAdapter.kt` — جستجوی عمومی آگهی (`DirectSiteAdapter`) + پست‌های استخدام لاگین‌شده (`InteractiveSiteAdapter`).
- `data/filters/SiteFilters.kt` — فیلترهای اختصاصی سایت (مکان، دورکاری، زمان انتشار، سطح تجربه، نوع همکاری، آگهی/پست).
- `data/linkedin/LinkedInSession.kt` — خواندن صفحات لاگین‌شدهٔ لینکدین با WebView دسکتاپ (`DESKTOP_UA` ۱۲۸۰×۹۰۰): شرکت (`findFor`, `cachedFor`, `insights`)، افراد (`searchPeople`, `findPersonAt`)، پروفایل (`profile`)، کامنت‌ها (`comments` با باز کردن `… more`).
- `data/linkedin/LinkedInTeamAnalyzer.kt` — جمع‌آوری `LinkedInSnapshot` (آمار شرکت + سابقه و ماندگاری هم‌گروهی‌ها با `Career` + کامنت‌ها) برای ادغام در تحلیل اصلی AI و مدل `LinkedInTeamReport`.
- `data/linkedin/ConnectNote.kt` و `LinkedInResume.kt` — تولید یادداشت ۲۰۰/۳۰۰ کاراکتری اتصال با AI و تبدیل پروفایل لینکدین به رزومه.
- `data/translate/Translator.kt` — ترجمهٔ کش‌شده انگلیسی↔فارسی با Google Translate.
- `ui/linkedin/LinkedInCompanyTab.kt` — تب لینکدین شرکت (با `LinkedInTabMemory` برای حفظ استیت و اسکرول هنگام Back) و `RecentHiresAdCard` قابل کلیک (در تب اول آگهی هم نمایش داده می‌شود).
- `ui/linkedin/LinkedInPersonScreen.kt` — پروفایل فرد، تایم‌لاین (`ExperienceTimeline.kt`)، کامنت‌ها با `ExpandablePostQuote` و یادداشت اتصال.
- `ui/linkedin/LinkedInAnalysisTab.kt` — `LinkedInReportTabContent` برای تب «لینکدین» در گزارش تحلیل کلی.

## نکته‌ها
- در `PEOPLE_SCRIPT` و `PROFILE_SCRIPT` برای جلوگیری از نمایش عکس ارتباط مشترک (`connectionOf`/`facetConnectionOf`) به‌جای فرد بدون عکس، فقط `<img>` داخل لینک `/in/...` خود فرد یا `alt` هم‌نام پذیرفته می‌شود و `profile()` روی عکس لیست fallback نمی‌کند.
- `LinkedInSession.cachedFor` + `LinkedInTabMemory` تضمین می‌کنند که هنگام برگشت از `LinkedInPersonScreen` به تب لینکدین آگهی، اسکرول ریست نشود.
