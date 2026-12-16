<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="Icono de HyperLPA" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <a href="zh-Hant.md">繁體中文</a> ·
  <a href="ja.md">日本語</a> ·
  <a href="ko.md">한국어</a> ·
  <a href="de.md">Deutsch</a> ·
  <strong>Español</strong> ·
  <a href="fr.md">Français</a> ·
  <a href="pt-BR.md">Português (Brasil)</a>
</p>

<p align="center">
  Un Asistente Local de Perfiles (LPA) nativo para Android que gestiona perfiles eSIM mediante lectores eUICC compatibles.
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Comprobaciones de Android"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="Licencia GPL-3.0"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="Lanzamiento de GitHub"></a>
</p>

Gestiona perfiles eSIM, descarga nuevos planes y cambia entre ellos desde una interfaz Miuix.
Conéctate mediante un teléfono compatible, un lector USB o Bluetooth, o un dispositivo Android emparejado.

---

## Capturas de pantalla

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Perfiles</th>
      <th width="33%" align="center">Detalles</th>
      <th width="33%" align="center">Descargar perfil</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/es/profiles.webp"><img src="../screenshots/es/profiles.webp" alt="Perfiles"></a></td>
      <td align="center"><a href="../screenshots/es/profile-details.webp"><img src="../screenshots/es/profile-details.webp" alt="Detalles del perfil"></a></td>
      <td align="center"><a href="../screenshots/es/download.webp"><img src="../screenshots/es/download.webp" alt="Confirmación de descarga"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Apariencia y pantalla</th>
      <th width="33%" align="center">Ajustes</th>
      <th width="33%" align="center">Modo oscuro</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/es/appearance.webp"><img src="../screenshots/es/appearance.webp" alt="Editor de apariencia"></a></td>
      <td align="center"><a href="../screenshots/es/settings.webp"><img src="../screenshots/es/settings.webp" alt="Ajustes"></a></td>
      <td align="center"><a href="../screenshots/es/profiles-dark.webp"><img src="../screenshots/es/profiles-dark.webp" alt="Perfiles en modo oscuro"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Notificaciones</th>
      <th width="33%" align="center">Herramientas</th>
      <th width="33%" align="center">Configuración inicial</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/es/notifications.webp"><img src="../screenshots/es/notifications.webp" alt="Notificaciones"></a></td>
      <td align="center"><a href="../screenshots/es/tools.webp"><img src="../screenshots/es/tools.webp" alt="Herramientas"></a></td>
      <td align="center"><a href="../screenshots/es/onboarding.webp"><img src="../screenshots/es/onboarding.webp" alt="Configuración inicial"></a></td>
    </tr>
  </tbody>
</table>

</div>

Las capturas muestran HyperLPA v0.1.8 con Miuix OS4 Glass y la barra de navegación flotante. Los perfiles, identificadores y mensajes son ficticios; los nombres de operadores son ilustrativos y no implican afiliación.

---

## Primeros pasos

Requiere Android 13 o superior, un eUICC compatible y un lector soportado.

1. Descarga **`app-arm64-v8a-release.apk`** desde [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) para la mayoría de los teléfonos y tabletas modernos.
2. Abre **Ajustes → Lectores eUICC**, habilita tu tipo de lector y busca lectores disponibles.
3. Selecciona tu lector y descarga un perfil usando el código de activación o el código QR de tu operador.

