# Contributing to Masroof

Thanks for helping. Masroof is a small project, so clear, focused contributions help most.

## Reporting a bug

Open an issue with the **Bug report** template. Include your phone model, Android version and Masroof version (*Settings › About*), and what you expected to happen.

## A purchase wasn't read, or was read wrong

1. Open *Settings › Payment apps* and check the *Recently seen* list to see what Masroof read.
2. Open an issue with the **Message format** template and paste the message.
3. **Before posting, replace card numbers, account numbers, balances and your name with `XXXX`.**

In the meantime you can teach it yourself in *Settings › Tracked messages*.

## Translations

Masroof ships in English and Arabic. To add a language:

1. Copy `app/src/main/res/values/strings.xml` to `app/src/main/res/values-<code>/strings.xml`, for example `values-fr`.
2. Translate the text between the tags. Keep every `%1$s` and `%1$d` placeholder, and keep `\'` for apostrophes.
3. Add the language to `app/src/main/res/xml/locales_config.xml`.
4. Open a pull request.

Write the way people speak: short sentences, plain words.

## Code

- Kotlin and Jetpack Compose. Keep the existing structure (`data/`, `sms/`, `ui/`, `widget/`).
- Never add the `INTERNET` permission or any library that needs it.
- Every user-facing string goes in `strings.xml`, in both English and Arabic.
- Check that layouts work right to left.
- Build with `gradle :app:assembleDebug` before opening a pull request.
