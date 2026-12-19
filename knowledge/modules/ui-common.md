---
updated: 2026-12-19
tags: [gf]
---
# ui-common

## هدف
تم، کامپوننت‌های مشترک، ورود به سایت‌ها و پوشش بررسی امنیتی.

## فایل‌ها
- `ui/theme/Theme.kt` — طرح رنگ روشن/تیره ثابت (primary `#1D5FAE`، tertiary سبز `#1B6C3A`)، `RatingColors.forRating()`، `AppTheme.rating`؛ dynamic color خاموش.
- `ui/common/Components.kt` — `RatingBadge`، `StarRow`، `Label`، `EmptyState`، `InfoBanner`، `SectionHeader` (با semantics heading).
- `ui/common/CompanyLogo.kt` — لوگو با Coil یا حرف اول نام؛ پس‌زمینهٔ سفید فقط بعد از بارگذاری موفق (لوگوی خراب، حرف را نپوشاند).
- `ui/common/VerificationOverlay.kt` — نمایش WebView سایت برای اینکه کاربر بررسی امنیتی را خودش کامل کند.
- `ui/profile/ProfileSheet.kt`، `ui/profile/AccountsViewModel.kt`، `ui/profile/SiteLoginDialog.kt` — ورود داخل اپ با WebView تمام‌صفحه و دکمهٔ «وارد شدم» (کوکی‌ها با WebViewهای اپ مشترک‌اند)؛ قطع اتصال کوکی‌های آن سایت را پاک می‌کند و `syncAlerts` را صدا می‌زند.
- `ui/profile/ProfileScreen.kt` — ردیف «هوش مصنوعی» مصرف یا اعتبار را نشان می‌دهد. دکمهٔ «مهمان» سایت را بدون ورود وصل می‌کند؛ سایت مهمان بعداً هم «ورود با حساب» دارد.

## وابستگی‌ها
[[modules/storage]] (`AccountStore`)، [[modules/job-sites]]

## تغییرات 2026-12-12
- `Motion.kt`: `sweepBorder`؛ `Collapsing.kt`: `CollapsingHeaderState`/`collapsingHeader`؛ `Choices.kt`: `rememberShelf`، `rememberChoice`.
- `Components.kt`: `SortButton`، `MetaPill` (تیره‌تر در تم روشن)، `siteColor`، شمارهٔ دایره‌ای در `PillTabs`.
- `Theme.kt`: `ThemeMode` (System/Light/Dark)، `LocalDarkTheme`، محو رنگ‌ها هنگام تعویض تم.
- پروفایل: `ThemePicker`، آیتم آگهی‌های نشان‌شده، برچسب‌های واقعی در `ProfileSheet` («پیگیری رزومه فعال است»، «ورود در کروم؛ پیگیری خاموش»، …).

## به‌روزرسانی 2026-12-19
- `HelpButton(topic)` یک IconButton «راهنمای این صفحه» است که HelpSheet را باز می‌کند و با `helpSettings.show` پنهان می‌شود.
- اینترو: [[intro]].
