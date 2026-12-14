---
updated: 2026-12-14
tags: [gf]
---
# alerts

## هدف
بررسی پس‌زمینهٔ جستجوهای تحت نظر هر ۲۰ دقیقه (حتی وقتی اپ kill شده) و اعلان آگهی جدید.

## فایل‌ها
- `work/JobAlerts.kt` — کار یکتای دوره‌ای `"new-jobs-check"` (۲۰ دقیقه، نیاز به شبکه، `KEEP`)؛ `sync(context, hasWatches)`؛ کانال `"new_jobs"`؛ `canNotify`؛ `notifyNewJobs` (InboxStyle تا ۶ خط، PendingIntent با `open_query`، شناسه = hashCode کوئری).
- `work/JobAlerts.kt` (`notifyNewJobs`): برای هر آگهی یک اعلان جدا (لوگو به‌عنوان largeIcon، عنوان، شرکت · زمان انتشار، سایت در subText، BigText با «نیازمندی‌ها: …»؛ لمس = جزئیات آگهی با `open_job`) زیر یک خلاصهٔ گروهی برای هر جستجو (فقط خلاصه صدا دارد)؛ حداکثر ۸ اعلان جدا.
- `work/NewJobsWorker.kt` — `CoroutineWorker`؛ برای هر جستجو و هر سایت وصل‌شده `fetchFirstPage` با timeout ۱۲۰ ثانیه، `diffAndRemember`، `addUnopened`، اعلان؛ همیشه `Result.success()`؛ لاگ با تگ `NewJobsWorker`.
- `work/NewJobsWorker.kt` (`checkApplications`) — در هر اجرا اول درخواست‌ها را بررسی می‌کند؛ [[modules/applications]].
- `res/drawable/ic_stat_job.xml` — آیکن اعلان.

## وابستگی‌ها
[[modules/job-sites]]، [[modules/storage]]، [[modules/app-core]]؛ دکمهٔ زنگوله در [[modules/ui-search]]

## نکته‌ها
- معیار «جدید»: شناسه در فهرست دیده‌شده‌ها نباشد **و** زمان انتشار کارت حداکثر ۲ روز باشد (`PersianText.postedAgeDays`، `MAX_AGE_DAYS`)؛ کارت بدون تاریخ (ای‌استخدام) فقط با شناسه سنجیده می‌شود. لازم برای کاربوم که بر اساس مرتبط بودن مرتب می‌کند.
- `enrich` جزئیات آگهی را در پس‌زمینه می‌خواند (کش هم می‌شود)؛ اگر کارت تاریخ نداشت، تاریخ صفحه دوباره با حد ۲ روز سنجیده می‌شود.
- تست سریع اعلان (فقط debug): `adb shell am broadcast -n com.careear.analyzer/.debug.TestAlertReceiver --es query developer` از نتایج کش‌شده اعلان می‌سازد.
- اجرای اول فقط آگهی‌ها را ثبت می‌کند.
- Force stop از تنظیمات، کار را تا باز شدن دوبارهٔ اپ متوقف می‌کند؛ Doze ممکن است اجرا را عقب بیندازد.
- سایتی که بررسی امنیتی بخواهد در پس‌زمینه رد می‌شود.
- اجرای دستی با `run -f` را WorkManager برای کار دوره‌ای قبل از موعد رد می‌کند («being executed before schedule»)؛ برای تست منتظر موعد بمانید.
- اجرای دستی: `adb shell cmd jobscheduler run -f -n androidx.work.systemjobscheduler com.careear.analyzer <jobId>` (آی‌دی از `dumpsys jobscheduler`).
- در تست ۲۰۲۶-۱۲-۱۱ در حالت kill سر موعد اجرا شد و اعلان «۳ آگهی جدید» آمد.

## تغییرات 2026-12-14
- `work/JobActionReceiver.kt` — دکمه‌های «پنهان کن» / «نشان کن» روی اعلان هر آگهی تازه (و «آگهی تازه از …» شرکت دنبال‌شده). `JobShelf.hide` / `JobShelf.save`، `WatchStore.markOpened`، بستن اعلان و خلاصهٔ گروه وقتی خالی شد. receiver در manifest با `exported=false`.
- اجرای دستی بررسی: `adb shell cmd jobscheduler run -f -n androidx.work.systemjobscheduler com.careear.analyzer <id>`؛ بعد از نصب تازه اول اپ را یک بار باز کنید.
