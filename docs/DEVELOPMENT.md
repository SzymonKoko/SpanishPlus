# Build and test

## Requirements

- JDK 17, with `JAVA_HOME` pointing to it.
- Android SDK with platform `android-36` and build-tools `36.0.0`. Set `ANDROID_HOME`, or put `sdk.dir` in an untracked `local.properties`.
- An emulator or device with Android 8.0 (API 26) or newer.

The Gradle wrapper downloads Gradle itself. The first build needs a network connection for dependencies; the app never does.

The commands below are for PowerShell. On macOS or Linux use `./gradlew`.

## Build and check

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

The unit tests also validate the bundled learning content; [CONTENT_FORMAT.md](CONTENT_FORMAT.md) explains the reported problems.

The APK is written to `app/build/outputs/apk/debug/`. Reports are in `app/build/reports/`.

## Install and test on an emulator

Gradle installs on **every** attached device unless `ANDROID_SERIAL` is set. If a phone is also connected, select the emulator first (`adb devices` lists serials; `adb` is in `platform-tools` in the Android SDK):

```powershell
$env:ANDROID_SERIAL = "emulator-5554"
```

```powershell
.\gradlew.bat :app:installDebug
```

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

The connected tests uninstall the app when they finish, which also deletes its local data on that device.

## Check offline behavior

The instrumented tests assert that the app does not request `INTERNET`. To check by hand, turn on airplane mode, force-stop the app, open it again, go through or skip the placement test, visit all five destinations, and do part of a lesson. Then force-stop the app and check that the lesson can be continued:

```powershell
adb -s emulator-5554 shell cmd connectivity airplane-mode enable
```

Turn it off again with `disable`.

To see reviews that become due later, finish a part of a lesson and move the emulator's date forward. Only do this on an emulator:

```powershell
adb -s emulator-5554 shell "settings put global auto_time 0; cmd alarm set-time $([DateTimeOffset]::Now.AddDays(1).ToUnixTimeMilliseconds())"
```

Afterwards return to the real time:

```powershell
adb -s emulator-5554 shell "cmd alarm set-time $([DateTimeOffset]::Now.ToUnixTimeMilliseconds()); settings put global auto_time 1"
```

To see the first launch again, clear the app's data. This deletes all progress on that device:

```powershell
adb -s emulator-5554 shell pm clear io.github.szymonkoko.spanishplus
```
