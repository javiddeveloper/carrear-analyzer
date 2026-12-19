---
updated: 2026-12-19
tags: [gf]
---
# کاریابی (Careear Analyzer) — نقشهٔ پروژه

اپ اندروید (Jetpack Compose، فارسی و راست‌به‌چپ) که آگهی‌های شغلی را هم‌زمان از پنج سایت ایرانی
(جابینجا، جاب‌ویژن، ای‌استخدام، کاربوم، ایران‌تلنت) جستجو می‌کند و برای هر سایت یک تب نشان می‌دهد. صفحهٔ
جزئیات هر آگهی، تجربهٔ کارکنان شرکت را از tajrobewiki.com و tajrobe.github.io کنار آگهی می‌آورد.
همه‌چیز در Room کش می‌شود (آفلاین کار می‌کند). جستجوهای «تحت نظر» هر ۲۰ دقیقه با WorkManager در
پس‌زمینه بررسی می‌شوند و برای آگهی جدید اعلان می‌آید. وضعیت رزومه‌های فرستاده‌شده در جابینجا و جاب‌ویژن
پیگیری می‌شود و آگهی‌ها با هوش مصنوعی (GapGPT) در برابر رزومه تحلیل می‌شوند. نوار پایین: جستجو، آگهی‌ها، تحلیل‌ها، حساب کاربری. اسم اپ «کارجا»؛ اولین اجرا با اینترو شروع می‌شود.

## Tech stack
- Kotlin 2.1.0، AGP 8.13.2، Gradle 8.13، compileSdk/targetSdk 36، minSdk 24، package `com.careear.analyzer`
- Compose BOM 2026.01.01 + Material3، navigation-compose 2.8.9 (مسیرهای serializable)
- Room 2.6.1 (KSP)، kotlinx-serialization 1.7.3، WorkManager 2.10.1
- Coil 2.7.0، OkHttp 4.12.0، Jsoup 1.18.3، androidx.browser (Custom Tabs)
- DI دستی: `AppContainer` در `CareearApp.kt`

## اجرا، بیلد، تست
```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug testDebugUnitTest     # بیلد + تست‌های واحد
./gradlew installDebug                         # نصب روی امولاتور/گوشی
```
- امولاتور: `Pixel_6a` (API 36)، adb در `~/Library/Android/sdk/platform-tools/adb`
- متغیر محیطی لازم فقط برای بیلد release: `ANDROID_KEYSTORE_PATH`، `ANDROID_KEYSTORE_PASSWORD`،
  `ANDROID_KEY_ALIAS`، `ANDROID_KEY_PASSWORD` (یا `keystore.properties`)؛ اختیاری: `VERSION_NAME`، `VERSION_CODE`.
  جزئیات در [[modules/ci-cd]].

**هشدار محیط:** مسیر JDK در دستورها مخصوص macOS است (JBR داخل Android Studio). امولاتور Pixel_6a
تقریباً پر است (حدود ۳۲۰ مگابایت آزاد) و نصب ممکن است `INSTALL_FAILED_INSUFFICIENT_STORAGE` بدهد؛
راه‌حل در [[modules/app-core]].

## ماژول‌ها
- [[modules/app-core]] — `CareearApp`/`AppContainer`، `MainActivity`، ناوبری
- [[modules/job-sites]] — مدل‌ها، Adapterهای پنج سایت، `WebPageLoader` و `JobRepository`
- [[modules/reviews]] — تجربهٔ کارکنان از tajrobewiki و tajrobe.github.io
- [[modules/storage]] — کش Room، تاریخچهٔ جستجو، سایت‌های وصل‌شده، `WatchStore`
- [[modules/alerts]] — بررسی دوره‌ای ۲۰ دقیقه‌ای با WorkManager و اعلان
- [[modules/ui-search]] — صفحهٔ جستجو و `SearchViewModel`
- [[modules/ui-detail]] — صفحهٔ جزئیات آگهی و تب تجربه‌ها
- [[modules/ui-common]] — تم، کامپوننت‌های مشترک، پروفایل/ورود، پوشش بررسی امنیتی
- [[modules/ci-cd]] — GitHub Actions، امضای release، انتشار با تگ
- [[modules/applications]] — وضعیت رزومه‌های فرستاده‌شده، تب «درخواست‌ها» و اعلان تغییر وضعیت
- [[modules/ai-analysis]] — تحلیل آگهی با AI، امتیاز کلی، تب «تحلیل‌ها»، اعتبار سرویس
- [[modules/resume]] — چند رزومه با دسته (استخدام/فریلنسی)، پروفایل، انتخاب خودکار برای هر آگهی
- [[modules/knowledge-base]] — پایگاه دانش AI (قانون، معیار، لحن) و «از من بپرس»
- [[modules/intro]] — اینترو اولین اجرا (شش گام متحرک، رزومه و انتخاب سایت اجباری)
- [[modules/linkedin]] — جستجو، شرکت، افراد، پروفایل، کامنت‌ها، یادداشت اتصال و تحلیل تیم لینکدین
- [[modules/salary]] — مرجع زندهٔ حقوق سال جاری از جاب‌ویژن، کارت حقوق پیشنهادی و باتم‌شیت انتخاب/دستی
- [[modules/util]] — `PersianText` (تاریخ جلالی، ارقام، نرمال‌سازی نام شرکت) و تست‌ها

معماری: [[architecture]] · وضعیت فعلی: [CURRENT](../hand-off/CURRENT.md)
