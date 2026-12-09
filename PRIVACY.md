# Privacy

Masroof is built so that your financial data stays on your phone.

## What Masroof reads

- **Notifications** from banking apps, SMS apps and payment apps, when you turn on notification access. Each one is checked on the device. Masroof keeps only what it needs for a purchase: amount, currency, shop, date, card's last four digits and the account it came from.
- Notifications that aren't about money are ignored and not stored. For text messages that aren't purchases, Masroof notes only the sender's name in the on-device "Recently seen" list, never the text.
- **The camera**, only when you choose *Scan receipt*. The photo is read on the device by ML Kit's offline text recognition and is not saved.

## What Masroof stores

Everything is kept in a private database inside the app's storage on your phone. Uninstalling the app deletes it. This includes:

- your purchases, budgets, categories, rules and settings;
- money-related messages Masroof couldn't read, so you can teach it the format;
- the last 25 payment-app and bank notifications it checked, in *Settings › Payment apps*, so you can see what was read. You can clear this list there.

## What Masroof sends

Nothing. The app has no internet permission: `android.permission.INTERNET` and `ACCESS_NETWORK_STATE` are removed from the merged manifest, so Android won't let it open a network connection.

## Backups

Backups are files you create in *Settings › Backup & export* and save wherever you choose. They're encrypted with AES-GCM using a password you set. CSV and PDF exports are not encrypted, so keep them somewhere safe.

## Contact

Questions or concerns: open an issue on GitHub.
