<p align="center">
  <img src="docs/images/banner.svg" alt="Masroof: the expense tracker that fills itself in" width="100%">
</p>

<p align="center">
  <a href="../../releases/tag/latest"><img alt="Download APK" src="https://img.shields.io/badge/download-APK-D4F25A?style=for-the-badge&labelColor=101312"></a>
  <img alt="Android 8+" src="https://img.shields.io/badge/Android-8.0%2B-101312?style=for-the-badge&logo=android&logoColor=D4F25A">
  <a href="LICENSE"><img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-101312?style=for-the-badge"></a>
  <img alt="No internet permission" src="https://img.shields.io/badge/internet%20permission-none-101312?style=for-the-badge">
</p>

<p align="center">
  <b>English</b> · <a href="#العربية">العربية</a>
</p>

**Masroof** (Arabic for *spending*) is a free, open-source expense tracker for Android. It reads the purchase alerts your bank and payment apps already send you, sorts each purchase into a category, and keeps your budget up to date. You don't have to type anything.

Everything happens on your phone. Masroof has no account, no server and no internet permission, so your financial data can't leave the device.

<p align="center">
  <img src="docs/images/home.png" alt="Home screen built from widgets" width="300">
  &nbsp;&nbsp;
  <img src="docs/images/customise.png" alt="Customise Home screen" width="300">
</p>

## Features

**Automatic tracking**
- Reads purchase notifications from banking apps, SMS apps, Google Pay / Google Wallet, Samsung Wallet and Huawei Wallet.
- Understands every ISO currency code, common symbols (`$ € £ ¥ ₹ ₩ ₺ ₽ R$ zł kr`…) and international number formats (`1,234.56`, `1.234,56`, `1 234,56`).
- Recognises purchase wording in more than 20 languages, and sorts many well-known shops from around the world into categories out of the box.
- **Tracked messages:** save a sample of any message and every similar notification is counted, from any app. Turn on strict mode to count *only* your saved samples.
- Marketing emails and shop offers are never mistaken for spending.

**Budgets that look ahead**
- Monthly (from payday), weekly or every-two-weeks budget cycles.
- Category budgets with a forecast that warns you before you run out, and one-tap money moves between categories.
- Three spending styles: strict saver, balanced, or just track.

**Your Home, your way**
- Build Home from 14 widgets: budget left or spent so far, spending by period, a single category, savings goals, upcoming bills, a 7-day chart, top shops and more. Reorder, resize and configure each one.
- Home-screen widget and a Quick Add tile.
- Swipe actions you choose: delete, edit, details or "not a purchase".

**Planning**
- Savings goals with round-ups, seasonal budgets, bills and subscription detection with price-rise alerts.
- Money sent abroad, shared household spending and split purchases.
- Optional zakat calculator and Ramadan / Eid budgets (on by default in Muslim-majority regions).
- Insights with plain-language questions ("coffee last week"), and a weekly recap.

**Private and yours**
- No internet permission at all, enforced in the app manifest.
- Fingerprint or PIN app lock, AES-encrypted backups, CSV and PDF export.
- English and Arabic with a fully mirrored right-to-left layout. Dark mode and six accent colours.

## Install

1. On your Android phone, open the [latest release](../../releases/tag/latest) and download **Masroof.apk**.
2. Open the file. If Android asks, allow installs from your browser.
3. Open Masroof and turn on **notification access** when asked.

<details>
<summary><b>Android says the app is blocked, or the switch is greyed out</b></summary>

Masroof is installed from outside the Play Store, so Android adds two safety checks:

- **Play Protect warning:** tap *More details › Install anyway*. If it still refuses, open the Play Store › your profile › *Play Protect* › settings, turn off *Scan apps with Play Protect* while you install, then turn it back on.
- **Notification access greyed out (Android 13+):** open *Settings › Apps › Masroof*, tap **⋮** in the top corner, choose *Allow restricted settings*, then try again.

You can check that everything works in **Settings › Payment apps › Send a test notification**.
</details>

Every build is signed with the same key, so a new version installs over the old one and keeps your data.

## How it reads purchases

1. **Your saved samples** (*Settings › Tracked messages*) are tried first, for any app.
2. **General rules** find the amount and currency, the kind of transaction (purchase, refund, transfer, income), the shop, and the last four card digits. One-time passwords, declined payments and marketing are skipped.
3. Anything that looks like money but can't be read is kept so you can teach it once.
4. Unclear results wait in **Needs review**: an unknown shop, a possible transfer, a possible duplicate or a foreign currency.

## Privacy

Masroof never sends data anywhere. The `INTERNET` permission is removed from the merged manifest, notifications are read on the device, and only the purchase details are stored, in a local database. Backups are files you create and keep. See [PRIVACY.md](PRIVACY.md).

## Build from source

Requires JDK 17 and the Android SDK (API 35).

```bash
git clone https://github.com/aliabdennacer/masroof.git
cd masroof
gradle :app:assembleDebug
```

Each push to `main` is built by [GitHub Actions](.github/workflows/build.yml) and published to the `latest` release.

**Tech stack:** Kotlin · Jetpack Compose (Material 3) · Room · Navigation Compose · AndroidX Biometric · ML Kit on-device text recognition.

```
app/src/main/java/app/masroof/
  data/     Room database, settings, region defaults, repository, backup
  sms/      notification reader, parser, template builder, receipt scanner, notifications
  widget/   home-screen widget and Quick Add tile
  ui/       theme, components and screens
```

## Contributing

Bug reports, bank message formats and translations are very welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md). When you share a message sample, replace card and account numbers with `XXXX` first.

## Licence

Code: [MIT](LICENSE). Fonts (Inter, Space Grotesk, IBM Plex Sans Arabic): [SIL Open Font License](OFL-fonts.txt).

Designed by [Ali Abdennacer](https://www.behance.net/aliabdennacer).

---

<div dir="rtl" id="العربية">

## العربية

**مصروف** تطبيق أندرويد مجاني ومفتوح المصدر لتتبّع المصاريف. يقرأ تنبيهات الشراء التي يرسلها بنكك وتطبيقات الدفع، ويصنّف كل عملية، ويحدّث ميزانيتك تلقائياً دون أن تكتب شيئاً.

كل شيء يحدث على هاتفك: بدون حساب، وبدون خادم، وبدون إذن الوصول للإنترنت.

- يقرأ تنبيهات البنوك ورسائلها وGoogle Pay وSamsung Wallet وHuawei Wallet.
- يفهم جميع العملات وصيغ الأرقام، وعبارات الشراء بأكثر من 20 لغة.
- **الرسائل المتتبَّعة:** احفظ نموذجاً من أي رسالة، وستُحسب كل رسالة مشابهة.
- ميزانيات شهرية أو أسبوعية مع توقّع مبكر لتجاوز الحد.
- رئيسية قابلة للتخصيص من 14 أداة، وأداة على الشاشة الرئيسية.
- أهداف ادخار، فواتير واشتراكات، حوالات، ميزانية الأسرة، وحاسبة زكاة اختيارية.
- قفل بالبصمة، ونسخ احتياطي مشفّر، وواجهة عربية كاملة من اليمين إلى اليسار.

**التثبيت:** حمّل **Masroof.apk** من [آخر إصدار](../../releases/tag/latest)، افتحه، ثم فعّل الوصول للإشعارات عند الطلب.

</div>
