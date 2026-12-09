# Masroof · مصروف

An open-source Android expense tracker for Qatar and the Gulf. It reads your bank's purchase SMS **on the phone**, sorts each purchase into a category, and tells you how much is safe to spend today until payday.

- No account, no server, and no internet permission. Your messages never leave the phone.
- Works with several banks at once. Each bank's SMS format can be taught in the app by tapping words in one real message.
- Arabic and English, with full right-to-left layout.

## Install

1. On your Android phone, open the [latest build](../../releases/tag/latest) and download **Masroof.apk**.
2. Open the file and allow installing from your browser if Android asks.
3. On Android 13 or newer, SMS access for apps from outside the Play Store is blocked at first. The app walks you through it: **App info › ⋮ › Allow restricted settings**, then **Permissions › SMS › Allow**.

Every push to `main` builds a new APK automatically (see `.github/workflows/build.yml`). All builds use the same signing key, so a new build installs over the old one and keeps your data.

## How SMS reading works

1. **Bank templates** (`BankTemplate`): formats taught by the user for a specific sender. Tried first.
2. **General rules** (`SmsParser`): find the amount and currency, the kind (purchase, refund, transfer, income), the shop after "at" / "لدى", and the last 4 card digits. One-time passwords and declined payments are skipped.
3. Anything that looks like money but can't be read is kept for the **Teach a bank** screen.
4. Unclear results go to **Needs your review**: unknown shop, a possible transfer, a possible duplicate, or a foreign currency.

Shop → category rules come in three kinds: ones you set, ones learned from your answers, and built-in keywords (Talabat, Carrefour, Woqod, Ooredoo…).

## Build it yourself

Requires JDK 17 and the Android SDK.

```
gradle :app:assembleDebug
```

## Project layout

```
app/src/main/java/app/masroof/
  data/   Room database, settings, repository (budget cycle maths, rules)
  sms/    parser, template builder, SMS receiver, 90-day importer, notifications
  ui/     Jetpack Compose theme, components and screens
```

## Roadmap

v1 covers SMS reading, multiple banks, budgets, safe-to-spend, review and categories. Next: savings goals, seasonal budgets (Ramadan, Eid, summer), money sent home, zakat estimate, receipt scanning, widgets, app lock and encrypted backup.
