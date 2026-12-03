# Installation, Updates and Recovery

## Current deliverable

The owner requested an installable test APK for now. Use [app-debug.apk](../app/build/outputs/apk/debug/app-debug.apk), displayed as **AntiHB (test)**, application ID `com.antihb.debug`. It is signed by the local Android development key and runs on Android 12/API 31 or later.

The root [README](../README.md) contains step-by-step USB installation, copying the APK to Downloads, allowing installation from Files, first use, and USB backup and restore instructions.

The release build produces [app-release-unsigned.apk](../app/build/outputs/apk/release/app-release-unsigned.apk) when no owner key is configured. **That unsigned file cannot be installed.** Do not rename it to make it appear signed.

## Tooling

- JDK 21; Android Studio can also open this project.
- Included Gradle 8.9 wrapper; Android Gradle Plugin 8.7.3; pinned dependencies in the version catalog.
- SDK platform 35; minimum runtime API 31; platform-tools for `adb`.
- For tests: an isolated Android 12 emulator with a camera. On this Mac the created AVD is `AntiHB_Test_API31`.
- Set the SDK path in the ignored local properties file. Do not commit machine paths, signing keys or passwords.

For Windows prerequisites, PowerShell environment setup, builds, tests and USB installation, follow [Windows (PowerShell) in the README](../README.md#windows-powershell). The commands below use macOS shell syntax.

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Emulator:

```sh
"$ANDROID_HOME/emulator/emulator" -avd AntiHB_Test_API31
# Run in another terminal after it boots:
./gradlew :app:connectedDebugAndroidTest
```

Use synthetic records only. The test runner installs and removes test applications; do not use a phone installation holding records you need for this command.

## Permanent release signing (deferred by the owner)

Create one key **outside this repository** and keep a separate, secure backup of it and its passwords. Losing the key prevents installing updates over the existing release app. Never send passwords in chat or commit them.

Example key creation, run locally by the owner:

```sh
mkdir -p "$HOME/.antihb"
chmod 700 "$HOME/.antihb"
keytool -genkeypair \
  -keystore "$HOME/.antihb/antihb-release.jks" \
  -alias antihb -keyalg RSA -keysize 3072 -validity 10000 \
  -dname "CN=AntiHB"
```

The tool prompts for a password. Do not put that password on the command line.

### Sign an unsigned APK with a secure interactive prompt

```sh
./gradlew :app:assembleRelease
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign \
  --ks "$HOME/.antihb/antihb-release.jks" --ks-key-alias antihb \
  --out app/build/outputs/apk/release/AntiHB-release.apk \
  app/build/outputs/apk/release/app-release-unsigned.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose \
  app/build/outputs/apk/release/AntiHB-release.apk
```

Enter signing passwords only into the local secure prompt.

Alternatively, the Gradle release signing configuration reads `ANTIHB_KEYSTORE`, `ANTIHB_KEY_ALIAS`, `ANTIHB_STORE_PASSWORD` and `ANTIHB_KEY_PASSWORD` from the process environment. Supply those through a local secret manager, not committed files or literal shell-history commands.

Install the verified signed APK:

```sh
"$ANDROID_HOME/platform-tools/adb" -d install -r \
  app/build/outputs/apk/release/AntiHB-release.apk
```

The permanent release ID is `com.antihb`. It installs beside the test app. To move records, manually back up in **AntiHB (test)** and restore in **AntiHB**. Verify the restored entries and photos before removing anything.

## Updates

1. Create a manual backup and copy it to a computer.
2. Increase the release version code for the next release.
3. Build and sign with the same application ID and original key.
4. Install over the existing app using `adb install -r` or Android's package installer.
5. Check existing entries and photos. Never uninstall or clear app data as an update procedure.

If Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the signing certificate does not match. Stop and locate the original signing key; do not clear data or uninstall to make the error disappear.

## Backups and recovery

- The app writes a ZIP through Android's file picker. It contains a versioned manifest, every entry and readable private photos.
- The result reports the actual filename and omitted photo count. A missing or unreadable photo is omitted with its reference cleared in that backup; the app's original record is unchanged.
- Files are unencrypted. Store them privately and never commit them.
- Copy through USB file transfer, or `adb pull` / `adb push` as shown in the [README](../README.md). Mac Finder does not support Android MTP directly; a compatible file-transfer utility or ADB is required.
- Restore validates and stages the archive before asking to replace existing data. Invalid archives, unsafe paths, newer versions, invalid entries, overlaps and missing photos are rejected.
- Restore replaces records in one database transaction. A failure before commit keeps current data. Post-commit photo-cleanup problems are reported as warnings and retried for unused photos on startup.
- Restore accepts backups up to 512 MiB compressed/staged photo content, 32 MiB of entries JSON, 100,000 entries and 20 MiB per photo. These safety limits are disclosed here so oversized files are not treated as mysterious failures.
- Keep backups reasonably small. Current photos are reduced to a maximum dimension of 1,600 pixels. Pending camera files left by an interrupted process are private and are cleaned after seven days; referenced photos are never removed by that cleanup.
- Android automatic backup and phone-to-phone transfer are excluded. Copying an APK does not copy the journal's data.

## Owner-phone acceptance still required

Before relying on the app for your only copy of records:

1. Install on the Android 12 phone and check larger text, camera permission denial, capture, retake and removal.
2. Save food, drink and an ongoing attack; restart the app and end the attack.
3. Use the app offline, including dashboards and the zoomable timeline.
4. Create a synthetic backup, copy it to the laptop and back, and restore into a disposable test installation.
5. Verify an in-place update with the same signing key retains data.

Do not perform destructive restore/uninstall tests on an installation containing real records without a fresh, verified external backup. Physical camera behavior, USB transfer and cloud/device-transfer exclusion behavior have not been tested on the owner's phone.
