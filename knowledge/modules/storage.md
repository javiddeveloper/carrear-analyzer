---
updated: 2026-12-12
tags: [gf]
---
# storage

## هدف
نگه‌داری داده روی دستگاه: کش همه‌چیز، تاریخچه، سایت‌های وصل‌شده و آگهی‌های دیده‌شده.

## فایل‌ها
- `data/cache/CacheDatabase.kt` — Room، جدول `cache(cache_key, json, saved_at)`، نسخهٔ ۱.
- `data/cache/JsonCache.kt` — `Loaded.Cached`/`Loaded.Fresh`؛ `cachedThenFresh(key, serializer, fetch)`.
- `data/SearchHistoryStore.kt` — prefs `search_history`، حداکثر ۱۲ جستجو، جدیدترین اول؛ `add`، `clear`.
- `data/AccountStore.kt` — prefs `accounts`، کلید `connected_sites` (همهٔ سایت‌های وصل، فقط تأیید کاربر) و `guest_sites` (زیرمجموعهٔ وصل‌شده‌ها در حالت مهمان)؛ `connect(siteId, asGuest)`، `disconnect`.
- `data/watch/WatchStore.kt` — prefs `watch`: `watched` (جستجوهای تحت نظر)، `seen` (آی‌دی‌های دیده‌شده به ازای `siteId|query`، حداکثر ۳۰۰)، `unopened` (`siteId:jobId` برای برچسب «جدید»). `diffAndRemember` بار اول فقط ثبت می‌کند و خالی برمی‌گرداند؛ `seed` نتایج فعلی را دیده‌شده می‌کند.

## وابستگی‌ها
استفاده در [[modules/job-sites]]، [[modules/reviews]]، [[modules/alerts]]، [[modules/ui-search]]

## تغییرات 2026-12-12
- `data/shelf/JobShelf.kt` (prefs "shelf"): نشان‌شده، پنهان، فیلتر، انتخاب‌های ماندگار و تم.
- `AccountStore.tracking` (کلید `tracking_sites`).
