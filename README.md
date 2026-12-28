# AI·mana

**See how much of your Claude Code and Codex limits you have left, on your phone and your computer.**

[Install guide](https://p4ranoic0.github.io/AI-mana/) · [Download](https://github.com/p4ranoic0/AI-mana/releases) · [Español](README.es.md)

AI·mana shows how much of each 5-hour and weekly window you have used, when it resets, and whether your current
pace will run out before then. It also estimates what that usage would cost at public API prices and tracks prepaid
balances for API providers.

It is free and open source (MIT). There is no account, no AI·mana server and no analytics. By default it reads
**official data sources only**.

<p align="center">
  <img src="docs/screenshots/dashboard-light.png" width="200" alt="Dashboard, light theme">
  <img src="docs/screenshots/dashboard-dark.png" width="200" alt="Dashboard, dark theme">
  <img src="docs/screenshots/detail.png" width="200" alt="Claude Code detail with daily budget">
  <img src="docs/screenshots/costs.png" width="200" alt="API-equivalent cost estimates">
</p>

<p align="center">
  <img src="docs/screenshots/ipad-dashboard.png" height="300" alt="iPad dashboard">
  <img src="docs/screenshots/mac-menu.png" height="300" alt="Mac menu bar app">
  <img src="docs/screenshots/balances.png" height="300" alt="API provider balances">
  <img src="docs/screenshots/watch.png" height="160" alt="Apple Watch app">
</p>

> AI·mana is an independent project. It is not affiliated with, endorsed by or sponsored by Anthropic, OpenAI,
> GitHub, OpenRouter, DeepSeek, Moonshot AI or xAI. Their names are used only to describe compatibility.

## Downloads

| Device | Get | What it does |
|---|---|---|
| Android | [AImana.apk](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.apk) | Phone app |
| iPhone, iPad, Apple Watch | [Build with Xcode](#iphone-and-ipad) (not in the App Store yet) | Phone app, widgets, Watch |
| Mac | [AImana.dmg](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.dmg) | Menu bar app; publishes your usage |
| Windows | [AImana-Setup.exe](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana-Setup.exe) | Tray app; publishes your usage |
| Linux | `brew install p4ranoic0/tap/usage-relay`, plus the `.deb` tray app from [Releases](https://github.com/p4ranoic0/AI-mana/releases) | Tray app; publishes your usage |

## How it works

Your phone can get Claude Code and Codex quotas in two ways:

1. **From your computer (default).** The computer where you use Claude Code or Codex reads their official usage
   data and writes a small summary, `usage-relay.json`, to a folder that syncs with your phone (iCloud Drive or
   OneDrive). The phone reads that file. The file contains no credentials and no prompts.
2. **Directly (optional, off by default).** You sign in on the phone, or let the computer app read the session the
   CLI already keeps. See [Direct access](#direct-access-optional) before turning it on.

```
Claude Code statusline ─┐
                        ├─▶ AI·mana on Mac, Windows or Linux ─▶ usage-relay.json ──────▶ phone and Watch
Codex session logs ─────┘                                      (iCloud Drive or OneDrive)

Your API keys ──────────────────────────────────────────────────────────────────────────▶ read on the phone
```

API balances (OpenRouter, GitHub Copilot, DeepSeek, Moonshot/Kimi, xAI) need no computer: add your key on the phone
and it asks the provider directly. Cost estimates are always computed on your computer from local token counts.

## Get started

Three steps, in this order. To track only API balances, do step 2 and add your keys in Settings.

### 1. Publish your usage from your computer

Do this on the computer where you use Claude Code or Codex.

**Mac**

1. Download [AImana.dmg](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.dmg), open it and drag
   AI·mana to Applications. Launch it; it appears in the menu bar.
2. The download is not notarized. On macOS 15 or later, after the first block, open **System Settings › Privacy &
   Security › Open Anyway** once. On older macOS, right-click the app and choose **Open**.
3. In its settings, install the Claude Code statusline integration and check that iCloud Drive is available.

The app writes `iCloud Drive/AImana/usage-relay.json` by itself.

**Windows**

1. Download [AImana-Setup.exe](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana-Setup.exe) and
   run it. The wizard asks for the synced folder, publishes the file and installs the tray app.
2. The installer is unsigned. If SmartScreen appears, choose **More info › Run anyway**.
3. Note the folder shown on the last page; you pick the file from it in step 3.

**Linux**

1. Install the relay with Homebrew, or download the Linux archive from
   [Releases](https://github.com/p4ranoic0/AI-mana/releases). It needs the system `libcurl`
   (Ubuntu: `sudo apt install libcurl4`).

   ```sh
   brew install p4ranoic0/tap/usage-relay
   usage-relay setup --output /path/to/synced/folder/usage-relay.json
   ```

2. Optional: install the tray app (the `.deb` on Releases) to see your quotas on the computer too.

On Windows and Linux, `setup` finds your Claude Code and Codex data, publishes once, installs the Claude statusline
capture and refreshes the file every five minutes in the background.

### 2. Install the app on your phone

#### Android

Download [AImana.apk](https://github.com/p4ranoic0/AI-mana/releases/latest/download/AImana.apk) on the phone and open
it. Android may ask you to allow installs from your browser or Files app; you can revoke that afterward.

#### iPhone and iPad

AI·mana is not in the App Store yet, so you build it with Xcode. You need a Mac with Xcode 26 or later, iOS 17 or
later (watchOS 10 for the Watch) and an Apple ID. With a free Apple ID the app expires after 7 days and you rebuild
it.

```bash
brew install xcodegen
git clone https://github.com/p4ranoic0/AI-mana.git AImana && cd AImana
cp AImana/Config/Local.xcconfig.example AImana/Config/Local.xcconfig
# Edit Local.xcconfig: your Team ID and a bundle prefix you own, such as com.yourname
cd AImana && xcodegen generate && open AImana.xcodeproj
```

Connect the iPhone, choose the `AImana` scheme and your device, and press Run.

### 3. Connect the phone to the file

1. In AI·mana, open **Settings › Your computer** (on first launch the dashboard shows the same button).
2. Tap **Choose relay file…** and pick `usage-relay.json` (in `iCloud Drive/AImana`, or the folder from step 1).
3. Your Claude Code and Codex quotas appear. On iPhone, add the widgets, the Watch app or the Live Activity if you
   like.

### If something does not show up

- Claude Code numbers appear after your next Claude Code message, when its statusline runs.
- Windows or Linux: run `usage-relay doctor`. It checks each part and says how to fix what is missing. On Windows you
  can also use **AI·mana — check setup** in the Start menu.
- iCloud for Windows can take a while to upload. OneDrive also works in the phone's file picker.
- An old reading says why: your computer stopped publishing, or the CLI has not been used since.

## Features

**iPhone and iPad**
- A dashboard with each 5-hour and weekly window, as used or remaining, and a pace projection.
- Daily budget and burndown per window, and API-equivalent cost history.
- Home Screen and Lock Screen widgets, a Control Center control, a Live Activity and the Dynamic Island.
- Siri and App Shortcuts ("How much Claude is left in AI·mana?").
- Notifications for fast pace, quota available again and a daily summary.
- Six languages: English, Spanish, Portuguese (Brazil), French, German and Italian.

**Apple Watch:** an app and watch-face complications, synced from the iPhone.

**Android:** the same dashboard, API balances and optional direct access. Sessions are encrypted with the Android
Keystore.

**Mac menu bar:** reads Claude Code's official statusline data (`rate_limits`) and Codex's local session logs, estimates
costs, and publishes the file to iCloud Drive.

**Windows and Linux tray:** click the icon to see your quotas on the computer; `usage-relay` publishes the file.

## Direct access (optional)

You can skip the computer for Claude Code and Codex quotas:

- **iPhone and Android:** in **Settings**, sign in with Claude or ChatGPT on the phone.
- **Mac:** in the menu bar app's settings, turn on **Claude** or **Codex: read usage directly**. AI·mana reads the
  session the CLI keeps on the Mac and never changes or renews it.
- **Windows and Linux:** the tray app asks once per provider, then reads the session the CLI keeps. When the Claude
  session is about to expire, it asks the Claude CLI to renew it.

It is **off by default** and shows a notice first, because it uses usage endpoints that are not public APIs:

- Anthropic's Claude Code terms prohibit third-party apps from offering Claude.ai sign-in or using its credentials.
- OpenAI's terms restrict programmatic access to its services.
- Neither provider has authorized this. Turning it on is your decision, and it could limit or suspend your account.

If an endpoint fails, AI·mana falls back to the file from your computer and tells you so. Signing out or turning
direct access off deletes the phone's session and withdraws your consent.

## Privacy

AI·mana runs no server and has no analytics. The relay file stays in the cloud folder you chose. Requests to API
providers go straight from your device to that provider. Keys are stored in the iOS Keychain or the Android Keystore.
Android, the Mac app and the tray app ask GitHub once a day, anonymously, whether a newer
release is out; on Android and the tray you can turn that off. Details in
[PRIVACY.md](PRIVACY.md).

## More details

<details>
<summary>Updating</summary>

- iPhone: `git pull`, then run the Xcode scheme again.
- Mac: download the latest DMG and replace the app in Applications.
- Android: install the latest APK over the old one. The app tells you when a new one is out.
- Windows: run the latest installer, or `scoop update usage-relay`. Linux: `brew upgrade usage-relay`.

</details>

<details>
<summary>Other ways to install the relay</summary>

- Windows with [Scoop](https://scoop.sh/): `scoop bucket add aimana https://github.com/p4ranoic0/scoop-bucket`, then
  `scoop install usage-relay` and `usage-relay setup`.
- Mac or Linux with [Homebrew](https://github.com/p4ranoic0/homebrew-tap): `brew install p4ranoic0/tap/usage-relay`.
- The Windows ZIP and the Mac and Linux archives are on [Releases](https://github.com/p4ranoic0/AI-mana/releases).
- If macOS still blocks the app after you approve it, run
  `xattr -dr com.apple.quarantine /Applications/AImana.app` and launch it again.

</details>

<details>
<summary>Relay command reference</summary>

`usage-relay setup [--output FILE] [--interval MINUTES]`, `doctor`, `uninstall`, `run [--output FILE]`,
`check FILE`, `costs` and `--version`.

- Default output: `iCloudDrive/AImana/usage-relay.json` on Windows when iCloud Drive exists (otherwise OneDrive,
  otherwise `AImana` in your user folder), and `~/AImana/usage-relay.json` on Linux.
- Without systemd on Linux, `setup` prints a crontab line for you to add.
- State: `${XDG_DATA_HOME:-~/.local/share}/aimana` and `${XDG_CACHE_HOME:-~/.cache}/aimana` on Linux,
  `%LOCALAPPDATA%\AImana` on Windows.
- `usage-relay uninstall` removes the background task and restores your previous statusline.

</details>

<details>
<summary>WSL</summary>

The Linux binary works inside WSL. If Claude Code and Codex run on Windows, point it at their Windows data and publish
into the Windows synced folder:

```sh
WINHOME="$(wslpath "$(cmd.exe /C 'echo %USERPROFILE%' | tr -d '\r')")"
CLAUDE_CONFIG_DIR="$WINHOME/.claude" CODEX_HOME="$WINHOME/.codex" \
  usage-relay setup --output "$WINHOME/iCloudDrive/AImana/usage-relay.json"
```

</details>

<details>
<summary>Build and test from source</summary>

- Relay: `swift build -c release --package-path AImana/Relay`.
- Tests: `swift test` in `AImana/AImanaCore` and in `AImana/Relay`; `./gradlew test` in `Android`.

</details>

## When a provider changes something

AI·mana depends on formats that other companies control, and those can change without notice. Each provider's parser
is isolated and covered by fixture tests. If numbers look wrong, open an issue with the **Provider changed** template.

If a provider asks us to stop, or closes a direct-access endpoint, the next release turns that integration off and the
app goes back to the relay file. The change is announced in the [changelog](CHANGELOG.md).

## Support the project

AI·mana is free. If it saves you from running out of quota halfway through a task, you can support it:

- [Ko-fi](https://ko-fi.com/post/AImana-your-AI-coding-quotas-on-iPhone-Watch-an-S1D028MW28): one-time or monthly,
  by card or PayPal. Write "AI·mana" in your message.
- Yape (from Peru): scan the QR code below with the Yape app.

<img src="docs/donate/yape.png" alt="Yape QR code to support AI·mana" width="180">

Stars, bug reports and translations help too. See [CONTRIBUTING.md](CONTRIBUTING.md); security issues go to
[SECURITY.md](SECURITY.md).

## License

[MIT](LICENSE)
