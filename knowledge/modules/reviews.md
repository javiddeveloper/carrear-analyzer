---
updated: 2026-12-11
tags: [gf]
---
# reviews

## هدف
تجربهٔ کارکنان/متقاضیان یک شرکت از دو سایت، جدا از سایت‌های آگهی.

## فایل‌ها
- `data/model/CompanyReviews.kt` — `ReviewSource`، `CompanyReviews` (امتیاز، تعداد، لینک صفحهٔ شرکت، لیست `Review`).
- `data/reviews/CompanyReviewAdapter.kt` — اینترفیس `reviewsFor(companyName): CompanyReviews?`.
- `data/reviews/ReviewRepository.kt` — کش با کلید `reviews:{source}:{نام نرمال‌شده}`.
- `data/reviews/HttpClient.kt` — GET ساده با OkHttp.
- `data/reviews/tajrobewiki/` — جستجوی شرکت؛ متن کامل نظرهایی که با «…» بریده شده‌اند از صفحهٔ هر نظر (`p.dsk-read-body`) با Semaphore(4) گرفته می‌شود.
- `data/reviews/tajrobegithub/` — تاریخ از `data-date` (ثانیهٔ epoch) با `PersianText.formatJalali` ساخته می‌شود (متن `<time>` را JS صفحه پر می‌کند).

## وابستگی‌ها
[[modules/storage]]، [[modules/util]]؛ استفاده در [[modules/ui-detail]]

## نکته‌ها
- تطبیق شرکت با `PersianText.companyNameCandidates` (حذف «شرکت»، بخش انگلیسی، و ...)؛ تطابق اشتباه ممکن است.
