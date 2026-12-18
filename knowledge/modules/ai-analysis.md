---
updated: 2026-12-19
tags: [gf]
---
# ai-analysis

## هدف
تحلیل تطابق رزومه با آگهی و تجربهٔ کارکنان با یک سرویس سازگار با OpenAI (پیش‌فرض GapGPT)، و تب «تحلیل‌ها».

## فایل‌ها
- `data/ai/AiClient.kt` — `chatJson` با استریم SSE (timeout فقط بین تکه‌ها، سقف کل ۱۰ دقیقه)، `received` (شمار نویسه برای نمایش پیشرفت)، خاموش کردن thinking با fallback روی HTTP 400؛ `refreshBalance()` از `/dashboard/billing/subscription` و `/usage` (سبک one-api/new-api).
- `data/ai/AiSettings.kt`، `SecretBox.kt` — آدرس، مدل (`gpt-4o-mini`)، کلید رمزنگاری‌شده با Keystore، رضایت ارسال.
- `data/analysis/AnalysisPayload.kt` — بستهٔ کوچک برای کم کردن هزینه: پروفایل کوتاه‌شده، متن آگهی بریده، تجربه‌های مرتبط با نقش هدف اول؛ `Built.sent` تجربه‌های فرستاده‌شده را به `ReviewRef` تبدیل می‌کند.
- `data/analysis/AnalysisRepository.kt` — `analyze` (ذخیره در `AnalysisStore` با `reviews`) و `reviewResume` (فقط تحلیل‌های امتیاز ≥ ۳۵، حداقل ۲).
- `data/model/JobAnalysis.kt` — `JobAnalysis` (`score`، `breakdown`، `company.sentiment`)، `SavedAnalysis`، `ReviewRef`؛ `companyScore` و `overallScore` (extension).
- `ui/analysis/AnalysisScreens.kt` — `AnalysesScreen` (کارت: لوگو، `PartsLegend`، `SegmentRing`) و گزارش (`Panel`ها، «تجربه‌هایی که خوانده شد» با لینک).
- `ui/analysis/Charts.kt` — `Donut`، `ScoreRing`، `SegmentRing`، `DonutWithLegend`، `ChartColors`، `PartColors`.
- `ui/ai/AiSettingsScreen.kt` — تنظیمات و `BalanceCard`.

## وابستگی‌ها
[[modules/resume]]، [[modules/reviews]]، [[modules/job-sites]]

## نکته‌ها
- `score` = فقط تطابق رزومه (پیشنهاد بهبود رزومه از آن استفاده می‌کند). `overallScore` = تطابق + اعتبار شرکت، ۳۰٪ با ۳+ تجربه، ۱۵٪ با کمتر، بدون تجربه بی‌اثر. محاسبه محلی است و هزینه ندارد.
- کلید GapGPT کاربر سقف ندارد؛ `hard_limit_usd` عدد بزرگ برمی‌گرداند (`unlimited`) و فقط مصرف کلید قابل نمایش است. موجودی کیف پول فقط در پنل حساب است.
- deepseek روی GapGPT خیلی کند بود و فقط `reasoning` استریم می‌کرد؛ برای همین `gpt-4o-mini`.
- کلید یا توکن هرگز لاگ نشود؛ لاگ موجودی فقط عدد است.

## تغییرات 2026-12-12
- `data/analysis/AnalysisRunner.kt`: اجرای مشترک تحلیل (`run`, `readReviews`) و صف گروهی (`batch`, `enqueue`, `cancelBatch`).
- گزارش به‌صورت تب (`ReportTabs`, `ReportTab`)؛ `BatchCard` بالای تب تحلیل‌ها؛ `JobAnalysisRoute(rerun)`.

## تغییرات 2026-12-14
- `data/analysis/AnalysisText.kt` — گزارش به متن ساده: `of` (کل) و `part(Part)` برای هر زبانه (خلاصه، نیازمندی‌ها، قوت و کمبود، شرکت، تجربه‌ها، مصاحبه)؛ بخش خالی حذف می‌شود.
- صفحهٔ گزارش: دکمهٔ کپی، «⋮ ← حذف تحلیل»، «اشتراک «…»» بالای هر زبانه (share sheet). فهرست تحلیل‌ها: نگه داشتن انگشت ← کپی / حذف. حذف با `AnalysisStore.remove`.
- پرامپت‌ها پایگاه دانش کاربر را دارند؛ نگاه کنید به [knowledge-base](knowledge-base.md).

## تغییرات 2026-12-19
- ادغام `LinkedInSnapshot` (آمار شرکت + سابقه/ماندگاری هم‌گروهی‌ها + کامنت‌ها) و `salaryBenchmark` (جاب‌ویژن/دستی) در پرامپت اصلی `AnalysisRepository` (`maxTokens = 3_400`).
- افزودن `JobAnalysis.salaryRange` و `JobAnalysis.linkedInReport`؛ تب جدید `ReportTab.LinkedIn` («لینکدین») و `AnalysisText.Part.LinkedIn`.
- انتقال کارت «حقوق پیشنهادی شما» (`SalaryPanel.kt`) به بالای خلاصهٔ تحلیل با باتم‌شیت انتخاب پوزیشن جاب‌ویژن یا ورود دستی.
