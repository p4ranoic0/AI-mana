# AI·mana

**Mira cuánto te queda de tus límites de Claude Code y Codex, en tu teléfono y en tu computadora.**

[Guía de instalación](https://p4ranoic0.github.io/AI-mana/) · [Descargas](https://github.com/p4ranoic0/AI-mana/releases) · [English](README.md)

AI·mana muestra cuánto llevas usado de cada ventana de 5 horas y semanal, cuándo se reinicia y si a tu ritmo actual se
te acabará antes. También estima cuánto costaría ese uso a precios públicos de la API y sigue el saldo prepago de
proveedores de API.

Es gratis y de código abierto (MIT). No tiene cuenta, servidor propio ni analítica. Por defecto lee **solo fuentes de
datos oficiales**.

<p align="center">
  <img src="docs/screenshots/dashboard-light.png" width="200" alt="Panel, tema claro">
  <img src="docs/screenshots/dashboard-dark.png" width="200" alt="Panel, tema oscuro">
  <img src="docs/screenshots/detail.png" width="200" alt="Detalle de Claude Code con presupuesto diario">
  <img src="docs/screenshots/costs.png" width="200" alt="Costos estimados a precios de API">
</p>

<p align="center">
  <img src="docs/screenshots/ipad-dashboard.png" height="300" alt="Panel en iPad">
  <img src="docs/screenshots/mac-menu.png" height="300" alt="App de la barra de menús del Mac">
  <img src="docs/screenshots/balances.png" height="300" alt="Saldos de proveedores de API">
  <img src="docs/screenshots/watch.png" height="160" alt="App del Apple Watch">
</p>

> AI·mana es un proyecto independiente. No está afiliado a Anthropic, OpenAI, GitHub, OpenRouter, DeepSeek, Moonshot
> AI ni xAI, ni cuenta con su respaldo o patrocinio. Sus nombres se usan solo para indicar compatibilidad.

## Descargas

| Dispositivo | Qué descargar | Qué hace |
|---|---|---|
| Android | [AImana.apk](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.apk) | App del teléfono |
| iPhone, iPad, Apple Watch | [Compilar con Xcode](#iphone-y-ipad) (aún no está en la App Store) | App, widgets y Watch |
| Mac | [AImana.dmg](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.dmg) | App de la barra de menús; publica tu uso |
| Windows | [AImana-Setup.exe](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana-Setup.exe) | App de bandeja; publica tu uso |
| Linux | `brew install p4ranoic0/tap/usage-relay`, y la app de bandeja `.deb` en [Releases](https://github.com/p4ranoic0/AI-mana/releases) | App de bandeja; publica tu uso |

## Cómo funciona

Tu teléfono puede obtener las cuotas de Claude Code y Codex de dos formas:

1. **Desde tu computadora (por defecto).** La computadora donde usas Claude Code o Codex lee sus datos oficiales de
   uso y escribe un resumen pequeño, `usage-relay.json`, en una carpeta que se sincroniza con tu teléfono (iCloud
   Drive u OneDrive). El teléfono lee ese archivo. No contiene credenciales ni prompts.
2. **Directamente (opcional, desactivado por defecto).** Inicias sesión en el teléfono, o dejas que la app de la
   computadora lea la sesión que el CLI ya guarda. Lee [Acceso directo](#acceso-directo-opcional) antes de activarlo.

```
Statusline de Claude Code ─┐
                           ├─▶ AI·mana en Mac, Windows o Linux ─▶ usage-relay.json ──────▶ teléfono y Watch
Logs de sesión de Codex ───┘                                     (iCloud Drive u OneDrive)

Tus claves de API ──────────────────────────────────────────────────────────────────────▶ se leen en el teléfono
```

Los saldos de API (OpenRouter, GitHub Copilot, DeepSeek, Moonshot/Kimi, xAI) no necesitan computadora: añade tu clave
en el teléfono y este consulta directo al proveedor. Los costos estimados siempre se calculan en tu computadora a
partir de los contadores locales de tokens.

## Primeros pasos

Tres pasos, en este orden. Si solo quieres saldos de API, haz el paso 2 y añade tus claves en Ajustes.

### 1. Publica tu uso desde tu computadora

Hazlo en la computadora donde usas Claude Code o Codex.

**Mac**

1. Descarga [AImana.dmg](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.dmg), ábrelo y arrastra
   AI·mana a Aplicaciones. Iníciala; aparecerá en la barra de menús.
2. La descarga no está notarizada. En macOS 15 o posterior, tras el primer bloqueo ve una vez a **Configuración del
   Sistema › Privacidad y seguridad › Abrir de todos modos**. En versiones anteriores, haz clic derecho en la app y
   elige **Abrir**.
3. En sus ajustes, instala la integración del statusline de Claude Code y comprueba que iCloud Drive esté disponible.

La app escribe sola `iCloud Drive/AImana/usage-relay.json`.

**Windows**

1. Descarga [AImana-Setup.exe](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana-Setup.exe) y
   ejecútalo. El asistente pide la carpeta sincronizada, publica el archivo e instala la app de bandeja.
2. El instalador no está firmado. Si aparece SmartScreen, elige **Más información › Ejecutar de todas formas**.
3. Anota la carpeta que muestra la última pantalla; de ahí eliges el archivo en el paso 3.

**Linux**

1. Instala el relay con Homebrew, o descarga el archivo de Linux desde
   [Releases](https://github.com/p4ranoic0/AI-mana/releases). Necesita la biblioteca `libcurl` del sistema
   (en Ubuntu: `sudo apt install libcurl4`).

   ```sh
   brew install p4ranoic0/tap/usage-relay
   usage-relay setup --output /ruta/a/la/carpeta/sincronizada/usage-relay.json
   ```

2. Opcional: instala la app de bandeja (el `.deb` de Releases) para ver tus cuotas también en la computadora.

En Windows y Linux, `setup` encuentra tus datos de Claude Code y Codex, publica una vez, instala la captura del
statusline de Claude y actualiza el archivo cada cinco minutos en segundo plano.

### 2. Instala la app en tu teléfono

#### Android

Descarga [AImana.apk](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.apk) en el teléfono y
ábrelo. Android puede pedir permiso para instalar desde el navegador o Archivos; puedes revocarlo después.

#### iPhone y iPad

AI·mana aún no está en la App Store, así que se compila con Xcode. Necesitas un Mac con Xcode 26 o posterior, iOS 17
o posterior (watchOS 10 para el Watch) y un Apple ID. Con un Apple ID gratuito la app vence a los 7 días y hay que
recompilarla.

```bash
brew install xcodegen
git clone https://github.com/p4ranoic0/AI-mana.git AImana && cd AImana
cp AImana/Config/Local.xcconfig.example AImana/Config/Local.xcconfig
# Edita Local.xcconfig: tu Team ID y un prefijo de bundle propio, por ejemplo com.tunombre
cd AImana && xcodegen generate && open AImana.xcodeproj
```

Conecta el iPhone, elige el esquema `AImana` y tu dispositivo, y pulsa Run.

### 3. Conecta el teléfono al archivo

1. En AI·mana, abre **Ajustes › Tu computadora** (en el primer uso, el panel muestra el mismo botón).
2. Toca **Elegir archivo del relay…** y elige `usage-relay.json` (en `iCloud Drive/AImana`, o en la carpeta del
   paso 1).
3. Aparecen tus cuotas de Claude Code y Codex. En iPhone, añade los widgets, la app del Watch o la Live Activity si
   quieres.

### Si algo no aparece

- Los datos de Claude Code aparecen después de tu siguiente mensaje en Claude Code, cuando se ejecuta su statusline.
- En Windows o Linux: ejecuta `usage-relay doctor`. Revisa cada parte y te dice cómo arreglar lo que falte. En Windows
  también puedes usar **AI·mana — check setup** en Inicio.
- iCloud para Windows puede tardar en subir el archivo. OneDrive también funciona en el selector de archivos del
  teléfono.
- Una lectura vieja dice por qué: tu computadora dejó de publicar, o el CLI no se ha usado desde entonces.

## Funciones

**iPhone y iPad**
- Panel con cada ventana de 5 horas y semanal, como usado o restante, y proyección de ritmo.
- Presupuesto diario y burndown por ventana, e historial de costos equivalentes a la API.
- Widgets de pantalla de inicio y de bloqueo, control en el Centro de Control, Live Activity y Dynamic Island.
- Siri y Atajos (por ejemplo "How much Claude is left in AI·mana?"; las frases de Siri están en inglés).
- Notificaciones de ritmo rápido, de cuota disponible otra vez y un resumen diario.
- Seis idiomas: español, inglés, portugués (Brasil), francés, alemán e italiano.

**Apple Watch:** app y complicaciones para la esfera, sincronizadas desde el iPhone.

**Android:** el mismo panel, saldos de API y acceso directo opcional. Las sesiones se cifran con el Keystore de
Android.

**Barra de menús del Mac:** lee los datos oficiales del statusline de Claude Code (`rate_limits`) y los logs locales de
sesión de Codex, estima costos y publica el archivo en iCloud Drive.

**Bandeja de Windows y Linux:** haz clic en el icono para ver tus cuotas en la computadora; `usage-relay` publica el
archivo.

## Acceso directo (opcional)

Puedes prescindir de la computadora para las cuotas de Claude Code y Codex:

- **iPhone y Android:** en **Ajustes**, inicia sesión con Claude o ChatGPT en el teléfono.
- **Mac:** en los ajustes de la app de la barra de menús, activa **Claude** o **Codex: leer el uso directamente**.
  AI·mana lee la sesión que el CLI guarda en el Mac; nunca la cambia ni la renueva.
- **Windows y Linux:** la app de bandeja pregunta una vez por proveedor y luego lee la sesión que guarda el CLI.
  Cuando la sesión de Claude está por vencer, le pide al CLI de Claude que la renueve.

Viene **desactivado** y muestra un aviso antes, porque usa endpoints de uso que no son APIs públicas:

- Los términos de Claude Code de Anthropic prohíben que apps de terceros ofrezcan el inicio de sesión de Claude.ai o
  usen sus credenciales.
- Los términos de OpenAI restringen el acceso programático a sus servicios.
- Ningún proveedor lo ha autorizado. Activarlo es tu decisión y podría limitar o suspender tu cuenta.

Si un endpoint falla, AI·mana vuelve al archivo de tu computadora y te lo indica. Cerrar sesión o desactivar el acceso
directo borra la sesión del teléfono y retira tu consentimiento.

## Privacidad

AI·mana no tiene servidor ni analítica. El archivo del relay queda en la carpeta en la nube que elegiste. Las consultas
a proveedores de API van directo desde tu dispositivo a ese proveedor. Las claves se guardan en el Llavero de iOS o en
el Keystore de Android. Android, la app del Mac y la de bandeja preguntan a GitHub una vez al día, de forma anónima, si
hay una versión nueva; en Android y en la bandeja puedes desactivarlo. Detalles en [PRIVACY.md](PRIVACY.md).

## Más detalles

<details>
<summary>Actualizar</summary>

- iPhone: `git pull` y vuelve a ejecutar el esquema desde Xcode.
- Mac: descarga el DMG más reciente y reemplaza la app en Aplicaciones.
- Android: instala el APK más reciente encima del anterior. La app te avisa cuando sale uno nuevo.
- Windows: ejecuta el instalador más reciente, o `scoop update usage-relay`. Linux: `brew upgrade usage-relay`.

</details>

<details>
<summary>Otras formas de instalar el relay</summary>

- Windows con [Scoop](https://scoop.sh/): `scoop bucket add aimana https://github.com/p4ranoic0/scoop-bucket`, luego
  `scoop install usage-relay` y `usage-relay setup`.
- Mac o Linux con [Homebrew](https://github.com/p4ranoic0/homebrew-tap): `brew install p4ranoic0/tap/usage-relay`.
- El ZIP de Windows y los archivos de Mac y Linux están en [Releases](https://github.com/p4ranoic0/AI-mana/releases).
- Si macOS aún bloquea la app después de aprobarla, ejecuta
  `xattr -dr com.apple.quarantine /Applications/AImana.app` y ábrela otra vez.

</details>

<details>
<summary>Referencia de comandos del relay</summary>

`usage-relay setup [--output ARCHIVO] [--interval MINUTOS]`, `doctor`, `uninstall`, `run [--output ARCHIVO]`,
`check ARCHIVO`, `costs` y `--version`.

- Salida predeterminada: `iCloudDrive/AImana/usage-relay.json` en Windows si existe iCloud Drive (si no, OneDrive; si
  no, `AImana` en tu carpeta de usuario), y `~/AImana/usage-relay.json` en Linux.
- Si Linux no tiene systemd, `setup` te muestra una línea de crontab para que la añadas.
- Estado: `${XDG_DATA_HOME:-~/.local/share}/aimana` y `${XDG_CACHE_HOME:-~/.cache}/aimana` en Linux,
  `%LOCALAPPDATA%\AImana` en Windows.
- `usage-relay uninstall` quita la tarea en segundo plano y restaura tu statusline anterior.

</details>

<details>
<summary>WSL</summary>

El binario de Linux funciona dentro de WSL. Si Claude Code y Codex corren en Windows, apúntalo a sus datos de Windows y
publica en la carpeta sincronizada de Windows:

```sh
WINHOME="$(wslpath "$(cmd.exe /C 'echo %USERPROFILE%' | tr -d '\r')")"
CLAUDE_CONFIG_DIR="$WINHOME/.claude" CODEX_HOME="$WINHOME/.codex" \
  usage-relay setup --output "$WINHOME/iCloudDrive/AImana/usage-relay.json"
```

</details>

<details>
<summary>Compilar y probar desde el código</summary>

- Relay: `swift build -c release --package-path AImana/Relay`.
- Tests: `swift test` en `AImana/AImanaCore` y en `AImana/Relay`; `./gradlew test` en `Android`.

</details>

## Cuando un proveedor cambia algo

AI·mana depende de formatos que controlan otras empresas, y pueden cambiar sin aviso. El parser de cada proveedor está
aislado y cubierto por tests con datos de ejemplo. Si ves números raros, abre un issue con la plantilla **Provider
changed**.

Si un proveedor nos pide parar, o cierra un endpoint de acceso directo, la siguiente versión desactiva esa integración
y la app vuelve al archivo del relay. El cambio se anuncia en el [changelog](CHANGELOG.md).

## Apoya el proyecto

AI·mana es gratis. Si te ahorra quedarte sin cuota a mitad de una tarea, puedes apoyarlo:

- [Ko-fi](https://ko-fi.com/post/AImana-your-AI-coding-quotas-on-iPhone-Watch-an-S1D028MW28): única o mensual, con
  tarjeta o PayPal. Escribe "AI·mana" en tu mensaje.
- Yape (desde Perú): escanea este código QR con la app de Yape.

<img src="docs/donate/yape.png" alt="Código QR de Yape para apoyar AI·mana" width="180">

También ayudan las estrellas, los reportes de errores y las traducciones. Ver [CONTRIBUTING.md](CONTRIBUTING.md); los
problemas de seguridad van a [SECURITY.md](SECURITY.md).

## Licencia

[MIT](LICENSE)
