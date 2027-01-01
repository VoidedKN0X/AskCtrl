# AskCtrl

**A private AI chat client for Claude, OpenAI and your own servers, with your own API keys.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/AskCtrl?label=download)](https://github.com/VoidedKN0X/AskCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

AskCtrl talks to **Claude** (Anthropic), **OpenAI's models** or **any OpenAI-compatible server** (Ollama, OpenRouter, llama.cpp, vLLM, LM Studio…) through their APIs, with your own keys. There's no account with us and no server in between: a chat goes from your phone straight to the provider of its model, and your chats stay on your phone, encrypted.

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks. It's the Android version of [AskCtrl for Linux phones](https://github.com/VoidedKN0X/AskCtrl-Linux), with the same features where Android allows.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/AskCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

**About cost:** AskCtrl uses the providers' **APIs**, which Anthropic and OpenAI bill per token, separately from a Claude Pro/Max or ChatGPT Plus subscription. You need an API key from [console.anthropic.com](https://console.anthropic.com/settings/keys) and/or [platform.openai.com](https://platform.openai.com/api-keys) (with credit on the account), or a server of your own.

## Screenshots

<p>
<img src=".github/assets/screenshots/1-chat.png" width="200" alt="Chat">
<img src=".github/assets/screenshots/2-chats.png" width="200" alt="Chats">
<img src=".github/assets/screenshots/3-usage.png" width="200" alt="Usage">
<img src=".github/assets/screenshots/4-chat-light.png" width="200" alt="Chat light">
</p>

## Features

- **Chats** like the official apps: a list with search (titles and every message), pinned chats first, then by day; rename, pin, move to a project, export or delete from a chat's ⋮ menu
- **A model picker per chat:** Claude Opus 5.5 (the default), Sonnet 5.5, Haiku 5.5, Fable 5.2 and older Claude models; GPT-6.3 Astra, GPT-6.2 Sol, GPT-6.1 Terra, GPT-6 Luna; the models your servers have; or any model id you type. The lists can be fetched from the providers, with list prices shown
- **Streaming answers** with **Stop**, **Regenerate** (also with another model), **editing an earlier message into a new branch** and **‹ 1/2 ›** arrows to flip between branches (nothing is thrown away), **copy** a message, **select text**
- **Markdown:** headings, bold/italic/strike, inline code, links, bullet, numbered and task lists (nested), quotes, tables (scroll sideways), rules, and **code blocks with syntax colours** and a copy button. **Maths** (`$…$`, `$$…$$`, `\(…\)`, `\[…\]`) shown simply in Unicode (α², ∑ₙ₌₁^∞, √x, ℝ…); tap a formula to see its TeX
- **Thinking:** Claude's adaptive thinking with an effort level and OpenAI's reasoning effort; a summary of the reasoning, folded above the answer. Older Claude models get a thinking budget
- **Web search** per chat (Claude's and OpenAI's web search tools), with the query shown while it searches and the sources as chips under the answer
- **Attachments:** images (larger than 1568 px are made smaller first; HEIC photos become JPEG), PDFs up to 30 MB and text files up to 1 MB, from the photo picker, the file picker or the **camera**; or **share** them to AskCtrl from another app, or open them with it
- **Projects:** chats grouped with their own instructions (a system prompt) and their own model
- **Custom instructions** ("About you") for every chat
- **Share** a chat through Android's share sheet, copy it as Markdown, or export it to a `.md` file
- **Usage and cost counter** per provider and model, this month or all time, from the usage the providers report with every answer (input, output, cached tokens, cache writes, searches), at list prices; every answer shows its own tokens and cost. Set your own price for other models (OpenRouter…)
- **Prompt caching** for Claude (long chats cost much less) and **declined-request fallbacks** (when a Claude model declines, another one answers, and the answer says so)
- **Settings:** default model, maximum length, temperature (OpenAI and compatible servers), thinking effort, show thinking, older Claude thinking budget, web search for new chats, caching, fallbacks, Enter sends, prices, and the API addresses (for a gateway or proxy)
- **Your own servers:** add any OpenAI-compatible server by its address; a key only if it needs one
- **Offline history, encrypted at rest:** chats, projects and attachments are sealed with AES-256-GCM under a key protected by the phone's secure hardware
- **API keys encrypted** with their own key in the phone's secure hardware, never in a backup, never logged, only sent to their own provider. **Test the connection** checks a key for free
- **Settings backup:** save and restore settings, servers, prices, custom instructions and projects as a file, in the same format as AskCtrl for Linux (never a key, a chat or the app lock; privacy settings only get stricter)
- **App lock** with its own PIN and optional fingerprint unlock, and **Hide in screenshots** / **Hide in recent apps**
- **Launcher shortcuts:** New chat, Projects, Usage
- **English, Dutch, French and German**, following your phone's language
- **Ctrl look**, shared by every Ctrl app: dark and light, following your phone's dark theme setting, one accent colour per app (AskCtrl's is a warm stone, or your wallpaper's), your phone's own fonts; landscape, tablet and foldable layouts
- **Short vibrations** when you switch tabs, flip a switch, send a message, change to another version of an answer or type your PIN; a firmer one after a wrong PIN. They are Android's own touch feedback, which has its setting in Android

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- An API key from Anthropic and/or OpenAI, or an OpenAI-compatible server of your own
- **Google-free and de-Googled:** no Google Play services, Firebase or other Google libraries. AskCtrl only ever connects to the providers you set up. It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps).

