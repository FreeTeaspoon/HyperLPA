<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="Icône HyperLPA" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <a href="zh-Hant.md">繁體中文</a> ·
  <a href="ja.md">日本語</a> ·
  <a href="ko.md">한국어</a> ·
  <a href="de.md">Deutsch</a> ·
  <a href="es.md">Español</a> ·
  <strong>Français</strong> ·
  <a href="pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  Un assistant local de profils (LPA) natif pour Android permettant de gérer vos profils eSIM via des lecteurs eUICC compatibles.
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Vérifications Android"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="Licence GPL-3.0"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="Version GitHub"></a>
</p>

Gérez vos profils eSIM, téléchargez de nouveaux forfaits et basculez de l'un à l'autre dans une interface Miuix.
Connectez-vous via un téléphone compatible, un lecteur USB ou Bluetooth, ou un appareil Android associé.

---

## Captures d'écran

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Profils</th>
      <th width="33%" align="center">Détails</th>
      <th width="33%" align="center">Télécharger un profil</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/fr/profiles.webp"><img src="../screenshots/fr/profiles.webp" alt="Profils"></a></td>
      <td align="center"><a href="../screenshots/fr/profile-details.webp"><img src="../screenshots/fr/profile-details.webp" alt="Détails du profil"></a></td>
      <td align="center"><a href="../screenshots/fr/download.webp"><img src="../screenshots/fr/download.webp" alt="Confirmation de téléchargement"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Apparence et affichage</th>
      <th width="33%" align="center">Paramètres</th>
      <th width="33%" align="center">Mode sombre</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/fr/appearance.webp"><img src="../screenshots/fr/appearance.webp" alt="Éditeur d'apparence"></a></td>
      <td align="center"><a href="../screenshots/fr/settings.webp"><img src="../screenshots/fr/settings.webp" alt="Paramètres"></a></td>
      <td align="center"><a href="../screenshots/fr/profiles-dark.webp"><img src="../screenshots/fr/profiles-dark.webp" alt="Profils en mode sombre"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Notifications</th>
      <th width="33%" align="center">Outils</th>
      <th width="33%" align="center">Premier lancement</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/fr/notifications.webp"><img src="../screenshots/fr/notifications.webp" alt="Notifications"></a></td>
      <td align="center"><a href="../screenshots/fr/tools.webp"><img src="../screenshots/fr/tools.webp" alt="Outils"></a></td>
      <td align="center"><a href="../screenshots/fr/onboarding.webp"><img src="../screenshots/fr/onboarding.webp" alt="Premier lancement"></a></td>
    </tr>
  </tbody>
</table>

</div>

Les captures présentent HyperLPA v0.1.8 avec Miuix OS4 Glass et la barre de navigation flottante. Les profils, identifiants et messages sont fictifs ; les noms d'opérateurs sont illustratifs et n'impliquent aucune affiliation.

---

## Démarrage

Nécessite Android 13 ou plus récent, une puce eUICC compatible et un lecteur pris en charge.

1. Téléchargez **`app-arm64-v8a-release.apk`** depuis les [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) pour la majorité des téléphones et tablettes récents.
2. Ouvrez **Paramètres → Lecteurs eUICC**, activez votre type de lecteur et lancez la détection.
3. Sélectionnez votre lecteur puis téléchargez un profil à l'aide du code d'activation ou du code QR fourni par votre opérateur.

> [!IMPORTANT]
> La présence d'une eSIM dans un téléphone ne garantit pas l'accès aux applications tierces. Le matériel, le firmware, les permissions Android et la liste blanche de signatures APK de la carte déterminent les lecteurs utilisables.
> L'APK standard est signé avec la clé publique [9eSIM Community Key](https://github.com/9esim/9eSIMCommunityKey).

Les moteurs pris en charge incluent Android OMAPI, NBridge / OTBridge, USB CCID, Bluetooth LE et RemoCard v2. La téléphonie privilégiée est disponible en compilation source pour les intégrations système disposant des autorisations requises. Pour un lecteur Bluetooth, associez-le d'abord dans les paramètres Android et accordez l'autorisation Appareils à proximité.

