---
updated: 2026-12-19
tags: [gf]
---
# job-sites

## هدف
جستجو و خواندن آگهی از پنج سایت با الگوی Adapter و تبدیل به مدل مشترک.

## فایل‌ها
- `data/JobSite.kt` — `JobSite(id, name, host, loginUrl)` و `JobSites` (JOBINJA، JOBVISION، E_ESTEKHDAM، KARBOOM، IRANTALENT؛ ترتیب تب‌ها همین است).
- `data/model/JobPosting.kt` — `JobPosting`، `JobPage`، `JobDetail(Fact, Section)` (همه `@Serializable`).
- `data/adapter/JobSiteAdapter.kt` — اینترفیس `JobSiteAdapter` (`searchUrl`، `extractionScript`، `adapt`، `detailScript`، `adaptDetail`) و پایهٔ `DtoJobSiteAdapter<Dto>` (parse → toDomain؛ `adaptDetail` پیش‌فرض و fallback عنوان وقتی عنوان صفحه = نام شرکت).
- `data/adapter/jobinja/` — `?sort_by=published_at_desc`؛ تشخیص بررسی امنیتی Arvan.
- `data/adapter/jobvision/` — اپ Angular، `sort=0`، کارت‌های `<job-card>`؛ جزئیات از JSON-LD.
- `data/adapter/eestekhdam/` — Nuxt؛ `/jobs/استخدام-برای-{q}?sort=جدیدترین&page=n`، ۲۰ در صفحه؛ تا عنوان «جستجو برای …» نشده `pending`؛ کارت‌ها تاریخ ندارند (زمان انتشار فقط در جزئیات)؛ استان/شهر/محدوده در یک ردیف «محل کار».
- `data/adapter/karboom/` — Laravel سمت سرور؛ `/jobs?q={q}&page=n`، ۲۰ در صفحه؛ گزینهٔ مرتب‌سازی تاریخ ندارد (ترتیب مرتبط بودن)؛ WebView نسخهٔ موبایل می‌گیرد (عنوان جزئیات `h2.job-position-title`، کارت بدون `.company-name`) و اسکریپت‌ها هر دو نسخه را می‌خوانند؛ لوگو در `data-src` (lazy).
- `data/adapter/irantalent/` — Angular SSR؛ `/jobs/search?title={q}&sortBy=lived_at&page=n`، ~۳۰ در صفحه؛ آگهی‌های «ارتقا یافته» بالای صفحه با برچسب «ویژه»؛ لوگوی `.avif` به نسخهٔ اصلی تبدیل می‌شود؛ توضیحات بر اساس خط‌های «...:» بخش‌بندی می‌شود.
- `data/remote/WebPageLoader.kt` — یک WebView خارج از صفحه برای هر سایت، Mutex برای هر سایت، اجرای اسکریپت با تکرار تا وقتی `pending`؛ `extract(site, url, script, interactive)`؛ `ChallengeRequiredException` در حالت غیرتعاملی؛ `isOnSite` زیردامنه‌ها را هم قبول می‌کند.
- `data/JobRepository.kt` — `search()` (cachedThenFresh)، `fetchFirstPage()` (برای Worker، غیرتعاملی)، `detail()`، `isSupported`، `sitesNeedingVerification`.

## وابستگی‌ها
[[modules/storage]] (کش)، [[modules/ui-common]] (`VerificationOverlay`)

## نکته‌ها
- اسکریپت‌ها رشتهٔ خام Kotlin هستند؛ `\\` در Kotlin = `\` در JS. اسم متغیر JS را `location` نگذار (window.location را می‌پوشاند).
- برای ساخت Adapter جدید: ساختار صفحه را در مرورگر بررسی کن، اسکریپت را روی صفحهٔ واقعی تست کن، بعد در `AppContainer` ثبت کن.
- همیشه اسکریپت را در نمای موبایل مرورگر هم تست کن: سایت‌ها ممکن است به WebView HTML دیگری بدهند.
- ایران‌تلنت فعلاً برای «android» هیچ نتیجه‌ای ندارد (از خود سایت).
- جستجوی ای‌استخدام گسترده است و آگهی‌های نامرتبط هم می‌آورد.

## تغییرات 2026-12-12
- `CompanyAbout` در `JobDetail` و `withCompanyAbout()` (JSON-LD و لینک وب‌سایت)؛ جابینجا از `.c-companyHeader`، جاب‌ویژن از `#ng-state`.

## تغییرات 2026-12-14
- `JobSiteAdapter.extractionScript(page)` (پیش‌فرض همان `extractionScript`)؛ `JobRepository` صفحه را می‌دهد.
- دیوار: صفحه فقط ۱۰ آگهی می‌سازد؛ اسکریپت با `window.scrollTo` اسکرول می‌کند و کارت‌ها را در `window.__careearDivar` جمع می‌کند تا `PAGE_SIZE = 20` برای هر صفحه. API داخلی دیوار استفاده نمی‌شود.
- تلگرام: `TelegramAdapter.matches(text, query)` پاورقی کانال و عبارت‌های تماس (شماره، «شماره موبایل»، لینک، @) را حساب نمی‌کند؛ جستجوی خود تلگرام آن‌ها را هم می‌گرفت.
- آستانهٔ «صفحهٔ بعد»: پونیشا ۲۰ در صفحه، کارلنسر ۲۴، کوئرا ≥۱۰ درست‌اند؛ کاربوم و ای‌استخدام بررسی نشده.
- مشکل باز: کارلنسرِ واردشده پیام‌های اعلان خود سایت (لینک به `/projects/`) را هم به‌عنوان آگهی می‌خواند.

## به‌روزرسانی 2026-12-19
- **کوئرا:** `QueraAdapter` کارت‌های `article` را می‌خواند. شرکت اولین `p` بیرون از دکمه است؛ برچسب‌هایی مثل «نشان کردن» و «ارسال رزومه» حذف می‌شوند. لیست کوئرا دیگر تاریخ ندارد (`posted: ''`).
- **تلگرام:** `pickTitle(lines, query)` سرتیترهای `BANNER` (از جمله «زمان ارسال») را رد می‌کند و در پست‌های چندآگهی خطی را برمی‌دارد که کلمهٔ جستجو را دارد.
- **`JobRepository.relevant`:** برای سایت‌های `TitleRelevance.LOOSE_SEARCH` (jobvision)، نتایج search، `fetchFirstPage` و `cachedFirstPage` با عنوان فیلتر می‌شوند.
