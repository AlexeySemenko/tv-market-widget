# Market Panel for Projectivy

A small, translucent stock chart panel for the home screen of
[Projectivy Launcher](https://play.google.com/store/apps/details?id=com.spocky.projengmenu)
on Android TV / Google TV. This is not a built-in Projectivy widget: the app
creates a separate window over the launcher and hides it when another app opens.

![Market Panel on the Projectivy home screen](docs/screenshot.png)

## Features

- One TradingView chart in the upper-left corner; the panel does not intercept remote control input.
- A configurable list of tickers, for example `NASDAQ:NVDA;NASDAQ:AAPL;NYSE:KO`.
  Multiple instruments rotate automatically at a configurable interval,
  defaulting to 20 seconds.
- Enable or disable the panel in the Market Panel app. When enabled, the app
  also attempts to restore the panel after a reboot.
- A message when the network is unavailable or the widget fails to load.

TradingView provides **delayed** stock quotes in its widgets.
Not all instruments are available for embedding: TradingView may not allow
some, including the S&P 500 index `SP:SPX`, to be displayed outside its website.
Use exchange-qualified symbols to avoid ambiguity. See
[TradingView Widgets data](https://www.tradingview.com/widget-docs/faq/data/).

“Page loaded” is the page load time, **not** the time of the latest quote.
The widget does not provide the app with a reliable way to check data freshness.
The panel is not intended for investment decisions.

## Requirements and installation

- Android TV / Google TV with Android System WebView.
- Projectivy Launcher: tested on Google TV Streamer with Android 14 and
  Projectivy 4.74. The app identifies a specific Projectivy home-screen
  activity; compatibility with other launcher versions is not guaranteed.
- Internet access to load the chart. No API key is required.

Build the APK using the instructions below and install it via ADB:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For wireless ADB, connect and select your device first; if multiple devices
are connected, use `adb -s SERIAL install -r ...`. The debug APK is signed with
a local debug key: an APK built on another computer with a different key may
not install over the existing app.

## Configuration with a remote

1. Open **Market Panel** from the app list.
2. Grant permission to display over other apps and access usage statistics.
3. Enter tickers separated by `;`, set the interval in seconds (an integer of
   at least 1), and select **Save settings**.
4. Select **Enable panel** and return to the Projectivy home screen.

To stop the panel, open Market Panel and select **Disable panel**. You can
change tickers at any time; select **Enable panel** to turn the panel back on.

## Permissions and limitations

Usage access is used locally to identify the active screen, and the display
over other apps permission is used to show the panel. The app does not request
accessibility access. Android delivers activity events asynchronously, so the
panel may take a short time to disappear when switching apps. It is hidden when
the screen is locked or turned off. Android may restrict background service
startup; if the panel does not appear after a reboot, enable it in the app.

The chart loads directly from TradingView in a WebView. According to the
[TradingView documentation](https://www.tradingview.com/widget-docs/faq/general/),
the provider receives the IP address, widget type, ticker, and page URL. The app
does not send app usage history to TradingView.

## Building from source

You need JDK 17 and the Android SDK with the API 35 platform. Set `ANDROID_HOME`
to your Android SDK location, or create a local `local.properties` with `sdk.dir`.
The Gradle Wrapper downloads Gradle 8.9 and verifies the distribution's SHA-256.

```sh
./gradlew assembleDebug
```

Windows:

```bat
gradlew.bat assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

## How it works

`SettingsActivity` stores settings and checks permissions. `PanelService` runs
as a foreground service, monitors Android activity events, and displays a
non-focusable overlay window only for the Projectivy home activity.
`BootReceiver` attempts to start the enabled panel after the device boots.
The chart is the official embedded TradingView widget in a `WebView`.
