# Portfolio Chart

An Android app with two home screen widgets for your own Trading 212 account.

- **Portfolio Chart:** current value, change, and a line for 1W, 1M, 3M or 1Y
- **Dividends:** the last 12 months as bars, with your latest payments

> Unofficial personal project. Not affiliated with or endorsed by Trading 212.
> Their [API terms](https://www.trading212.com/legal-documentation/API-Terms_EN.pdf)
> apply to you when you use it. Not investment advice.

## What you need

- Android 10 or later
- A Trading 212 Invest or Stocks ISA account
- Your own Trading 212 API key

## Install

There is no ready-made download. You build your own copy, in one of two ways.

### With GitHub, no Android tools needed

1. Fork this repository.
2. In your fork, open **Actions** and enable workflows.
3. Choose **Build APK**, then **Run workflow**, and wait for it to turn green.
4. On your phone, sign in to GitHub in the browser, open that run and download
   **PortfolioChart-apk**.
5. Unzip it and open `app-debug.apk`. Allow installs from that app when Android asks.

### With Android Studio

1. Clone this repository and open the folder in Android Studio.
2. Turn on USB debugging on your phone and connect it.
3. Press **Run**.

## Set up

1. In Trading 212, create an API key that allows only **account data** and
   **dividend history**. Leave every permission for orders off.
2. Open the app, enter the key and secret, and tap **Save and test**.
3. Tap **Add chart widget** and **Add dividends widget**.

Never put your API key in this repository, an issue or a screenshot.

## Your data

- The key is encrypted on your phone with the Android Keystore.
- The app talks only to `trading212.com`, and only reads. It has no server,
  analytics or ads.
- Your history stays on your phone. Uninstalling the app deletes it.

## How it works

- Trading 212 has no endpoint for past portfolio value, so the app saves a reading
  about once an hour. The chart starts on the day you connect.
- Past dividends come from Trading 212 and show straight away.
- Deposits and withdrawals move **Account value**. To leave them out, switch the
  chart to **Profit or loss** in the app. It also leaves out dividends and interest.
- Android can delay updates to save battery. Tap the refresh icon for a new reading.

## Problems

| Message | What to do |
| --- | --- |
| Key refused | Check the key and secret, and whether it is a practice account |
| Key lacks account access | Create a key that allows account data |
| Key lacks dividends access | Create a key that allows dividend history |
| No connection | Tap refresh, or wait for the next hourly try |
| App not installed | It was signed with another key. Uninstall the old version first, which deletes its history |

## Updating without losing history

Android only installs an update signed with the same key as the old version. By
default each GitHub build gets a new one. To keep yours the same, create a key once:

    keytool -genkeypair -keystore personal.keystore -storetype PKCS12 -alias personal -keyalg RSA -keysize 2048 -validity 10000

Then add two repository secrets under **Settings > Secrets and variables > Actions**:

- `KEYSTORE_BASE64`: the file `personal.keystore`, encoded as base64
- `KEYSTORE_PASSWORD`: the password you chose

Keep a backup of the file, and never commit it.