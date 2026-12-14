# Notification Reader

An Android app that reads your notifications out loud. For incoming calls it says who is calling and repeats until you answer.

- Pick which apps are read aloud (all installed apps are listed with a switch)
- Says only the app and the sender, for example "WhatsApp message from John"
- Language, voice, speed and volume pickers, with a test button
- Headphones-only mode and quiet hours (calls can still be announced)

## Getting the APK

Every push to `main` builds a signed APK and publishes it under **Releases** as `NotificationReader.apk`.
Download it on the phone and install it. Because every build is signed with the same key, new versions install over the old one.

## Signing key (one-time setup)

The signing key is stored encrypted in `release.jks.enc`. Add one repository secret named `KEY_PASSPHRASE`
(Settings > Secrets and variables > Actions) with the passphrase that unlocks it. Keep a backup of the key file and the passphrase.
