# AntiHB

A private, offline Android journal for food, drinks and heartburn. Record times, descriptions, sizes and optional camera photos; explore daily counts and a pinch-zoomable timeline; edit or delete entries; and back up everything to a file.

**Requires Android 12 or later. No account, server or internet connection is needed.**

## Install on your phone

The installable test APK is [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk). Build it using the [build instructions](#build-and-test) below; generated APKs are not committed to Git. It appears on the phone as **AntiHB (test)**. This is a working application, not a navigation demo. The owner chose a test APK for now; a permanent owner-signed release is a separate step.

### Option A: Install over USB from your Mac

1. Connect the phone with a **data-capable** USB cable and unlock it.
2. On the phone, enable **Developer options** by tapping **Build number** seven times in Settings > About phone (the exact menus depend on the manufacturer).
3. Enable **USB debugging** in Developer options.
4. Open Terminal in this project folder and run:

   ```sh
   ADB="$HOME/Library/Android/sdk/platform-tools/adb"
   "$ADB" devices
   ```

5. Accept the USB debugging prompt on the phone **only if it is your own trusted computer**. Run the command again; the phone should be listed as `device`, not `unauthorized`.
6. Install the APK:

   ```sh
   "$ADB" -d install -r app/build/outputs/apk/debug/app-debug.apk
   ```

7. Open **AntiHB (test)** on the phone. You can turn USB debugging off again; the app does not need it to run.

`-d` targets a physical phone rather than a running emulator. If several phones are attached, replace `-d` with `-s YOUR_DEVICE_SERIAL`.

### Option B: Copy the APK and open it on the phone

1. Connect and unlock the phone, then choose **File transfer / Android Auto** for the USB connection.
2. Copy [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk) into the phone's **Download** folder.
   - Windows normally exposes the phone in File Explorer.
   - On a Mac, Finder does not browse Android MTP storage directly. Use an Android-compatible USB file-transfer utility, or use ADB after the setup in Option A:

     ```sh
     "$HOME/Library/Android/sdk/platform-tools/adb" -d push \
       app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/AntiHB.apk
     ```

3. Open **Files** on the phone, open **Downloads**, and tap the APK.
4. If prompted, allow **Install unknown apps** for that Files application, then select **Install**. You can revoke that permission afterward.
5. Open **AntiHB (test)**.

Do not install the Android test-runner APK or the unsigned release APK. The file to install now is **app-debug.apk**.

### Option C: Install over USB from Windows

1. Follow the [Windows build instructions](#windows-powershell) to install the Android SDK Platform-Tools and build the APK.
2. Connect the phone with a **data-capable** USB cable and unlock it.
3. On the phone, enable **Developer options** by tapping **Build number** seven times in Settings > About phone (menus vary by manufacturer), then enable **USB debugging**.
4. Open **PowerShell** in the project folder and run:

   ```powershell
   $ADB = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $ADB devices
   ```

   If your SDK is installed elsewhere, change `$ADB` to that SDK's `platform-tools\adb.exe` path.

5. Accept the USB debugging prompt on the phone **only if it is your own trusted computer**. Run `& $ADB devices` again; the phone should be listed as `device`, not `unauthorized`.
6. Install the APK:

   ```powershell
   & $ADB -d install -r ".\app\build\outputs\apk\debug\app-debug.apk"
   ```

7. Open **AntiHB (test)** on the phone. You can turn USB debugging off again afterward; the app works without it.

If the phone is not listed, check the cable and USB mode, and install the manufacturer's Windows USB driver if required. `-d` selects a physical phone; if several phones are attached, replace it with `-s YOUR_DEVICE_SERIAL`.

If Android reports a signing-certificate mismatch, use an APK signed with the original installation's key. **Do not uninstall the existing app to bypass the error**, because that deletes its journal data.

## First use

- **Add data** > **Add food**, **Add drinks** or **Add heartburn**.
- Choose **Now** or **Select date and time**. Times use minute precision and the phone's current time zone; dates are `dd.MM.yyyy` and times are 24-hour.
- Food and drinks need a description. Size and camera photo are optional.
- Heartburn needs a severity from 1 to 10. Leave the end unset for an ongoing attack. **End heartburn** then appears on Home.
- **Dashboard** > **Heartburn cadence** or **Hybrid cadence**. Swipe the daily chart and tap any bar, including zero, to open a day.
- Drag the timeline to scroll; pinch or use its zoom buttons to zoom. Nearby entries open a chooser. Every entry is also in the chronological list below.
- Open an entry to edit or delete it. Editing a photo offers **Retake** and **Remove**.

The app records information for exploration, not medical diagnosis or proof that a particular food caused an attack.

## Keep a backup

1. Open **Backup and restore** > **Create backup**.
2. Choose **Downloads**, keep the suggested ZIP filename, and save it.
3. Check the success message, including any photos that could not be included.
4. Copy the file to your computer over USB. With ADB:

   ```sh
   "$HOME/Library/Android/sdk/platform-tools/adb" -d pull \
     /sdcard/Download/antihb-backup-YYYYMMDD-HHmm.zip "$HOME/Downloads/"
   ```

5. To restore, copy it back to the phone:

   ```sh
   "$HOME/Library/Android/sdk/platform-tools/adb" -d push \
     "$HOME/Downloads/antihb-backup-YYYYMMDD-HHmm.zip" /sdcard/Download/
   ```

6. In the app, select **Restore backup**, choose the ZIP and review the confirmation. **Restoring replaces all current entries and photos; it does not merge them.**

Replace the example filename with the actual one. The backup is **not encrypted** and contains personal records and photos. Keep it private. There is no automatic cloud backup. Uninstalling the app or losing the phone without a manual backup loses the data.

## Updates and build variants

- Back up before updating, and install with `adb install -r` or by opening the newer APK. **Do not uninstall first.**
- Test builds use `com.antihb.debug`; permanent releases use `com.antihb`. They are separate applications with separate data. To move from the test build to a release, create a backup in the test app and restore it in the release app.
- A test build is debuggable. Keep USB debugging disabled when not using it, and do not share the development signing key. Keep the same local debug key for future test updates; a differently signed APK cannot update an existing installation.
- An owner-signed permanent release and physical-phone acceptance are still pending. See [Installation.md](./documentation/Installation.md).

## Build and test

The project includes Gradle launchers for **Windows and macOS/Linux**; a separate Gradle installation is not needed. Use JDK 21, the Android SDK and SDK platform 35. Set `sdk.dir` in the ignored local properties file to your own SDK path, or set `ANDROID_HOME` as shown below. Never copy another computer's local properties file.

### Windows (PowerShell)

1. Install **Git for Windows**, a **JDK 21** distribution (for example Eclipse Temurin), and **Android Studio**.
2. In Android Studio's **SDK Manager**, install:
   - **Android SDK Platform 35** under SDK Platforms.
   - **Android SDK Build-Tools 34.0.0** under SDK Tools > Show Package Details (the pinned Android Gradle Plugin uses this version).
   - **Android SDK Platform-Tools** for phone installation.
   Accept the SDK licenses when prompted. Note the **Android SDK Location** shown in SDK Manager; its usual value is `%LOCALAPPDATA%\Android\Sdk`.
3. Open PowerShell and clone the project:

   ```powershell
   git clone https://github.com/zvezdanprotic-capgemini/gridhb.git
   Set-Location gridhb
   ```

4. Configure this PowerShell session. **Replace the JDK example with your actual JDK installation folder**, and adjust the SDK path if yours differs:

   ```powershell
   $env:JAVA_HOME = "C:\path\to\jdk-21"
   $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
   & "$env:JAVA_HOME\bin\java.exe" -version
   .\gradlew.bat --version
   ```

   Check that Java and the Gradle launcher report JDK 21. These environment settings last only for this terminal session.

5. Build the APK and run the checks that do not need a phone or emulator:

   ```powershell
   .\gradlew.bat :app:assembleDebug
   .\gradlew.bat :app:testDebugUnitTest :app:lintDebug
   ```

   The installable file is `app\build\outputs\apk\debug\app-debug.apk`. The first build needs internet access to download Gradle and dependencies.

6. To run instrumented tests, use Android Studio's **Device Manager** to create and start an **Android 12 / API 31** emulator. Install a system image compatible with your Windows CPU (normally **x86_64** on Intel/AMD PCs, not the Mac's ARM64 image). Then run:

   ```powershell
   .\gradlew.bat :app:connectedDebugAndroidTest
   ```

   Use an isolated emulator with synthetic data, not a phone installation holding records you need.

7. To install on your physical phone, enable USB debugging, connect and unlock it, then accept the trusted-computer prompt:

   ```powershell
   & "$env:ANDROID_HOME\platform-tools\adb.exe" devices
   & "$env:ANDROID_HOME\platform-tools\adb.exe" -d install -r ".\app\build\outputs\apk\debug\app-debug.apk"
   ```

   Some phones require the manufacturer's Windows USB driver. If the phone is missing from `adb devices`, check the driver, cable and USB mode. Alternatively, copy the APK to the phone's Downloads folder using File Explorer and follow [Option B](#option-b-copy-the-apk-and-open-it-on-the-phone).

**Signing on another computer:** Windows normally generates its own debug signing key. An APK signed with that key cannot update a Mac-built test installation signed with a different key. Use the original signing key through a secure local setup, or install an APK built by the original signing computer. **Do not uninstall the existing app to bypass a signature error**; its journal data would be deleted.

You can also open the project folder directly in Android Studio on Windows. Set its **Gradle JDK** to JDK 21 and let it synchronize the project.

### macOS

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
# With an emulator or an isolated test device connected:
./gradlew :app:connectedDebugAndroidTest
```

On Linux, use the same `./gradlew` commands, with `JAVA_HOME` pointing to your JDK 21 installation and `ANDROID_HOME` to your Android SDK location (often `$HOME/Android/Sdk`).

The build downloads development dependencies; the installed app itself works offline. Automated tests use synthetic data and the test application ID. Do not run instrumentation against a test installation containing records you want to keep.

## Verification and documentation

The app has been built and exercised on macOS with an Android 12 emulator, including camera capture, actual Android file-picker backup and restore, pinch zoom, validation, editing and deletion. The Windows instructions use the included Windows Gradle wrapper; execution on a Windows machine has not yet been verified. This does **not** substitute for checking your physical phone's camera, installation, USB transfer or accessibility.

- [Business requirements](./documentation/BusinessRequirements.md)
- [Architecture](./documentation/ArchitectureDesign.md)
- [Implementation plan and progress](./documentation/ImplementationPlan.md)
- [Test cases and execution evidence](./documentation/TestCases.md)
- [Detailed installation, signing and recovery guide](./documentation/Installation.md)
