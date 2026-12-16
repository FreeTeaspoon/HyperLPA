<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="HyperLPA-Symbol" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <a href="zh-Hant.md">繁體中文</a> ·
  <a href="ja.md">日本語</a> ·
  <a href="ko.md">한국어</a> ·
  <strong>Deutsch</strong> ·
  <a href="es.md">Español</a> ·
  <a href="fr.md">Français</a> ·
  <a href="pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  Ein nativer Android Local Profile Assistant zur Verwaltung von eSIM-Profilen über kompatible eUICC-Lesegeräte.
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Android-Checks"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="GPL-3.0-Lizenz"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="GitHub-Release"></a>
</p>

Verwalte eSIM-Profile, lade neue Tarife herunter und wechsle in einer Miuix-Oberfläche nahtlos zwischen ihnen.
Verbinde dich über ein kompatibles Smartphone, ein USB- oder Bluetooth-Lesegerät oder ein gekoppeltes Android-Gerät.

---

## Screenshots

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Profile</th>
      <th width="33%" align="center">Details</th>
      <th width="33%" align="center">Profil herunterladen</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/de/profiles.webp"><img src="../screenshots/de/profiles.webp" alt="Profile"></a></td>
      <td align="center"><a href="../screenshots/de/profile-details.webp"><img src="../screenshots/de/profile-details.webp" alt="Profildetails"></a></td>
      <td align="center"><a href="../screenshots/de/download.webp"><img src="../screenshots/de/download.webp" alt="Download-Bestätigung"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Darstellung & Anzeige</th>
      <th width="33%" align="center">Einstellungen</th>
      <th width="33%" align="center">Dunkelmodus</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/de/appearance.webp"><img src="../screenshots/de/appearance.webp" alt="Darstellungs-Editor"></a></td>
      <td align="center"><a href="../screenshots/de/settings.webp"><img src="../screenshots/de/settings.webp" alt="Einstellungen"></a></td>
      <td align="center"><a href="../screenshots/de/profiles-dark.webp"><img src="../screenshots/de/profiles-dark.webp" alt="Profile im Dunkelmodus"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Benachrichtigungen</th>
      <th width="33%" align="center">Werkzeuge</th>
      <th width="33%" align="center">Ersteinrichtung</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/de/notifications.webp"><img src="../screenshots/de/notifications.webp" alt="Benachrichtigungen"></a></td>
      <td align="center"><a href="../screenshots/de/tools.webp"><img src="../screenshots/de/tools.webp" alt="Werkzeuge"></a></td>
      <td align="center"><a href="../screenshots/de/onboarding.webp"><img src="../screenshots/de/onboarding.webp" alt="Ersteinrichtung"></a></td>
    </tr>
  </tbody>
</table>

</div>

Die Screenshots zeigen HyperLPA v0.1.8 mit Miuix OS4 Glass und schwebender Navigationsleiste. Profile, Kennungen und Nachrichten sind fiktiv; Anbieternamen dienen nur der Veranschaulichung und bedeuten keine Partnerschaft.

---

## Erste Schritte

Erfordert Android 13 oder neuer, eine kompatible eUICC und ein unterstütztes Lesegerät.

1. Lade für die meisten modernen Smartphones und Tablets **`app-arm64-v8a-release.apk`** von den [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) herunter.
2. Öffne **Einstellungen → eUICC-Lesegeräte**, aktiviere das gewünschte Reader-Backend und suche nach Lesegeräten.
3. Wähle dein Lesegerät aus und lade ein Profil per Aktivierungscode oder QR-Code deines Mobilfunkanbieters herunter.

