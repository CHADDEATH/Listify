# Listify Signing Key Information

> [!CAUTION]
> **KEEP THIS KEYSTORE AND PASSWORD PRIVATE.** Never commit them to a public repository or share them.
> Always use this **exact same keystore** for every future update to Listify so Android recognizes updates cleanly without forcing uninstall.

## Keystore Details
- **File:** `Project_Notes/listify-release-key.jks`
- **Password file (local only):** `Project_Notes/.keystore_pass`
- **Alias:** `listify_release`
- **Algorithm:** RSA 2048-bit (`SHA256withRSA`)
- **Validity:** 10,000 days
- **Package Name:** `com.listify.musicplayer`

## Backup Reminder
Copy both `listify-release-key.jks` and `.keystore_pass` to an encrypted USB drive or personal password manager / offline backup. If lost, future APKs signed with a different key cannot update an existing installation of Listify.

## Manual Verification Command
```powershell
& "C:\Users\bilal\AndroidBuildEnv\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs "Build\APK\Listify.apk"
```
