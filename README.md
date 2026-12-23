# Palabas

![Palabas](docs/banner.png)

An Android TV app that plays Google Drive videos sent from your phone. *Palabas* is Tagalog for a show.

1. Open Palabas on the TV. It shows a QR code.
2. Scan it with a phone on the same network. The page that opens is served by the TV itself.
3. Paste one or more Google Drive links and tap **Play on TV** or **Add to queue**.

The videos must be shared as "Anyone with the link". There is no sign-in, and folders are not supported.
The TV plays the original file, so it needs to support the video's format.

## Install

Needs Android TV 8 or newer. Either sideload the APK from [Releases](../../releases), or add this repo to an F-Droid client:

    https://registry.aktivesolutions.com/repo?fingerprint=90A043263B2788E17BD12B9DAA12BDF2241912918A7B57DCBFCE7BA6EFF6132C

From 1.0.1 on, the app checks that repo itself and offers new versions on the QR screen. Android asks before installing.

## Remote

OK pauses. Left and right seek; hold to go faster. Back returns to the QR code and keeps the queue.
Next skips to the next video in the queue.

## Code

Paths are under `app/src/main/java/com/aktivesolutions/palabas/`.

- `drive/DriveSource.kt`: finds a file's download address. Google does not document it, so look here first if playback breaks.
- `phone/PhoneServer.kt`: serves `assets/phone.html` on port 8765 while the app is open. The address contains a random key.
- `Screening.kt`: what is on and what follows.
- `update/`: self-update. Checks the repo's signing key and the APK's SHA-256.
- `targetSdk` stays at 36: 37 needs the ACCESS_LOCAL_NETWORK permission prompt before phones can connect.
- Icon and banner: `java tools/Marquee.java app/src/main/res/font/barlow_condensed_bold.ttf <banner.png> <icon.png>`.

## Build

    ./gradlew testDebugUnitTest assembleRelease

Needs JDK 21 and Android SDK 37. The release APK is unsigned unless the `PALABAS_RELEASE_*` Gradle properties are set
(see `app/build.gradle.kts`). Bump `versionCode` and `versionName` for each release.

The Barlow font is under the SIL Open Font License (`OFL-Barlow.txt`).
