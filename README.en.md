# Yingge (影格)

**Turn one sentence into a short drama.**

Yingge is an open-source AI short-drama studio for Android. On a single **node canvas** you wire text, images, videos and voice-over into a finished vertical film — or let the built-in **Agent** break down your script, plan shots, call image / video / TTS / STT tools, connect the nodes, and **compose a 9:16 MP4 straight into your gallery**.

<p>
  <img alt="AGPL-3.0" src="https://img.shields.io/badge/license-AGPL--3.0-8B5CF6" />
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-22D3EE" />
  <img alt="Kotlin 1.9" src="https://img.shields.io/badge/Kotlin-1.9.24-FF4D8D" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.10-34D399" />
  <a href="../../releases"><img alt="Release APK" src="https://img.shields.io/badge/Download-Release%20APK-8B5CF6" /></a>
</p>

[Promo video](docs/video/yingge-promo.mp4) · [Vertical showcase](docs/video/yingge-showcase-vertical.mp4) · [中文 README](README.md) · [Architecture](#architecture) · [Build](#build) · [License](#license)

[![Yingge promo](docs/screenshots/00-promo-poster.jpg)](docs/video/yingge-promo.mp4)

<p><sub>44s product film (also <a href="docs/video/yingge-promo-nobgm.mp4">no-BGM cut</a>). A 25s <a href="docs/video/yingge-showcase-vertical.mp4">9:16 vertical showcase</a> with HappyWan-generated sample shots is also included for social platforms.</sub></p>

## Highlights

- **Local-first**: canvases, media, asset library, skills, chats and API keys stay in the app's private storage. Only generation / recognition / chat requests go to the cloud.
- **One key, every model**: image generation, video generation, TTS, ASR, LLM, web search and PDF parsing all use Alibaba Cloud Bailian (DashScope). No multi-vendor setup.
- **Canvas to final cut**: pick video nodes in order, keep original audio and/or mix in voice-over, render 720P / 1080P portrait MP4 on-device with Media3 Transformer, save to `Movies/Yingge/`, record it in the asset library and share via FileProvider.
- **An Agent that actually works**: tool calling reads and writes the canvas directly (`get_canvas`, `add_node`, `connect_nodes`, `update_node`, `run_node`, `generate_image`, `generate_video`, `web_search`, `load_skill`). Failures keep their progress and can be resumed with "continue".
- **AGPL-3.0 + commercial license**: free to use and modify; closed-source commercial use needs a separate license (see [COMMERCIAL.md](COMMERCIAL.md)).

## Screenshots

<p>
  <img src="docs/screenshots/01-home.jpg" width="19%" />
  <img src="docs/screenshots/02-onboarding.jpg" width="19%" />
  <img src="docs/screenshots/03-canvas.jpg" width="19%" />
  <img src="docs/screenshots/07-agent.jpg" width="19%" />
  <img src="docs/screenshots/08-assets.jpg" width="19%" />
</p>
<p>
  <img src="docs/screenshots/04-finalcut-sheet.jpg" width="19%" />
  <img src="docs/screenshots/05-finalcut-progress.jpg" width="19%" />
  <img src="docs/screenshots/06-finalcut-done.jpg" width="19%" />
  <img src="docs/screenshots/09-tools.jpg" width="19%" />
  <img src="docs/screenshots/11-skills.jpg" width="19%" />
</p>

## Architecture

![Yingge architecture](docs/diagrams/architecture.png)

## Features

- **Node canvas**: pinch zoom, pan, double-tap to add, drag, connect; the Canvas tab is a project collection; last opened canvas is restored on cold start.
- **Node types**: text, image, video, audio, image generation, video generation, voice-over (TTS), transcription (STT). Generated video / audio plays inline on the node.
- **Asset versions**: every generation is kept; switch versions and inspect the parameters that produced each one.
- **Reference assets**: `@image1` / `@video1` / `@audio1` (or `@node title`) reference connected media in video prompts; 7 built-in official CosyVoice reference voices.
- **Final cut**: ordered concatenation + mixing via Media3 Transformer, 720P / 1080P portrait, saved to `Movies/Yingge/` (MediaStore) and registered in the asset library.
- **Agent**: OpenAI-compatible chat completions with function calling (up to 64 tool rounds, 15 switchable models, 5 thinking levels); token-budgeted context with checkpoint compaction that preserves the cached prefix; resumable on failure.
- **Voice input**: record up to 3 minutes with live timer and waveform, transcribe with `qwen-audio-3.0-asr-flash`, append to the input box for confirmation.
- **Document parsing**: PDF / DOCX / Markdown / TXT, parsed once by the agent pipeline (local for MD/TXT/DOCX, Bailian PDF understanding for PDFs, `PdfRenderer` + vision fallback), up to 60,000 chars injected per document.
- **Skills**: installable `SKILL.md` (YAML frontmatter + prompt, no executable code), `allowed-tools` whitelist, on-demand `load_skill`. Built-ins include HappyWan PE, Wan3.0 guide, storyboard director, storyboard-to-video, character designer, talking-head director, viral remake.
- **Asset library & standalone tools**: image / video / voice-over / transcription tools save to the library and can be inserted into any canvas.
- **Onboarding**: 3-page first-run flow (welcome → validate BaiLian key → pick a starting point).
- **Secure key storage**: in-app API keys are encrypted with AndroidKeyStore (AES-256-GCM); release builds never embed keys in `BuildConfig`.
- **Schema migrations**: project JSON carries `schemaVersion` with a migration entry point (`ProjectMigrations`).

More on the agent internals: [docs/agent-context.md](docs/agent-context.md). Verification log: [docs/verification.md](docs/verification.md). Launch kit (Chinese platform copy, press kit, FAQ, release checklist): [docs/launch/README.md](docs/launch/README.md).

## Build

Requirements: JDK 17+, Android SDK 35, Gradle 8.9 (wrapper included).

```bash
cp .env.example .env
# put DASHSCOPE_API_KEY / DASHSCOPE_BASE_URL into .env

./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

- **Release signing**: create `keystore.properties` in the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). `./gradlew assembleRelease` enables R8 + resource shrinking and signs automatically; without the file it produces an unsigned APK. Release builds force empty key fields.
- **CI / Release**: `.github/workflows/ci.yml` runs unit tests and uploads the debug APK; `release.yml` runs on `v*` tags, restores the keystore from Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`), builds and publishes a GitHub Release.
- **Tests**: `./gradlew :app:testDebugUnitTest` (27 JUnit tests over token metering, tool-result truncation, context assembly, project JSON migration, endpoint derivation and final-cut naming).
- **Windows + non-ASCII path**: `android.overridePathCheck=true` is enabled. Gradle's test worker may hit `ClassNotFoundException` under non-ASCII paths on Windows; run tests from an ASCII-path copy or via `JUnitCore` (see docs/verification.md).

