# Switchback

An open-source trail discovery and hiking app: find trails nearby, see them on a map, read the
details and elevation profile, record your hike with GPS, and keep your favourites.
Android first (Kotlin + Jetpack Compose), with a SwiftUI iOS app.

Works offline on first run with a bundled sample dataset; no API keys needed.

> This README is being written as the app is built. See [AGENTS.md](AGENTS.md) for the layout.

## Build (Android)

```sh
git clone https://github.com/HiveCodes/switchback
cd switchback/android
./gradlew installDebug
```

You need JDK 17 and the Android SDK. `compileSdk` is 37.2, `minSdk` is 26. Gradle downloads the
missing SDK platform and build-tools itself once the SDK licences are accepted
(`sdkmanager --licenses`). The first build takes a few minutes.

## Run it on an emulator

### 1. Set up an emulator on your computer

With Android Studio: open **Device Manager**, choose **Create device**, pick a phone (for example
Pixel 8) and the **API 36** system image (Google APIs). Use the arm64 image on an Apple silicon
Mac and the x86_64 image elsewhere. Then press **Start**.

Or from the command line, with the [Android command-line tools](https://developer.android.com/studio#command-line-tools-only)
installed (use `x86_64` instead of `arm64-v8a` on an Intel or AMD computer):

```sh
sdkmanager "platform-tools" "emulator" "system-images;android-36;google_apis;arm64-v8a"
avdmanager create avd -n switchback -k "system-images;android-36;google_apis;arm64-v8a" -d pixel_8
emulator -avd switchback
```

Check that it is up with `adb devices`; the emulator shows as `emulator-5554`. Install and start
the app by hand with:

```sh
cd android
./gradlew installDebug
adb shell am start -n app.switchback/.MainActivity
```

### 2. Let Hive build and run it for you

[Hive](https://hive.codes) can drive the emulator on your computer. It clones this repository
into its own session, installs the JDK and Android SDK there, builds the debug APK, installs it
on your emulator, starts it and sends back a screenshot and any logcat errors. This is the same
flow the rest of this README describes by hand.

1. **Turn on device access.** In Hive, open **Settings → Experimental** and switch on
   **Android devices**.
2. **Connect your computer to Hive.** Open **Settings → Computers**, choose **Connect this
   computer**, then **Create installer command**, and run the command it shows in Terminal (Mac
   and Linux) or PowerShell (Windows). It installs Hive Host, a small background service. The code
   in the command works once, for ten minutes. Details:
   [Run workers on your computer](https://hive.codes/docs/computer/your-computer.md).
3. **Make sure Hive Host can find adb.** Hive Host uses the `adb` from the Android SDK it finds in
   `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `~/Library/Android/sdk` or `~/Android/Sdk`. Android Studio
   installs the SDK to one of these. Start your emulator before the next step; emulators show up
   whether or not an adb server is already running.
4. **Add the emulator.** In **Settings → Computers → Android devices**, choose **Through your
   computer** and **Add** the emulator.
5. **Start a session on this repository.** Launch a Hive worker on
   `https://github.com/HiveCodes/switchback` with a goal such as:

   > Build the Android debug app, install it on my emulator, launch it and attach a screenshot.
   > Report any build warnings or logcat errors at launch.

   Hive clones the repository for you. The worker runs its Android toolchain setup first, which
   installs JDK 17 and the SDK packages the project needs.
6. **Attach the emulator to the session.** In the session's **Preview** tab, open the device view
   and **Attach** the emulator. An emulator is attached to one session at a time, and the device
   view stays live so you can tap and type in it as well.

The worker then runs `./gradlew assembleDebug` in `android/`, installs
`app/build/outputs/apk/debug/app-debug.apk` and launches `app.switchback/.MainActivity`. The emulator
and your own settings are left alone apart from the app install.

More about devices in Hive: [Android and iOS devices](https://hive.codes/docs/computer/devices.md).

## Licence

MIT, see [LICENSE](LICENSE). Trail data © OpenStreetMap contributors (ODbL).
