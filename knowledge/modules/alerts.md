---
updated: 2026-12-11
tags: [gf]
---
# alerts

## هدف
بررسی پس‌زمینهٔ جستجوهای تحت نظر هر ۲۰ دقیقه (حتی وقتی اپ kill شده) و اعلان آگهی جدید.

## فایل‌ها
- `work/JobAlerts.kt` — کار یکتای دوره‌ای `"new-jobs-check"` (۲۰ دقیقه، نیاز به شبکه، `KEEP`)؛ `sync(context, hasWatches)`؛ کانال `"new_jobs"`؛ `canNotify`؛ `notifyNewJobs` (InboxStyle تا ۶ خط، PendingIntent با `open_query`، شناسه = hashCode کوئری).
- `work/NewJobsWorker.kt` — `CoroutineWorker`؛ برای هر جستجو و هر سایت وصل‌شده `fetchFirstPage` با timeout ۱۲۰ ثانیه، `diffAndRemember`، `addUnopened`، اعلان؛ همیشه `Result.success()`؛ لاگ با تگ `NewJobsWorker`.
- `res/drawable/ic_stat_job.xml` — آیکن اعلان.

## وابستگی‌ها
[[modules/job-sites]]، [[modules/storage]]، [[modules/app-core]]؛ دکمهٔ زنگوله در [[modules/ui-search]]

## نکته‌ها
- معیار «جدید»: شناسه در فهرست دیده‌شده‌ها نباشد **و** زمان انتشار کارت حداکثر ۲ روز باشد (`PersianText.postedAgeDays`، `MAX_AGE_DAYS`)؛ کارت بدون تاریخ (ای‌استخدام) فقط با شناسه سنجیده می‌شود. لازم برای کاربوم که بر اساس مرتبط بودن مرتب می‌کند.
- اجرای اول فقط آگهی‌ها را ثبت می‌کند.
- Force stop از تنظیمات، کار را تا باز شدن دوبارهٔ اپ متوقف می‌کند؛ Doze ممکن است اجرا را عقب بیندازد.
- سایتی که بررسی امنیتی بخواهد در پس‌زمینه رد می‌شود.
- اجرای دستی با `run -f` را WorkManager برای کار دوره‌ای قبل از موعد رد می‌کند («being executed before schedule»)؛ برای تست منتظر موعد بمانید.
- اجرای دستی: `adb shell cmd jobscheduler run -f -n androidx.work.systemjobscheduler com.careear.analyzer <jobId>` (آی‌دی از `dumpsys jobscheduler`).
- در تست ۲۰۲۶-۱۲-۱۱ در حالت kill سر موعد اجرا شد و اعلان «۳ آگهی جدید» آمد.
