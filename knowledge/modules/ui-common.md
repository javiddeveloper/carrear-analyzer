---
updated: 2026-12-11
tags: [gf]
---
# ui-common

## هدف
تم، کامپوننت‌های مشترک، ورود به سایت‌ها و پوشش بررسی امنیتی.

## فایل‌ها
- `ui/theme/Theme.kt` — طرح رنگ روشن/تیره ثابت (primary `#1D5FAE`، tertiary سبز `#1B6C3A`)، `RatingColors.forRating()`، `AppTheme.rating`؛ dynamic color خاموش.
- `ui/common/Components.kt` — `RatingBadge`، `StarRow`، `Label`، `EmptyState`، `InfoBanner`، `SectionHeader` (با semantics heading).
- `ui/common/CompanyLogo.kt` — لوگو با Coil یا حرف اول نام.
- `ui/common/VerificationOverlay.kt` — نمایش WebView سایت برای اینکه کاربر بررسی امنیتی را خودش کامل کند.
- `ui/profile/ProfileSheet.kt`، `ui/profile/AccountsViewModel.kt` — BottomSheet ورود: Custom Tab را باز می‌کند و بعد از برگشت به اپ از کاربر می‌پرسد ورود موفق بود یا نه. دکمهٔ «مهمان» سایت را بدون ورود وصل می‌کند؛ سایت مهمان بعداً هم «ورود با حساب» دارد.

## وابستگی‌ها
[[modules/storage]] (`AccountStore`)، [[modules/job-sites]]
