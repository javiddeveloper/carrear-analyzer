---
updated: 2026-12-19
tags: [gf]
---
# intro

## هدف
اینترو اولین اجرا: معرفی اپ و گرفتن چیزهایی که لازم دارد، با موشن.

## فایل‌ها
- `ui/intro/IntroScreen.kt`:
  - شش گام در `AnimatedContent` (جابه‌جایی کشویی RTL: صفحهٔ بعد از چپ می‌آید).
  - `StepLayout` بدنهٔ اسکرول‌شونده و دکمه‌ها را جدا می‌کند. `AnimatedDots` پایین صفحه است. `BackHandler` یک گام به عقب برمی‌گردد.
  - گام‌ها:
    - خوش‌آمد.
    - اعلان (`RequestPermission`؛ زیر API 33 فقط «ادامه»).
    - رزومه: اجباری؛ `ResumeRoute` باز می‌شود و تا وقتی `library.items` خالی است «ادامه» نیست.
    - سایت‌ها: ورود با `SiteLogin` در کروم؛ «ادامه» فقط وقتی دست‌کم یک سایت با حساب متصل باشد، وگرنه «ادامه به‌صورت مهمان».
    - لینکدین (اختیاری، `TrackingLoginDialog`).
    - AI (اختیاری، `AiSettingsRoute`).
- `ui/intro/IntroMotion.kt`:
  - `staggerIn(index)` (محو و بالا آمدن، ۸۰ms فاصله)، `HeroBadge` (فنر و حلقهٔ بی‌پایان)، `HeroMotion` (Ring، Lock، Twinkle).
  - `KarjaMarkDrawn` نشان را با `PathMeasure.getSegment` می‌کشد و بعد نقطهٔ طلایی را با فنر ظاهر می‌کند.
  - `Emphasized` easing.

## نکته‌ها
- پایان با `shelf.setChoice(INTRO_DONE, "1")` ثبت می‌شود. بالا بردن نسخهٔ کلید یعنی اینترو برای همه دوباره نشان داده شود.
- `enableBoardsAsGuests` همهٔ بوردها را از قبل مهمان می‌کند، پس دروازهٔ گام سایت‌ها بر اساس `connected && !guests` یا دکمهٔ مهمان است.