## Install

1. Open the [latest release](https://github.com/VoidedKN0X/AskCtrl/releases/latest) on your phone, scroll down to **Assets** and tap the file that ends in `.apk` (for example `AskCtrl-v0.1.0.apk`). The "Source code" zip and tar.gz files are not the app; you don't need them.
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. Your chats, keys and settings are kept.

**Automatic updates:** on your phone, tap one of the buttons above.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds AskCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/AskCtrl` in Obtainium by hand.

## Is it safe to install?

- **Open source.** All of AskCtrl's code is in this repo, under the GPL-3.0 licence. Anyone can read it.
- **Built by GitHub, not on a personal computer.** Every release on the Releases page is built by [the build workflow](.github/workflows/build.yml) on GitHub Actions, straight from the code in this repo. Each build also runs the unit tests (including every API against a local mock server) and checks that the app asks for no unexpected permission and has no Google libraries. The signing key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against the fingerprint below.
- **Always signed with the same key.** Android refuses to install an update signed with a different key over AskCtrl, and the CtrlF-Droid repo only accepts APKs signed with this key. The SHA-256 fingerprint of AskCtrl's signing certificate is:

  ```
  14:95:B9:7C:CB:51:B0:71:BA:13:C5:9E:69:50:99:E7:9C:85:EC:7B:08:CA:02:B9:D2:FD:C3:AA:8C:86:90:10
  ```

  Advanced users can check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

**Check a download.** Every release is built and published by GitHub Actions, never on a personal computer:

- The release notes end with the APK's **SHA-256** checksum. Compare it with `sha256sum AskCtrl-vX.Y.Z.apk` (or `Get-FileHash` on Windows).
- Each release APK has a signed **build provenance attestation**. With the [GitHub CLI](https://cli.github.com/), `gh attestation verify AskCtrl-vX.Y.Z.apk -R VoidedKN0X/AskCtrl` proves it was built by this repo's workflow from the tagged commit.
- The signing-certificate fingerprint above stays the same for every release.

**Permissions.** AskCtrl asks for only this:

| Permission | What AskCtrl uses it for |
| --- | --- |
| Full network access | Sending your chats to the providers you set up (Anthropic, OpenAI, your own servers) and getting their answers and model lists. Nothing else is contacted. |
| Use biometric hardware | Optional fingerprint unlock for the app lock. |
| App-internal broadcasts (`com.vknxworks.askctrl.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) | Added by AndroidX so that only AskCtrl itself can send to its own internal receivers. It isn't something you grant and gives no access to anything. |
| Hide other apps' floating windows over the PIN screen | While the lock or PIN screen, or a delete or reset confirmation, is showing, other apps' floating windows are hidden over it, so nothing can cover or imitate it. No prompt; overlays work as usual everywhere else. |

No camera, storage, microphone, location, contacts or notification permission. Photos come from Android's photo picker or your camera app, files from the file picker or other apps' Share, and only the ones you pick.