> [!IMPORTANT]
> Ein Smartphone mit integrierter eSIM garantiert keinen Zugriff für Drittanbieter-Apps. Hardware, Firmware, Android-Berechtigungen und die APK-Signatur-Allowlist der Karte bestimmen, welche Lesegeräte funktionieren.
> Die Standard-APK nutzt den öffentlichen [9eSIM Community Key](https://github.com/9esim/9eSIMCommunityKey).

Unterstützte Backends sind Android OMAPI, NBridge / OTBridge, USB CCID, Bluetooth LE und RemoCard v2. Privilegierte Telefonie steht in Quellcode-Builds für Systemintegrationen mit entsprechenden Systemrechten zur Verfügung. Kopple Bluetooth-Lesegeräte zuerst in den Android-Einstellungen und erteile die Berechtigung für Geräte in der Nähe.

Weitere Release-APKs unterstützen ältere ARM-Geräte und x86-Emulatoren. Wähle die passende ABI für dein Gerät und prüfe die Datei anhand der `SHA256SUMS` des Releases.

Öffne in HyperLPA **Einstellungen → Sprache**, um eine Sprache festzulegen oder der Systemsprache zu folgen. Im Web-Dashboard steht ebenfalls ein **Sprache**-Menü zur Verfügung.
Unterstützt werden Englisch, Spanisch, Chinesisch (vereinfacht), Chinesisch (traditionell), Französisch, Deutsch, Japanisch, Koreanisch und Brasilianisches Portugiesisch. Nicht übersetzte Texte erscheinen auf Englisch.

## Funktionen

- eSIM-Profile aktivieren, deaktivieren, umbenennen, löschen sowie mit Tags, Erinnerungen und Anbieter-Icons organisieren.
- Profile über Aktivierungscodes, QR-Codes oder `lpa:`-Links herunterladen, inklusive Stapelwarteschlange und Vordergrund-Fortschritt.
- eUICC-Speicher, Kompatibilitätsstatus und Profildetails prüfen, ausstehende Benachrichtigungen verarbeiten und den Verlauf einsehen.
- Lesegeräte auf gekoppelten Android-Geräten verwalten und geteilte Telefonbenachrichtigungen über ein verschlüsseltes Relay anzeigen.
- Helles, dunkles oder Systemdesign, Monet-Farbpaletten, Effekte und Kartenlayouts im Live-Darstellungs-Editor mit Herauszoom-Vorschau anpassen.
- Einstellungen und Profil-Metadaten passwortverschlüsselt sichern, Einstellungen direkt durchsuchen und geschwärzte Support-Berichte exportieren. Installierte eSIM-Profile bleiben auf der Karte.

## Fernzugriff

Kopple Android-Geräte über das [verschlüsselte Relay](../relay/README.md), um deren Lesegeräte zu verwalten und geteilte Benachrichtigungen zu lesen. Zusätzlich steht ein [Web-Dashboard](../web/README.md) bereit. Für geteilte Benachrichtigungen sind Android-Benachrichtigungszugriff und eine ausdrückliche Freigabe pro Empfänger erforderlich.

## Datenschutz

HyperLPA speichert Einstellungen und Profil-Metadaten lokal. Optionale Anbieter-Icons und Größenprognosen nutzen Dienste Dritter; Icon-Anfragen können deine IP-Adresse und deinen Anbieter übermitteln. HyperLPA lädt keine Installationsberichte hoch.

## Aus dem Quellcode bauen

Erfordert Java 21, Android SDK 37 und NDK `29.0.14206865`.

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

Debug-APKs werden unter `app/build/outputs/apk/debug/` abgelegt.

## Danksagungen

[OpenEUICC](https://github.com/estkme-group/openeuicc) und [lpac](https://github.com/estkme-group/lpac) bilden die LPA-Engine.
Lesegerät-Unterstützung, Anbieter-Icons und Profilgrößen-Prognosen (inklusive optionaler Referenzdatenbank) basieren auf [NekokoLPA2](https://github.com/iebb/NekokoLPA2). Anbieter-Grafiken stammen von [operator-icons](https://operator-icons.pages.dev/).
Die Oberfläche nutzt [Miuix](https://github.com/compose-miuix-ui/miuix), mit Referenzen für den Über-Bildschirm und die Oberfläche aus [Mishka](https://github.com/YuKongA/Mishka).
Steuerelemente und visuelle Effekte der Ersteinrichtung verwenden [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule), [NexioUI](https://github.com/HaoZai000/NexioUI) und [SoftGlass](https://github.com/HaoZai000/SoftGlass).

## Mitwirken

Melde Fehler oder Verbesserungsvorschläge im [Issue-Tracker](https://github.com/FreeTeaspoon/HyperLPA/issues). Gib dein Reader-Backend, die Android-Version, das Gerätemodell und bei Bedarf einen geschwärzten Support-Bericht an. Teile niemals Aktivierungscodes, eUICC-Kennungen oder Zugangsdaten.

Füge bei der Release-Vorbereitung eine nach dem Git-Tag benannte Markdown-Datei in [`.github/release-notes/`](../.github/release-notes/) hinzu. GitHub veröffentlicht diese Datei als Release-Hinweise.

HyperLPA basiert auf Kotlin, Jetpack Compose, Miuix und `lpac-jni` und steht unter [GPL-3.0](../LICENSE). Hinweise zu Drittanbieter-Komponenten findest du in [NOTICE](../NOTICE).