D'autres APK couvrent les appareils ARM plus anciens et les émulateurs x86. Choisissez l'ABI adaptée à votre appareil et vérifiez le téléchargement avec le fichier `SHA256SUMS` de la version.

Dans HyperLPA, ouvrez **Paramètres → Langue** pour choisir une langue ou suivre celle d'Android. Sur le tableau de bord web, utilisez le menu **Langue** ou suivez votre navigateur.
Les deux prennent en charge l'anglais, l'espagnol, le chinois simplifié, le chinois traditionnel, le français, l'allemand, le japonais, le coréen et le portugais brésilien. Les textes non traduits s'affichent en anglais.

## Fonctionnalités

- Activez, désactivez, renommez, supprimez et classez vos profils avec des étiquettes, rappels et icônes d'opérateurs.
- Téléchargez via code d'activation, code QR ou lien `lpa:`, avec file par lots et suivi au premier plan.
- Consultez le stockage eUICC, la compatibilité matérielle et les détails d'un profil, traitez les notifications en attente et parcourez l'historique des opérations.
- Gérez les lecteurs d'appareils Android associés et consultez les notifications partagées via un relais chiffré.
- Personnalisez les thèmes clair, sombre ou système, les palettes Monet, les effets et l'affichage des cartes dans l'éditeur d'apparence en direct.
- Sauvegardez paramètres et métadonnées avec chiffrement par mot de passe, recherchez directement dans les paramètres et exportez des rapports de diagnostic anonymisés. Les profils eSIM restent stockés sur la carte.

## Accès distant

Associez des appareils Android via le [relais chiffré](../relay/README.md) pour contrôler leurs lecteurs et afficher les notifications partagées. Un [tableau de bord web](../web/README.md) est également disponible. Le partage de notifications requiert l'accès aux notifications Android et une autorisation explicite pour chaque appareil autorisé.

## Confidentialité

HyperLPA conserve les paramètres et métadonnées de profils localement. Les icônes d'opérateurs et estimations de taille optionnelles interrogent des services tiers ; les requêtes d'icônes peuvent exposer votre adresse IP et votre opérateur. HyperLPA n'envoie aucun rapport d'installation.

## Compiler depuis les sources

Nécessite Java 21, Android SDK 37 et NDK `29.0.14206865`.

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

Les APK de débogage sont générés dans `app/build/outputs/apk/debug/`.

## Crédits

[OpenEUICC](https://github.com/estkme-group/openeuicc) et [lpac](https://github.com/estkme-group/lpac) fournissent le moteur LPA.
La prise en charge des lecteurs, la recherche d'icônes d'opérateurs et l'estimation de taille (y compris la base de référence optionnelle) s'inspirent de [NekokoLPA2](https://github.com/iebb/NekokoLPA2). Les logos d'opérateurs proviennent de [operator-icons](https://operator-icons.pages.dev/).
L'interface repose sur [Miuix](https://github.com/compose-miuix-ui/miuix), avec des références d'interface et d'écran À propos issues de [Mishka](https://github.com/YuKongA/Mishka).
Les contrôles et visuels de l'assistant de premier lancement utilisent [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule), [NexioUI](https://github.com/HaoZai000/NexioUI) et [SoftGlass](https://github.com/HaoZai000/SoftGlass).

## Contribuer

Signalez des bogues ou proposez des améliorations dans le [suivi des tickets](https://github.com/FreeTeaspoon/HyperLPA/issues). Indiquez le moteur de lecteur, la version d'Android, le modèle d'appareil et joignez un rapport anonymisé si nécessaire. Ne publiez jamais de codes d'activation, d'identifiants eUICC ou d'identifiants d'accès.

Lors d'une publication, ajoutez un fichier Markdown nommé d'après le tag dans [`.github/release-notes/`](../.github/release-notes/). GitHub l'utilise comme notes de version.

HyperLPA est développé avec Kotlin, Jetpack Compose, Miuix et `lpac-jni`, sous licence [GPL-3.0](../LICENSE). Voir [NOTICE](../NOTICE) pour les attributions tierces.
