---
updated: 2026-12-19
tags: [gf]
---
# ui-search

## هدف
صفحهٔ اصلی: جستجو، جستجوهای اخیر، یک تب برای هر سایت وصل‌شده، زنگولهٔ تحت نظر.

## فایل‌ها
- `ui/search/SearchViewModel.kt` — `SearchUiState` (`recent`، `watching`، `unopened`، تب‌ها با `SiteResults(pages, loading, loadingPage, error)`)؛ `searchFor`، `search`، `refresh(siteId)`، `loadMore`، `retry`، `cancel`، `setWatching` (اول نتایج فعلی را seed می‌کند)، `onJobOpened`؛ آخرین جستجو را هنگام شروع برمی‌گرداند و `openQuery` اعلان را دنبال می‌کند.
- `ui/search/SearchScreen.kt` — TopAppBar (زنگوله با درخواست `POST_NOTIFICATIONS` و snackbar، رفرش، پروفایل)؛ فیلد جستجو؛ `RecentSearches` (FilterChip)؛ تب‌ها با Badge تعداد؛ `SiteTabContent` با PullToRefreshBox؛ `JobCard` با برچسب «جدید» برای آگهی‌های باز نشده.

## وابستگی‌ها
[[modules/job-sites]]، [[modules/storage]]، [[modules/alerts]]، [[modules/ui-common]]

## تغییرات 2026-12-12
- چیپ‌های «فیلتر» و مرتب‌سازی (`ListControls`) و چیپ حذف هر فیلتر زیر تب‌ها؛ تب‌ها و چیپ‌ها با `rememberCollapsingHeader` جمع می‌شوند.
- `JobFilter` از `JobShelf`؛ `FilterSheet` با `skipPartiallyExpanded = true`.
- نشانک (`SaveToggle`)، کشیدن کارت = پنهان + «برگردان»، انتخاب با نگه داشتن و `SelectionBar` → `AnalysisRunner.enqueue`.
- `SavedJobsScreen` (مسیر `SavedJobsRoute`، از پروفایل).

## به‌روزرسانی 2026-12-19
- `ALL_SITES` (id "all") تب اول است. `allTab` آگهی‌ها را یک‌درمیان می‌چیند و `sitesOf(id)` آن را به همهٔ منابع شغلی باز می‌کند (برای search، refresh، loadMore، retry و cancel).
- در تب «همه»، `JobCard(showSource)` نام سایت را با رنگ خودش نشان می‌دهد. پوشش بررسی امنیتی فقط برای تب انتخاب‌شده است؛ در «همه» یک InfoBanner با دکمهٔ «انجام بررسی» می‌آید.
- `StartChecklist.kt`: کارت سه گام (رزومه، AI، ورود به سایت) داخل سرتیتر جمع‌شونده. با کامل شدن گام‌ها یا `start.checklist.dismissed` پنهان می‌شود.
- زنگوله به FilterChip «اطلاع‌رسانی آگهی جدید» در `ListControls` تبدیل شد.
- صفحه‌های Saved، Recent و Hidden پارامتر `embedded` دارند و داخل تب «آگهی‌ها» نمایش داده می‌شوند.
