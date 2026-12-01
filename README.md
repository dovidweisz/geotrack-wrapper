# GeoTrack Parent for Android

GeoTrack Parent opens the GeoTrack school bus tracking portal in an Android WebView and helps parents sign in with their registered phone number and an SMS verification code.

## Install and sign in

1. Install the APK on a device running Android 8.0 (API 26) or newer. Check [GitHub Releases](https://github.com/dovidweisz/geotrack-wrapper/releases) for published APKs.
2. Open **GeoTrack Parent**. In **Settings**, enter the phone number registered with GeoTrack.
3. Tap **Open tracker** to start sign-in. Tap **Use code** to enter the SMS verification code manually. For automatic code entry, configure the GeoTrack SMS sender in **Settings** and grant the app permission to receive SMS.

## Source

The Android package is `dev.geotrack.wrapper`. The manifest targets Android API 34.

- [AndroidManifest.xml](AndroidManifest.xml) defines the app, permissions, and supported Android versions.
- [MainActivity.java](src/dev/geotrack/wrapper/MainActivity.java) hosts the portal and handles sign-in.
- [assets/login.js](assets/login.js) fills in the portal's sign-in form.
- [res/](res/) holds Android resources.

The repository contains the Android source and resources. Build configuration and signing keys are managed separately. Use the original signing key when building an update for an existing install.

## Ride tracking plan

The current wrapper displays the GeoTrack portal. Automatic logging for assigned morning and afternoon rides, comparison against a 45-minute benchmark, and CSV export are described in the [tracking plan](TRACKING_PLAN.md).