See [Privacy](#privacy) for what happens to your data.

## Getting started

1. Tap your profile picture at the top right, then **Providers and API keys** (or the button on the empty Chats tab).
2. **Anthropic (Claude):** paste your API key (`sk-ant-…`) and tap ✓. Optionally **Test the connection** (it lists the models and costs nothing). Likewise **OpenAI** (`sk-…`).
3. For a server of your own: **Add a server**, its address with `/v1` (for example `http://192.0.2.10:11434/v1` for Ollama on your computer, `https://openrouter.ai/api/v1` for OpenRouter), and a key only if it needs one.
4. Optionally pick a **Default model** in Settings and write **About you**.
5. Back on **Chats**, tap **New chat**. The model chip at the top switches the chat's model; **+** next to the message field attaches a photo, a picture, a PDF or a text file, and turns web search on for the chat.

Settings and About are behind your profile picture at the top right of every tab.

## App lock

Turn it on under **Settings > Privacy and security > App lock** (tap your profile picture at the top right, then **Settings**). It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, checked by the phone's secure hardware. Turning it on asks for your app PIN first. The PIN is still needed after the phone restarts and at least every 72 hours.
- **The PIN is never stored.** It's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts.
- **Forgot your PIN?** It can't be recovered. The lock can only go together with everything it protects: your chats, projects and attachments, your API keys, your "About you" text and AskCtrl's settings. The lock screen says so and asks twice before it erases anything. If your phone has a screen lock, it asks for that first, so someone who picks up your unlocked phone can't reset AskCtrl's lock and get in.

While AskCtrl is locked nothing is shown; answers being written keep coming in the background. **Hide in screenshots** and **Hide in recent apps** (both off by default) keep AskCtrl out of screenshots and recordings, or show a blank card in the recent-apps view. With the app lock on, the recent-apps view always shows a blank card.

## Privacy

**Telemetry-free.** AskCtrl has no analytics, crash reporting, usage stats or tracking of any kind, and no account or server of its own.

- **Where your words go:** a chat is sent only to the provider of its model (with your key), together with its attachments, the project's instructions and your "About you". Anthropic and OpenAI keep API data under their own API terms (not used for training by default); your own servers keep whatever they keep. Nothing is sent anywhere else.
- **Chats, projects and attachments** are stored on the phone, sealed with AES-256-GCM under a key protected by the phone's secure hardware. That protects the files if they are ever copied off the phone; it's separate from the app lock.
- **API keys** are encrypted with their own key in the phone's secure hardware. They're never in a settings backup, never logged and never shown again in full. Redirects are never followed, so a key can't be passed on to another server.
- **Plain HTTP** is allowed only because many self-hosted servers on a home network have no certificate; Anthropic and OpenAI are always reached over HTTPS unless you change their address yourself.
- The **usage counter** holds only counts (tokens, searches, cost) per provider and model, no text.
- AskCtrl is left out of Android's cloud backup and its phone-to-phone transfer.
- Links in answers, the sources under an answer and the links on the You page open in your browser, only when you tap them.

## Security

Found a security problem? Please don't open a public issue: [report it privately](https://github.com/VoidedKN0X/AskCtrl/security/advisories/new). [SECURITY.md](SECURITY.md) says what counts, which versions get fixes and how releases are built and protected.

**Certificate authorities:** AskCtrl checks the certificates of the servers it talks to (Anthropic and OpenAI too) with Android's own list and the ones you installed yourself in Android's settings, so a server with its own certificate authority works too. Only install a certificate authority you trust.

## What AskCtrl can't do on Android

- **Voice input and voice mode:** AskCtrl has no microphone permission; use your keyboard's voice typing if it has one. Voice mode, image generation, artifacts/canvas, memory across chats and syncing with claude.ai or chatgpt.com belong to the subscription apps and accounts, not to the APIs AskCtrl uses (and a subscription can't be used through an API key).
- **Answers after the app is closed:** an answer keeps coming while you look at other chats or switch to another app, as long as Android keeps AskCtrl running (like AskCtrl for Linux while its window is open). If Android closes the app, or you swipe it away, the answer stops where it was; there's no background service.
- **Theme choice:** AskCtrl follows your phone's dark theme like every Ctrl app on Android; the Linux version's Theme setting is kept in backups but not shown.
- **Enter sends** works with the on-screen keyboard's Enter key; with a hardware keyboard, Ctrl+Enter always sends and Shift+Enter makes a new line, as on Linux.

## How AskCtrl is made

AskCtrl is a one-person project by VoidedKN0X (VKNXWorks). Much of the code is written with the help of AI (Claude, by Anthropic). I decide what the app does, review the changes and use the app myself. Every change is listed in the [changelog](CHANGELOG.md), and you can read every line of code here.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/AskCtrl.git
   cd AskCtrl
   ```
2. Build the app and run the unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
   On Windows, use `gradlew.bat assembleDebug`. The tests run every API against `scripts/mock-server.py` (Python 3, standard library, bound to 127.0.0.1) when `python3` is available; no API keys or accounts are needed.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

**Trying the app without keys:** run `python3 -I scripts/mock-server.py --port 18765` on your computer and point AskCtrl's API addresses (Settings > Providers) or a server you add at it. It speaks the three APIs' streams; what you type steers it (`fail 401`, `overload`, `slow`, `search`, `markdown`, see the script).

**Dependency verification.** Every library and build plugin download is checked against the sha256 checksums in `gradle/verification-metadata.xml`, and the build fails on any mismatch. When you change a dependency, a plugin or the Gradle version, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), check the diff of the file it prints and commit it in the same push.

## Support the project

AskCtrl is free and open source. If it's useful to you, you can support development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). In the app, tap your profile picture: **About** at the bottom of the You page has **Support AskCtrl** and **Report a bug**, which opens the [issue tracker](https://github.com/VoidedKN0X/AskCtrl/issues). Please report bugs and ideas with the [bug report and feature request forms](https://github.com/VoidedKN0X/AskCtrl/issues/new/choose). Starring the repo helps too.

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| **AskCtrl** (this app) | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| BinCtrl | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| CordCtrl | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| ReelCtrl | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| SkyCtrl | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| TextCtrl | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

AskCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

AskCtrl uses your phone's own fonts; nothing is downloaded. Claude is a trademark of Anthropic; OpenAI and GPT are trademarks of OpenAI. AskCtrl is an independent app, not made or endorsed by either.