## Data & privacy

- Projects, media, skills, chats: `filesDir/yingge/` (private, removed on uninstall).
- Asset index: `filesDir/yingge/assets/index.json`; imported / tool outputs in `filesDir/yingge/library/`.
- Final cuts: temp files in `cacheDir/finalcut/`, published to `Movies/Yingge/` and copied into the library.
- API keys: stored in `SharedPreferences` encrypted with AndroidKeyStore (`api_key_enc`); legacy plaintext is migrated on read.
- Cloud requests happen only when you trigger generation, recognition or a chat turn.
- `.env`, `local.properties`, `keystore.properties`, `*.keystore` are git-ignored.

## Tech stack

Kotlin 1.9.24 · Jetpack Compose (BOM 2024.10) · Material 3 · Navigation Compose · Coil · Coroutines · Media3 Transformer 1.7.1 · AndroidKeyStore · JUnit 4. No Room, no Retrofit: JSON files for persistence, `HttpURLConnection` for HTTP.

## Roadmap

- Confirmation & per-run budget cap before paid generations
- Background jobs (WorkManager / foreground service) with resume
- Storyboard table view (bulk shot editing)
- Character consistency across shots
- Project import / export as zip including media
- i18n and Kotlin 2.x / Compose compiler migration
- Provider abstraction beyond a single cloud

## License

- Open source under **GNU Affero General Public License v3.0 (AGPL-3.0)**, see [LICENSE](LICENSE).
- Closed-source commercial use (including offering a modified version as a network service without releasing source) requires a separate **commercial license**, see [COMMERCIAL.md](COMMERCIAL.md).
- Third-party content and dependency licenses: [NOTICE](NOTICE). First-time PRs agree to [CLA.md](CLA.md).
