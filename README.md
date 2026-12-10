# کاریابی (Careear Analyzer)

اپ اندروید (Jetpack Compose) که آگهی‌های سایت‌های کاریابی ایرانی را یک‌جا جستجو می‌کند و
تجربهٔ کارکنان هر شرکت را از ویکی‌تجربه و tajrobe.github.io کنار آگهی نشان می‌دهد.

- جستجو در جابینجا و جاب‌ویژن (هر سایت یک تب، با الگوی Adapter)
- جزئیات آگهی و تجربه‌های شرکت، با کش آفلاین (Room)
- اعلان آگهی‌های جدید برای جستجوهای تحت نظر، هر ۲۰ دقیقه با WorkManager

## Build

```bash
./gradlew assembleDebug testDebugUnitTest
```

JDK 17 لازم است (JBR داخل Android Studio کافی است).

## CI/CD

| Workflow | کی اجرا می‌شود | خروجی |
|---|---|---|
| `CI` | هر push به `main` و هر PR | APK دیباگ + نتیجهٔ تست‌ها (Artifacts) |
| `Release` | push تگ `v*` (مثلاً `v1.0.0`) یا اجرای دستی | APK و AAB امضاشده در GitHub Releases |

### Secrets لازم برای Release

در **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | مقدار |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | فایل keystore به‌صورت base64 |
| `ANDROID_KEYSTORE_PASSWORD` | رمز keystore |
| `ANDROID_KEY_ALIAS` | alias کلید |
| `ANDROID_KEY_PASSWORD` | رمز کلید |

ساخت base64 از keystore (macOS):

```bash
base64 -i path/to/release.jks | pbcopy
```

### انتشار نسخهٔ جدید

```bash
git tag v1.0.0 && git push origin v1.0.0
```

`versionName` از تگ و `versionCode` از شمارهٔ اجرای workflow ساخته می‌شود.

### امضای محلی (اختیاری)

یک `keystore.properties` در ریشهٔ پروژه (در git نادیده گرفته می‌شود):

```properties
storeFile=/absolute/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

> keystore را گم نکنید: آپدیت‌های بعدی اپ فقط با همان کلید روی نسخهٔ نصب‌شده نصب می‌شوند.
