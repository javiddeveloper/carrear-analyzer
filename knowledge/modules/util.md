---
updated: 2026-12-11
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
