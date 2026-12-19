---
updated: 2026-12-19
tags: [gf]
---
# util

## هدف
ابزار متن فارسی و تاریخ.

## فایل‌ها
- `data/util/PersianText.kt` — `toLatinDigits`، `toPersianDigits`، `parseJalaliText`، `jalaliToEpochMillis`، `jalaliToGregorian`، `gregorianToJalali` (الگوریتم jalaali-js)، `formatJalali(epochMillis)` (به وقت تهران، مثل «۸ آذر ۱۴۰۵»)، `normalizeName`، `companyNameCandidates`.
- `app/src/test/java/com/careear/analyzer/data/util/PersianTextTest.kt` — ۵ تست واحد (همه پاس).

## وابستگی‌ها
استفاده در [[modules/reviews]] و [[modules/job-sites]]

## به‌روزرسانی 2026-12-19
- `TitleRelevance.matches(title, query)`: همهٔ کلمه‌ها باید در عنوان باشند. معادل‌های فارسی و انگلیسی در `ALIASES` تعریف شده‌اند. `JAVA_RE` جاوااسکریپت را رد می‌کند. کلمه‌های لاتین تا سه حرف فقط به‌صورت کلمهٔ کامل شمرده می‌شوند. تست: `TitleRelevanceTest`.
