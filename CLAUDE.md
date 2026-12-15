# AskCtrl

Private AI chat client for Claude (Anthropic), OpenAI and OpenAI-compatible servers (Ollama, OpenRouter, llama.cpp…) with the user's own API keys, in the VKNXWorks Ctrl series. The Android port of AskCtrl-Linux (Rust/GTK, `~/AskCtrl-Linux` on the dev PC): same features, strings and backup format where Android allows. Kotlin, Jetpack Compose, Material 3, manual DI (`AppContainer`), DataStore for settings (one JSON value), sealed files for chats. Template: DocCtrl.

## Layout

- `data/core/` is pure Kotlin (no Android imports), tested on the JVM; ports of AskCtrl-Linux's `src/core`:
  - `Sse.kt` (Server-Sent Events, split anywhere), `Chat.kt` (conversation tree: branches, path, siblings, Markdown export, search, snippet; Linux's JSON field names), `Models.kt` (known models, prices, cost, adaptive thinking, efforts).
  - `Api.kt`: request bodies for Claude Messages, OpenAI Responses and Chat Completions; stream parsers (`AnthropicStream`, `ResponsesStream`, `ChatStream`) to the same `Ev`s; error and model-list parsing.
  - `Http.kt`: `HttpURLConnection` (no OkHttp), streaming, `pause_turn` continuation, the OpenAI reasoning-summary retry, cancel (`HttpCall`), no redirects, keys only in headers, never logged.
  - `Markdown.kt` (blocks + inline tree), `Latex.kt` (TeX to Unicode), `Highlight.kt` (code tokens and colours).
- `data/store/`: `ChatStore` (chats/blobs/projects sealed with the data key, in memory as StateFlows), `ApiKeys` (own Keystore key, `api_keys.bin`), `UsageCounter` (Linux's usage.json format), `Providers`.
- `data/Generator.kt` (answers being written: one per chat, in the app scope, live state throttled to 80 ms), `data/Attachments.kt` (Uris to sealed attachments; images scaled to 1568 px / JPEG).
- `data/settings/`: `AppSettings` (Linux Prefs + Android privacy), `SettingsBackup` (Linux's `"app":"AskCtrl","format":1` file both ways; privacy only stricter).
- `ui/chat/` (ChatScreen, MdView, ModelPicker, Drafts), `ui/chats/`, `ui/projects/`, `ui/usage/`, `ui/settings/` (You, Settings, Providers/Provider/About you, Backup), shared Ctrl code in `ui/theme`, `ui/components`, `ui/lock`.

## Hard rules

- **Network only to the providers the user set up.** No other host, no analytics. Never log or back up a key; never follow redirects.
- **Tests never use real API keys, accounts or servers:** `scripts/mock-server.py` (127.0.0.1) stands in for all three APIs.
- **Google-free**, telemetry-free, no WebView. arm64-v8a only (`-Pctrl.emulatorAbi=x86_64` exists for local emulator tests only).
- Permissions: INTERNET, USE_BIOMETRIC, HIDE_OVERLAY_WINDOWS only (CI checks the list).
- Every user-facing string in `strings.xml` in en/nl/fr/de. New strings: add them to `~/ctrl-android-tools/askctrl-strings.py` and run `android-strings.py` (translations from AskCtrl-Linux's `data/i18n`). Plurals are one/other string pairs (`plural()`), like Linux.
- Settings open only from the profile picture. The backup format stays compatible with AskCtrl-Linux.

## Tests

`./gradlew testDebugUnitTest`: JUnit 4 tests for `data/` (Linux's tests and SSE fixtures in `app/src/test/resources/fixtures`), plus `MockServerTest` against `scripts/mock-server.py` (skipped without python3).

## Build, signing, releasing, changelog

As DocCtrl: AGP 9.5.1, Gradle 9.9.2, Kotlin 2.4.21, Compose BOM 2026.09.00, compileSdk 37, minSdk 35, targetSdk 36; dependency verification in `gradle/verification-metadata.xml` (same dependency set as the template); `build.yml` with an unsigned build job and a separate sign job checking `EXPECTED_CERT_SHA256` (must match README.md and SECURITY.md); a release only when `versionName` is bumped, with a CHANGELOG section for it. Icon: `python3 -I scripts/make-icon.py app/src/main/res`.
