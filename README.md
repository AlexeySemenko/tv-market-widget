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
   The app explains its background use of activity events before requesting consent.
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
the provider receives the IP address, widget type, ticker, and page URL. The app's
own code does not send app activity events to TradingView.

After updating from an older version, open Market Panel and enable the panel
again to review the usage-access disclosure. Until consent is given, the panel
will not start, including after a reboot.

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

## Privacy policy

`privacy/privacy.html` is the single source for the public policy and the
offline copy bundled in the APK. Open **Privacy policy** in Market Panel with
the remote; it does not require permissions or load the chart. The policy
viewer blocks network loads and JavaScript. External links open in another
app when one is available.

The policy distinguishes local activity-event processing from TradingView's
data processing. TradingView's broader privacy policy describes analytics for
embedded widgets beyond the shorter list in its widget FAQ; do not describe the
whole app, including embedded content, as collecting no data.

To publish or update the public page, review the policy and approve publication
of its contact information. A repository administrator must first select
**Settings > Pages > Source > GitHub Actions**; then manually run
**Publish privacy policy**. The workflow publishes only the `privacy/`
directory and does not run on push. With the default GitHub Pages domain,
the policy URL is
`https://alexeysemenko.github.io/tv-market-widget/privacy.html`.
Verify that it is publicly accessible before using it in Play Console.
Committing these files does not by itself enable or publish GitHub Pages.

## Google Play internal testing preparation

The project is **not yet cleared for Play distribution**:

- The panel intentionally overlays the Projectivy home screen. Google's
  [TV-TR quality criterion](https://developer.android.com/docs/quality-guidelines/tv-app-quality)
  says apps must not partially obscure other apps. This conflicts with the
  current design and requires clarification from Google or a different design.
- TradingView's widget documentation describes website embedding; permission
  to distribute this particular widget inside an Android TV app has not been
  confirmed. Obtain confirmation from TradingView, including market-data terms
  and attribution. The embedded attribution must remain intact.
- `specialUse` foreground service eligibility is subject to Play review. The
  declaration requires a description, the impact of interruption or deferral,
  and a video demonstrating the user-initiated feature. The panel runs until
  disabled and monitors activity even while other apps are open.
- Review the consent flow, disclosure, TV accessibility and D-pad operation on
  real devices, including the complete first-run and upgrade paths. The current
  TV banner is 320×180; the icon is 192×192; the existing screenshot shows an
  earlier build and must be replaced with an accurate, unaltered current image.
- For a TV-only submission, the current target is API 35. Verify the
  [current target API rules](https://developer.android.com/google/play/requirements/target-sdk)
  and Play Console form-factor settings before submission. The manifest requires
  `android.software.leanback` and does not require a touchscreen. TV apps must
  also meet current 32/64-bit and 16 KB page-size requirements; check any native
  dependencies before release.

Create an unsigned release bundle with JDK 17 and Android SDK API 35:

```sh
./gradlew bundleRelease
```

The output is `app/build/outputs/bundle/release/app-release.aab`. It is not
uploadable until signed. The account owner must choose and securely keep an
upload key, configure Play App Signing, and sign the bundle locally. For
example, `jarsigner -keystore /path/to/upload-key.jks -signedjar
app/build/outputs/bundle/release/app-release-signed.aab
app/build/outputs/bundle/release/app-release.aab ALIAS` prompts for passwords;
do not put keys or passwords in the repository. Verify the signed bundle with
`jarsigner -verify app/build/outputs/bundle/release/app-release-signed.aab`
(a self-signed upload certificate can produce a certificate-chain warning).
The existing debug-signed APKs may need to be uninstalled before installing a
Play-signed version, which removes their local settings. Check the package name,
version code, and signing-key ownership in Play Console before the first upload.

For the listing, a proposed short description is: “A delayed stock chart panel
for the Projectivy home screen on Android TV”. Draft full description:

> Market Panel displays a small stock chart on the Projectivy Launcher home
> screen on Android TV and Google TV. Enter one or more ticker symbols and
> choose how often to rotate between them. The panel hides when you open
> another app.
>
> Projectivy Launcher and an internet connection are required. The panel
> requires permission to display over apps and access to app usage events.
> TradingView quotes may be delayed, and data freshness is not guaranteed.
> The app is not affiliated with Projectivy or TradingView and is not intended
> for investment decisions.

Review the description and prepare a support contact and
[store listing assets](https://support.google.com/googleplay/android-developer/answer/9866151):
a 512×512 Play icon, 1024×500 feature graphic, 1280×720 TV banner, and current
screenshots. These are separate from the smaller in-app launcher icon and
banner. Google specifies at least one TV screenshot and at least two screenshots
across device types; confirm the console's requirements for the TV-only listing.

Before any release, the owner must review and publish the prepared privacy
policy at a public URL, add that URL in Play Console, and verify all provider
data handling. An offline policy is available within the app. The app reads
Android activity events locally to detect the home screen and stores ticker,
interval, enabled state, and usage consent locally.
The WebView loads TradingView content; TradingView documents receiving the
embedding URL, widget type, symbol, and IP address. This is an implementation
summary, **not a complete privacy policy or a Data safety declaration**. Review
provider behaviour, data retention and applicable law before making declarations.
[Internal-only testing](https://support.google.com/googleplay/android-developer/answer/10787469)
is exempt from the Data safety form; closed, open and production tracks are not.
Privacy and other applicable policy obligations still need review.

Use an existing or newly verified Play Console account, opt into Android TV, and
create an internal test in the console. No account credentials or keys are
needed in this repository. For applicable new personal accounts, the
[12 testers / 14 days requirement](https://support.google.com/googleplay/android-developer/answer/14151465)
applies to **closed testing before production access**, not to internal testing.

## How it works

`SettingsActivity` stores settings and checks permissions. `PanelService` runs
as a foreground service, monitors Android activity events, and displays a
non-focusable overlay window only for the Projectivy home activity.
`BootReceiver` attempts to start the enabled panel after the device boots.
The chart is the official embedded TradingView widget in a `WebView`.
