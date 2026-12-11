---
updated: 2026-12-11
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
