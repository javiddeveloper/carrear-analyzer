---
updated: 2026-12-19
tags: [gf]
---
# ui-detail

## هدف
جزئیات آگهی و تجربهٔ کارکنان شرکت.

## فایل‌ها
- `ui/detail/JobDetailViewModel.kt` — جزئیات از `JobRepository.detail`؛ `ReviewsState` (`found`، `overallRating` وزن‌دار بر اساس تعداد، `totalCount`)؛ `refreshReviews()`.
- `ui/detail/JobDetailScreen.kt` — TopAppBar (برگشت، رفرش، اشتراک)؛ CTA پایین «مشاهده و ارسال رزومه در {سایت}»؛ هدر (لوگو، عنوان، شرکت، برچسب‌ها)؛ تب‌ها: `DetailTab` (FactsCard + بخش‌ها) و `ReviewsTab` (`RatingSummary`، `SourceRow`، فیلتر منبع، `ReviewCard` با «ادامهٔ متن» و دکمهٔ همیشگی «در سایت»؛ صفحهٔ شرکتِ بدون تجربه پیام و لینک صفحه دارد). همه با PullToRefreshBox.

## وابستگی‌ها
[[modules/job-sites]]، [[modules/reviews]]، [[modules/ui-common]]

## نکته‌ها
- آیکن‌های جهت‌دار از نسخهٔ `AutoMirrored` (RTL).

## تغییرات 2026-12-12
- `DetailPage`: آگهی، دربارهٔ شرکت (`AboutRow`)، تحلیل (اگر ذخیره شده؛ `ReportTabs`)، تجربه‌ها؛ تب انتخابی ماندگار.
- سربرگ جمع‌شونده مشترک، MetaPill سایت و زمان، نشانک در نوار بالا، «تحلیل مجدد» با تأیید.

## تغییرات 2026-12-14
- تب «ارسال‌ها» (`DetailPage.History`، `ui/detail/SendHistoryTab.kt`) فقط وقتی چیزی فرستاده شده: وضعیت سایت، مبلغ/روز/متن پیشنهاد، و رزومهٔ همان لحظه (عنوان، دسته، پروفایل، متن کامل).
- داده: `data/sent/SendLog.kt` (فایل `files/sent/sends.json`، حداکثر ۳۰۰، رزومه بدون review) و `SendHistory.of` که لاگ، درخواست سایت (`JobInsightsRepository.applicationsFor`) و `BidRecord` را یکی می‌کند. `AppContainer.recordSend` در `onSent` پیشنهاد و در `ApplicationRepository.onNew` صدا می‌شود.

## به‌روزرسانی 2026-12-19
- برای آگهی‌های استخدامی (نه فریلنس و دیوار)، تب‌ها سه گروه‌اند: «آگهی»، «شرکت» (چیپ‌های دربارهٔ شرکت، تجربهٔ کارکنان و لینکدین)، «رزومه و ارسال» (رزومهٔ مناسب و سابقهٔ ارسال)، و «تحلیل» اگر تحلیل وجود داشته باشد.
- نوار پایین: پیش از تحلیل، «تحلیل با رزومه» دکمهٔ اصلی است؛ پس از تحلیل، دکمهٔ سایت دکمهٔ اصلی می‌شود.
