# FlipDroid

Run Danger's Hiptop SDK 3.4 software on an ARM64 Android device. This is an unofficial offline **SDK preview**. System Info identifies the device as a simulator and reports Danger OS v0.0. The 3.4 label refers to the SDK. This does not boot a retail Sidekick ROM.

![Jump screen on Retroid Pocket Nova](docs/home.png)

The app launches a local ARM64 OpenJDK 8 process. Danger's unmodified library and simulator JARs supply the applications and draw the display. Cacio provides the Java desktop graphics toolkit. FlipDroid crops the 240 × 160 LCD, passes wheel and button events to Danger's handlers and provides an empty clipboard. There is no CPU emulator, virtualized PC, guest kernel, network permission or root requirement. Java runs on a JVM.

## Set up

You need an ARM64 device running Android 9 or newer and a computer with Python 3.10+ and the JDK 8 unpack200 tool. Development used Linux, Temurin 8u514 and Python 3.12. Use only software you have permission to use.

1. Install the [release APK](https://github.com/xXJSONDeruloXx/FlipDroid/releases/tag/v0.1.0).
2. Download the source ZIP for the same release and extract it. In that directory, provide your [Hiptop SDK archive](https://archive.org/details/hiptop_sdk) and the [gladiolus PojavLauncher APK](https://github.com/PojavLauncherTeam/PojavLauncher/releases/tag/gladiolus). The APK is read as an archive. You don't need to install it.
3. Run the following command, substituting your own unpack200 path.

```sh
python3 pack.py PojavLauncher.apk hiptop_sdk.zip --unpack /path/to/jdk8/bin/unpack200
```

4. Copy Sidekick.zip to the device. Open FlipDroid and choose **Import Sidekick.zip**. The app checks every component against the release manifest before the first launch. Allow 250 MB free. Keep the ZIP private.

## Controls and tests

Use ▲ and ▼ to roll the wheel, Select to press it, Jump to return home and Menu for options. Flip opens and closes the keyboard hinge. Stop terminates the runtime immediately. Use Android app storage settings to reset all data. The display itself is view-only.

On a Retroid Pocket Nova, tested import, startup, wheel navigation, Planning → Calendar, Menu → Settings → System Info, Flip, Jump, app switching and relaunch. These captures are from the device.

![System information](docs/system.png)
![Calendar](docs/calendar.png)

The SDK uses a simulated clock, SIM and modem. The SMS inbox can remain on Loading Messages. IM startup reported an error. No calling, carrier service or cloud sync. Physical keyboard and gamepad support is experimental. Other devices, persistence and every bundled application have not been verified.

## Build

Use PowerShell 7.4+, JDK 17 or newer, Android SDK platform 35, Build Tools 36.0.0 and NDK 27.3.13750724 on Windows. Set ANDROID_HOME and run `./build.ps1`. The output is `out/FlipDroid.apk`. A local signing key is generated under LocalAppData. The app builds without any vendor code. Keep the bundled checksums file unchanged for this version.

The signed APK contains the Android shell, bridge, native launcher, clipboard adapter and checksums. The user supplies all runtime binaries and vendor software. FlipDroid is GPL-2.0-only. Third-party software retains its own terms. Thanks to the [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) and OpenJDK developers.
