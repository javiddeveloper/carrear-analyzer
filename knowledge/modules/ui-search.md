---
updated: 2026-12-12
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