> [!IMPORTANT]
> Que un teléfono incluya eSIM no garantiza que otras aplicaciones puedan acceder a ella. El hardware, el firmware, los permisos de Android y la lista de firmas APK permitidas de la tarjeta determinan qué lectores funcionan.
> El APK estándar utiliza la clave pública [9eSIM Community Key](https://github.com/9esim/9eSIMCommunityKey).

Los backends compatibles incluyen Android OMAPI, NBridge / OTBridge, USB CCID, Bluetooth LE y RemoCard v2. La telefonía privilegiada está disponible compilando desde el código fuente para integraciones del sistema con los permisos necesarios. Para Bluetooth, empareja primero el lector en los ajustes de Android y concede el permiso de dispositivos cercanos.

También hay APKs disponibles para dispositivos ARM más antiguos y emuladores x86. Elige la ABI correspondiente a tu dispositivo y verifica la descarga con el archivo `SHA256SUMS` del lanzamiento.

En HyperLPA, abre **Ajustes → Idioma** para elegir un idioma o seguir el idioma del sistema Android. En el panel web puedes usar el menú **Idioma** o seguir el idioma del navegador.
Ambos admiten inglés, español, chino simplificado, chino tradicional, francés, alemán, japonés, coreano y portugués de Brasil. Los textos sin traducción aparecen en inglés.

## Funciones

- Activa, desactiva, renombra, elimina y organiza perfiles con etiquetas, recordatorios e iconos de operador.
- Descarga desde códigos de activación, códigos QR o enlaces `lpa:`, con colas por lotes y progreso en primer plano.
- Inspecciona el almacenamiento del eUICC, el estado de compatibilidad y los detalles del perfil, procesa notificaciones pendientes y consulta el historial de operaciones.
- Administra lectores en dispositivos Android emparejados y consulta notificaciones compartidas mediante un relé cifrado.
- Personaliza temas claro, oscuro o del sistema, paletas Monet, efectos y diseño de tarjetas en el editor de apariencia en vivo.
- Realiza copias de seguridad cifradas con contraseña de ajustes y metadatos, busca ajustes directamente y exporta informes de soporte censurados. Los perfiles eSIM instalados permanecen en la tarjeta.

## Acceso remoto

Empareja dispositivos Android mediante el [relé cifrado](../relay/README.md) para administrar sus lectores y ver notificaciones compartidas. También dispone de un [panel web](../web/README.md). Compartir notificaciones requiere permiso de acceso a notificaciones en Android y autorización explícita por cada visor emparejado.

## Privacidad

HyperLPA guarda los ajustes y metadatos de perfiles de forma local. Los iconos de operador y las estimaciones de tamaño opcionales consultan servicios externos; las solicitudes de iconos pueden revelar tu dirección IP y tu operador. HyperLPA no envía informes de instalación.

## Compilar desde el código fuente

Requiere Java 21, Android SDK 37 y NDK `29.0.14206865`.

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

Los APK de depuración se generan en `app/build/outputs/apk/debug/`.

## Créditos

[OpenEUICC](https://github.com/estkme-group/openeuicc) y [lpac](https://github.com/estkme-group/lpac) proporcionan el motor LPA.
El soporte de lectores, la búsqueda de iconos de operador y las estimaciones de tamaño (incluida la base de referencia opcional) se inspiraron en [NekokoLPA2](https://github.com/iebb/NekokoLPA2). Los iconos de operadores provienen de [operator-icons](https://operator-icons.pages.dev/).
La interfaz utiliza [Miuix](https://github.com/compose-miuix-ui/miuix), con referencias de interfaz y pantalla Acerca de tomadas de [Mishka](https://github.com/YuKongA/Mishka).
Los controles y visuales de la pantalla de bienvenida inicial emplean [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule), [NexioUI](https://github.com/HaoZai000/NexioUI) y [SoftGlass](https://github.com/HaoZai000/SoftGlass).

## Contribuir

Informa de errores o sugiere mejoras en el [seguimiento de incidencias](https://github.com/FreeTeaspoon/HyperLPA/issues). Incluye tu backend de lector, versión de Android, modelo de dispositivo y un informe de soporte censurado cuando sea útil. Nunca publiques códigos de activación, identificadores eUICC ni credenciales.

Al preparar una nueva versión, añade un archivo Markdown con el nombre de la etiqueta en [`.github/release-notes/`](../.github/release-notes/). GitHub publica ese archivo como notas de la versión.

HyperLPA está hecho con Kotlin, Jetpack Compose, Miuix y `lpac-jni`, bajo licencia [GPL-3.0](../LICENSE). Consulta [NOTICE](../NOTICE) para las atribuciones de terceros.
