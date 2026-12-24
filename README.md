# Portfolio Chart

A personal Android app with two home screen widgets for Trading 212:

- **Portfolio Chart**: current value, change and a line for 1W, 1M, 3M or 1Y
- **Dividends**: the last 12 months as bars, with the latest payments below

It needs Android 10 or later and an Invest or Stocks ISA account.

## Install

1. Unzip, then open the `PortfolioChart` folder in Android Studio and let it sync.
2. On the phone, turn on Developer options and USB debugging, then connect it.
3. Press Run.
4. In Trading 212, create an API key with account data and dividend history only.
5. Open the app, enter the key and secret, and tap **Save and test**.
6. Tap **Add chart widget** and **Add dividends widget**.

## Or let GitHub build the APK

1. Create a **private** repository and push the contents of this folder to it,
   including the hidden `.github` folder.
2. Open the repository's **Actions** tab and wait for **Build APK** to finish.
3. Open that run on the phone, download **PortfolioChart-apk**, unzip it and open
   `app-debug.apk`. Allow installs from that app when Android asks.

`app/personal.keystore` signs every build, so a new APK installs over the old one.
Keep it, and keep the repository private.

## How it works

- Trading 212 has no endpoint for past portfolio value, so the app saves its own
  reading about once an hour. The chart starts on the day you connect. After 8 days,
  only each day's last reading is kept.
- Dividend history comes from Trading 212, so past payments show straight away.
- **Account value** moves when you deposit or withdraw. **Profit or loss** does not.
  It adds realised and unrealised results, and leaves out dividends and interest.
- The key is encrypted with the Android Keystore and sent only to `trading212.com`.
  The app makes two kinds of request, both read-only.
- History lives only on the phone. Uninstalling the app or clearing its data deletes it.
  Installing a new build over the old one keeps it.

## Messages

| Message | Meaning |
| --- | --- |
| Key refused | Wrong key or secret, or the wrong account type (practice or live) |
| Key lacks account access | Make a key that includes account data |
| Key lacks dividends access | Make a key that includes dividend history |
| No connection | Retried within the hour, or tap refresh |

Android decides the exact update time, and battery saving can delay it.

## Tests

`./gradlew test` checks the chart and dividend calculations.
