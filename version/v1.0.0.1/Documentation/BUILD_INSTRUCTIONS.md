# Build & Installation Instructions

## Prerequisites
- **JDK:** 17 (verified with Temurin OpenJDK `17.0.10` at `C:\Users\bilal\AndroidBuildEnv\jdk-17`)
- **Android SDK:** Platform 35, Build-Tools `35.0.0` (configured in `Listify/local.properties`)
- **Gradle:** Wrapper `8.7` (bundled in `Listify/gradle/wrapper/`)

## Android Studio
1. Open `Listify/` in Android Studio.
2. Ensure Gradle JDK is set to JDK 17.
3. Run **Sync Project with Gradle Files**.
4. Build **Debug** or **Release** APK from the Build menu.

## Command Line (PowerShell)
```powershell
$env:JAVA_HOME = "C:\Users\bilal\AndroidBuildEnv\jdk-17"
$env:ANDROID_HOME = "C:\Users\bilal\AndroidBuildEnv"
cd "c:\Users\bilal\OneDrive\Desktop\Vibe Coding Projects\1 Music app\Listify"
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
```

## Signing
Release APKs are signed with `Project_Notes/listify-release-key.jks` (alias `listify_release`, RSA 2048-bit). **Back up this keystore and `Project_Notes/.keystore_pass` safely** so future updates install smoothly over existing versions.

## Outputs
- **Signed Release APK (install this one):** `Build/APK/Listify.apk`
- **Debug APK:** `Build/Debug/Listify-debug.apk`
- **Build Log:** `Build/Debug/build_log.txt`

## Phone Installation
1. Copy `Build/APK/Listify.apk` to your Android phone (USB, Quick Share, etc.).
2. Open the APK from your phone's Files app.
3. Allow "Install unknown apps" for the Files app if prompted.
4. Tap **Install**, then launch **Listify**.
5. On Tecno Camon 40 Pro / HiOS: set Battery optimization to *Unrestricted* for uninterrupted screen-off playback.
