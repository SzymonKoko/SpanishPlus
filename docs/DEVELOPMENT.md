# Build and test

## Requirements

- JDK 17, with `JAVA_HOME` pointing to it.
- Android SDK with platform `android-36` and build-tools `36.0.0`. Set `ANDROID_HOME`, or put `sdk.dir` in an untracked `local.properties`.
- An emulator or device with Android 8.0 (API 26) or newer.

The Gradle wrapper downloads Gradle itself. The first build needs a network connection for dependencies; the app never does.

The commands below are for PowerShell. On macOS or Linux use `./gradlew`.

## Build and check

These are the checks that [CI](CI.md) runs. They build the app and the emulator tests, run the unit tests, and run lint:

```powershell
.\gradlew.bat --continue :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
```

The unit tests also validate the bundled learning content; [CONTENT_FORMAT.md](CONTENT_FORMAT.md) explains the reported problems.

CI also checks the course and the tools that build it (Python 3.11 or newer, no packages needed); see [AUTHORING.md](AUTHORING.md):

```powershell
python tools/content/course.py check; python tools/content/test_course.py; python tools/audio/test_generate_clips.py
```

To count the tests and make sure that they ran (Python 3, no packages needed):

```powershell
python tools/checks/check_test_results.py app/build/test-results/testDebugUnitTest --require BundledCatalogTest
```

The APK is written to `app/build/outputs/apk/debug/`. Reports are in `app/build/reports/`.

## Install and test on an emulator

CI does not run these tests ([why](CI.md#emulator-tests-stay-local)). Run all of them before a PR and after the last code change.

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

To measure the app with a course of the planned size, see [SCALE.md](SCALE.md).

The connected tests uninstall the app when they finish, which also deletes its local data on that device.

If Gradle loses the device, it can end with `BUILD SUCCESSFUL` without running any test. Always check the number afterwards; this fails when no test ran:

```powershell
python tools/checks/check_test_results.py app/build/outputs/androidTest-results/connected
```

It happens when the emulator is connected only to an adb server on another port (`ANDROID_ADB_SERVER_PORT`), because the test runner uses the default one.

Wait until a started emulator is idle, and do not build anything else during the run: an overloaded emulator causes timeouts and missing window focus. If a test fails, find out why before running it again, and mention the failed run in the PR.

A test that needs the content reads it in a property of the test class, `private val catalog = runBlocking { targetApp.contentRepository.catalog() }`, not lazily and not inside a test. After the activity has started, the app may be loading it on the thread that the test blocks, and both would wait forever.

## Check offline behavior

The instrumented tests assert that the app does not request `INTERNET`. To check by hand, turn on airplane mode, force-stop the app, open it again, go through or skip the placement test, visit all five destinations, and do part of a lesson, including a listening exercise. Then force-stop the app and check that the lesson can be continued:

```powershell
adb -s emulator-5554 shell cmd connectivity airplane-mode enable
```

Turn it off again with `disable`.

## Check the look by hand

After a visual change, look at the changed screens in both themes, at 100% and 200% font size, on a small screen, and with the keyboard open. Only do this on an emulator:

```powershell
adb -s emulator-5554 shell "cmd uimode night yes; settings put system font_scale 2.0; wm size 720x1280; wm density 320"
```

Go back to the usual settings when you are done:

```powershell
adb -s emulator-5554 shell "cmd uimode night no; settings put system font_scale 1.0; wm size reset; wm density reset"
```

[DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) lists what to look for.

## Check speech by hand

The tests cannot tell how a clip sounds, whether a recognition service understands anyone, or how a permission dialog looks on a given phone. [AUDIO.md](AUDIO.md) describes the expected behavior. On a phone, check:

1. Clips at both speeds, through the speaker and headphones. Unplug the headphones and receive a call while a dialogue plays.
2. TalkBack on a listening exercise: the play button must not read the hidden text.
3. Speaking practice: refuse the microphone once, refuse it again, open the settings, and allow it.
4. Recognition with Spanish installed offline, and without it in airplane mode.
5. A phone without a Spanish voice: settings must say so, and lessons must work the same.

To see the permission dialog again on the emulator:

```powershell
adb -s emulator-5554 shell "pm revoke io.github.szymonkoko.spanishplus android.permission.RECORD_AUDIO; pm clear-permission-flags io.github.szymonkoko.spanishplus android.permission.RECORD_AUDIO user-set user-fixed"
```

To see reviews that become due later, a new daily goal, or the return after a break ([MOTIVATION.md](MOTIVATION.md)), finish a part of a lesson and move the emulator's date forward. Only do this on an emulator:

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
