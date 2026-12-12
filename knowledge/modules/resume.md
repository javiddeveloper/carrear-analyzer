---
updated: 2026-12-13
tags: [gf]
---
# resume

## هدف
چند رزومهٔ کاربر (PDF یا متن چسبانده‌شده)، هر کدام با دستهٔ «استخدام» یا «فریلنسی»، پروفایل ساخته‌شده با AI،
و انتخاب خودکار رزومهٔ درست برای هر آگهی.

## فایل‌ها
- `data/profiles/ProfileCategory.kt` — `Employment`/`Freelance`؛ `forSite(siteId)`: سایت `SiteKind.Freelance` → فریلنسی.
- `data/model/Resume.kt` — `StoredResume` (+ `id`، `title`، `category`، `source` PDF/Text، `displayTitle`).
- `data/resume/ResumeStore.kt` — بدون Context؛ `filesDir/resume/library.json` (`items`، `primary` هر دسته، `overrides` آگهی→رزومه) و `<id>.pdf`.
  `pick(category, adKey)`: انتخاب دستی آگهی → اصلی دسته → تازه‌ترین دسته → دستهٔ دیگر با `exact=false`.
  مهاجرت: `resume.json` قدیمی → `r1` استخدام و اصلی؛ فایل قدیمی `resume.json.bak` می‌شود. فایل خراب → `library.broken-*.json`.
- `data/resume/ResumeImporter.kt` — خواندن PDF از Uri.
- `ui/resume/ResumeScreen.kt` — `ResumesScreen` (فهرست گروهی + «افزودن رزومه»)، `ResumeScreen(id)`، `ResumeTextScreen`.
- `ui/resume/ResumePicker.kt` — `ResumePickerChip(job)`: انتخاب دستی رزومه برای یک آگهی (تب رزومه، پیشنهاد فریلنس، تحلیل).

## وابستگی‌ها
[[modules/ai-analysis]] · [[modules/knowledge-base]]

## نکته‌ها
- `normalized()` بعد از هر ویرایش: هر دستهٔ دارای رزومه یک اصلی دارد، انتخاب‌های آگهی به رزومهٔ موجود اشاره می‌کنند.
- عوض کردن متن/PDF پروفایل و بررسی را پاک می‌کند.
