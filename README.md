<p align="center">
  <img src="app/src/main/res/drawable-nodpi/about_logo.png" alt="HyperLPA icon" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <strong>English</strong> ·
  <a href="readme/zh-Hans.md">简体中文</a> ·
  <a href="readme/zh-Hant.md">繁體中文</a> ·
  <a href="readme/ja.md">日本語</a> ·
  <a href="readme/ko.md">한국어</a> ·
  <a href="readme/de.md">Deutsch</a> ·
  <a href="readme/es.md">Español</a> ·
  <a href="readme/fr.md">Français</a> ·
  <a href="readme/pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  A native Android Local Profile Assistant for managing eSIM profiles through compatible eUICC readers.
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Android checks"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="GPL-3.0 license"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="GitHub release"></a>
</p>

Manage eSIM profiles, download new plans, and switch between them in a Miuix interface.
Connect through a compatible phone, USB or Bluetooth reader, or a paired Android device.

---

## Screenshots

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Profiles</th>
      <th width="33%" align="center">Details</th>
      <th width="33%" align="center">Add eSIM</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="screenshots/en/profiles.webp"><img src="screenshots/en/profiles.webp" alt="Profiles"></a></td>
      <td align="center"><a href="screenshots/en/profile-details.webp"><img src="screenshots/en/profile-details.webp" alt="Profile details"></a></td>
      <td align="center"><a href="screenshots/en/download.webp"><img src="screenshots/en/download.webp" alt="Download confirmation"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Appearance</th>
      <th width="33%" align="center">Settings</th>
      <th width="33%" align="center">Dark mode</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="screenshots/en/appearance.webp"><img src="screenshots/en/appearance.webp" alt="Appearance editor"></a></td>
      <td align="center"><a href="screenshots/en/settings.webp"><img src="screenshots/en/settings.webp" alt="Settings"></a></td>
      <td align="center"><a href="screenshots/en/profiles-dark.webp"><img src="screenshots/en/profiles-dark.webp" alt="Profiles in dark mode"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Alerts</th>
      <th width="33%" align="center">Tools</th>
      <th width="33%" align="center">Onboarding</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="screenshots/en/notifications.webp"><img src="screenshots/en/notifications.webp" alt="Notifications"></a></td>
      <td align="center"><a href="screenshots/en/tools.webp"><img src="screenshots/en/tools.webp" alt="Tools"></a></td>
      <td align="center"><a href="screenshots/en/onboarding.webp"><img src="screenshots/en/onboarding.webp" alt="Onboarding"></a></td>
    </tr>
  </tbody>
</table>

</div>

Screenshots show HyperLPA v0.1.8 with Miuix OS4 Glass and the floating bottom bar.
Profiles, identifiers, and messages are fictional. Carrier names are illustrative
and do not imply affiliation.

---

## Get started

Requires Android 13 or newer, a compatible eUICC, and a supported reader.

1. Download **`app-arm64-v8a-release.apk`** from [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) for most modern phones and tablets.
2. Open **Settings → eUICC readers**, enable your reader backend, and discover readers.
3. Select your reader, then download a profile using your operator's activation code or QR code.

> [!IMPORTANT]
> A phone having an eSIM does not guarantee access. Hardware, firmware, Android
> privileges, and the card's APK signing allowlist determine which readers work.
> The standard APK uses the public [9eSIM Community Key](https://github.com/9esim/9eSIMCommunityKey).

Reader backends include Android OMAPI, NBridge / OTBridge, USB CCID,
Bluetooth LE, and RemoCard v2. Privileged telephony is available in source builds
for system integrations with the required Android permissions. For Bluetooth, pair your reader
in Android settings first and grant Nearby devices permission.

Other release APKs support older ARM devices and x86 emulators. Use the ABI that
matches your device and check the download against the release's `SHA256SUMS`.

In HyperLPA, open **Settings → Language** to choose a language or follow Android's language setting.
On the web dashboard, use the **Language** menu or follow your browser language.
Both support English, Spanish, Simplified Chinese, Traditional Chinese, French,
German, Japanese, Korean, and Brazilian Portuguese.
Strings without a translation appear in English.

## Features

- Enable, disable, rename, delete, and organise profiles with tags, reminders, and provider artwork.
- Download from activation codes, QR codes, or `lpa:` links, with batch queues and foreground progress.
- Inspect eUICC storage, compatibility status, and profile details, process pending notifications, and view operation history.
- Manage readers on paired Android devices and view shared phone notifications through an encrypted relay.
- Customise light, dark, or system themes, Monet palettes, effects, and card layouts in a live zoom-out Appearance editor.
- Back up settings and profile metadata with password encryption, search settings inline, and export redacted support reports. Installed eSIM profiles stay on the card.

## Remote access

Pair Android devices through the [encrypted relay](relay/README.md) to manage
their readers and view shared phone notifications. A [web dashboard](web/README.md)
is also available. Notification sharing requires Android notification access and
explicit permission for each paired viewer.

## Privacy

HyperLPA stores settings and profile metadata locally. Optional artwork and size
references use third-party services; icon requests can reveal your IP address
and operator. HyperLPA does not upload installation reports.

## Build from source

Requires Java 21, Android SDK 37, and NDK `29.0.14206865`.

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

Debug APKs are written to `app/build/outputs/apk/debug/`.

## Credits

[OpenEUICC](https://github.com/estkme-group/openeuicc) and
[lpac](https://github.com/estkme-group/lpac) provide the LPA engine.
[NekokoLPA2](https://github.com/iebb/NekokoLPA2) informed reader support,
operator-icon lookup, and profile-size predictions, including the optional
profile-size reference database. Carrier artwork comes from
[operator-icons](https://operator-icons.pages.dev/).
The interface uses [Miuix](https://github.com/compose-miuix-ui/miuix), with About
screen and UI references from [Mishka](https://github.com/YuKongA/Mishka).
Onboarding controls and welcome visuals use
[Nexio Schedule](https://github.com/HaoZai000/NexioSchedule),
[NexioUI](https://github.com/HaoZai000/NexioUI), and
[SoftGlass](https://github.com/HaoZai000/SoftGlass).

## Contributing

Report bugs or suggest changes in the [issue tracker](https://github.com/FreeTeaspoon/HyperLPA/issues).
Include your reader backend, Android version, device model, and a redacted support
report when useful. Never post activation codes, eUICC identifiers, or credentials.

When preparing a release, add a Markdown file named after the tag in
[`.github/release-notes/`](.github/release-notes/). List what users will notice,
including new features and fixes. GitHub publishes that file as the release notes.

HyperLPA uses Kotlin, Jetpack Compose, [HyperKit](https://github.com/FreeTeaspoon/HyperKit),
Miuix and `lpac-jni`. The versioned HyperKit binaries and sources in `ui-packages/`
let the app build without a separate library checkout. Gradle resolves Miuix
through the pinned submodule to retain the app's keyboard, navigation and
rendering fixes.
Licensed under [GPL-3.0](LICENSE). See [NOTICE](NOTICE) for third-party attribution.
