---
updated: 2026-12-11
tags: [gf]
---
# resume

## هدف
رزومهٔ کاربر (PDF خوانده‌شده روی گوشی)، پروفایل ساخته‌شده با AI، موقعیت هدف و پیشنهاد بهبود رزومه.

## فایل‌ها
- `data/model/Resume.kt` — `StoredResume` (متن، پروفایل، `review`)، `ResumeReview` (امتیاز، بخش‌ها، `Rewrite(original, improved, improvedFa, why)`، `Gap`، نکته‌ها).
- `data/resume/ResumeStore.kt` — `filesDir/resume.json`؛ `setReview`.
- `ui/resume/ResumeScreen.kt` — بارگذاری PDF، ساخت پروفایل، کارت «پیشنهاد بهبود».
- `ui/resume/ResumeReviewScreen.kt`، `ResumeReviewViewModel.kt` — اجرای خودکار اگر بررسی نباشد؛ حلقهٔ امتیاز، نوار بخش‌ها، کمبودهای تکراری، بازنویسی‌ها با کپی (`Quote`)؛ «کپی فارسی» فقط وقتی متن پیشنهادی فارسی نیست.

## وابستگی‌ها
[[modules/ai-analysis]]

## نکته‌ها
- بازنویسی باید به زبان متن اصلی باشد؛ `improvedFa` ترجمهٔ فارسی است.
- فقط برای نقش هدف قضاوت می‌کند؛ تحلیل‌های کم‌امتیاز (مثلاً یک آگهی بک‌اند ۱۰٪) حساب نمی‌شوند.
