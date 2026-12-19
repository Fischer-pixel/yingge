# English launch copy

Repo: `https://github.com/Fischer-pixel/yingge`
Releases: `https://github.com/Fischer-pixel/yingge/releases`
Assets: `docs/launch/assets/`, `docs/screenshots/`, `docs/video/yingge-promo.mp4`, `docs/video/yingge-showcase-vertical.mp4`.
Landing page (after enabling GitHub Pages from `/docs`): `https://fischer-pixel.github.io/yingge/`

---

## 1. Product Hunt

**Name**: Yingge

**Tagline (60 chars)**: Turn one sentence into a finished vertical short drama

**Topics**: Android, Open Source, Artificial Intelligence, Video, Developer Tools

**Description (260 chars)**:

Yingge is an open-source Android studio for AI short dramas. A node canvas, a tool-calling Agent that plans shots and runs image / video / voice models, and an on-device 9:16 final cut saved straight to your gallery. One API key, local-first data.

**First comment (maker)**

Hi Product Hunt — I built Yingge because making an AI short drama on a phone still meant juggling four apps and a desktop editor.

Yingge puts the whole pipeline on one canvas:
- You describe the story (or let the Agent read a script / PDF).
- The Agent uses 12 tools to read the canvas, add and wire nodes, update parameters, generate images / video / voice-over, and search the web.
- When the shots look right, Final Cut stitches the selected video nodes, keeps or mixes audio, and renders a 720P / 1080P vertical MP4 to `Movies/Yingge/` on the phone.

Everything is local-first: projects, media, asset library, chats and the API key stay in the app's private storage. Models are called through Alibaba Cloud Bailian (DashScope) with your own key — text, image, video, TTS, ASR, web search and PDF parsing all use the same key. The UI is in Chinese for now; an English UI is on the roadmap.

It is AGPL-3.0 with a commercial dual license. The APK is on GitHub Releases. Happy to answer anything about the Agent loop, context compaction or Media3 pipeline — and I would love feedback on what to build next.

---

## 2. Show HN

**Title**: Show HN: Yingge – Open-source Android studio that turns a sentence into a short drama

**Body**:

Hi HN, I've been building Yingge, an Android app (Kotlin + Jetpack Compose) that tries to collapse the "AI short drama" workflow onto a phone.

What's inside:
- A node canvas with 8 node types (text, image, video, audio, image-gen, video-gen, TTS, STT), reusable versions per node, an asset library and multiple canvases.
- An Agent loop using OpenAI-compatible function calling (12 tools, up to 64 rounds). Tools mutate the canvas directly. Failures persist their partial steps so you can send "continue", or re-edit the last turn to replace it.
- Context engineering you might find interesting: stable system prompt + tools prefix for provider prefix caching, per-message environment envelope (time + canvas snapshot), token estimation calibrated from `usage.prompt_tokens`, deterministic head/tail truncation of old tool results, then checkpoint summarisation when still over budget. Notes in `docs/agent-context.md`.
- Final Cut on-device with Media3 Transformer: pick video nodes in order, keep original audio and/or mix voice-over, render 9:16 720P/1080P H.264+AAC, write to the gallery, register in the asset library and share via FileProvider.
- Local-first storage: JSON project files, no Room/Retrofit, keys encrypted with AndroidKeyStore.

Constraints, honestly:
- BYOK: every model call goes to Alibaba Cloud Bailian (DashScope) with your own key. Text, image, video, TTS, ASR and web search are billed by Bailian. There is no offline generation.
- Android 10+ only; no iOS or desktop app.
- No foreground service yet, so if Android kills the app mid-run the generation stops (you can resume).
- UI is Chinese-only for now. AGPL-3.0 + commercial license.

Repo and APK: https://github.com/Fischer-pixel/yingge

I'm mainly looking for feedback on the canvas/Agent UX and on which provider abstraction or editing features matter most. Thanks for reading.

---

## 3. Reddit

### r/LocalLLaMA

**Title**: I built an open-source Android app that runs a tool-calling Agent over a node canvas to generate short dramas

**Body**:

Sharing a side project: Yingge (https://github.com/Fischer-pixel/yingge), an AGPL-3.0 Android app in Kotlin/Compose.

Instead of a chat box, the Agent works on a canvas of nodes (text, image, video, audio, generators). It has 12 tools: get_canvas, add_node, update_node, connect_nodes, run_node, generate_image, generate_video, generate_tts, add_reference_audio, create_canvas, web_search, load_skill. Up to 64 tool rounds; failed runs keep completed steps and can be resumed by saying "continue".

Context handling (probably the part this sub cares about):
- System prompt + tool definitions are stable across turns for prefix caching.
- Per-message `<environment_context>` carries current time/timezone and a canvas snapshot; the device profile lives in the system prompt.
- Token estimates are heuristic (CJK 1.05/char, ASCII 3.8 chars/token) and calibrated with a 0.7/0.3 EMA against `usage.prompt_tokens`.
- Over budget: truncate older tool results deterministically (60% head + 20% tail), then ask the same model for a checkpoint summary reusing the exact same system+tools+prefix. Summaries persist and pinned skill blocks survive compaction.

Models are BYOK through Alibaba Cloud Bailian (Qwen / Wan / HappyWan etc.) — not local models. Final Cut (video concat + audio mix) runs on-device via Media3, output goes to the gallery as 9:16 MP4. UI is Chinese-only right now.

It is my first public release. Feedback on the Agent/context design would be great; happy to share more details or benchmarks.

### r/SideProject

**Title**: Yingge – open-source Android app that turns one sentence into a vertical short drama

**Body**:

I shipped v0.1.0 of Yingge, an open-source Android AI short-drama studio:

- Describe a story; a built-in Agent plans shots, adds and connects canvas nodes, and calls image / video / voice models.
- Edit anything manually on a zoomable node canvas with material versions and an asset library.
- Select video nodes, choose original audio / voice-over mix, render 9:16 720P/1080P MP4 on-device, auto-save to the gallery and share.
- Local-first data, BYOK via Alibaba Cloud Bailian, AGPL-3.0 + commercial dual license.

Android 10+, APK on GitHub Releases: https://github.com/Fischer-pixel/yingge

Would love blunt feedback on the onboarding (currently Chinese) and whether a hosted trial is needed.

### r/androidapps

**Title**: Yingge – open-source AI short-drama studio for Android (node canvas + Agent + on-device 9:16 final cut)

**Body**:

An Android app I've been working on, free and open source (AGPL-3.0):

- Node canvas: text / image / video / audio / image-gen / video-gen / TTS / STT nodes, pinch zoom, drag, connect, material versions, asset library, multiple canvases.
- Built-in Agent with tool calling: reads and edits the canvas, runs generation, web search, skill loading, document parsing (PDF/DOCX/MD/TXT), voice input.
- Final Cut: select video nodes in order, keep original audio or mix in TTS voice-over, render 720P/1080P 9:16 MP4 on-device via Media3 Transformer, saved to Movies/Yingge and shareable via the system share sheet.
- Local-first: projects and media stay in private storage; API key encrypted with AndroidKeyStore; release builds embed no keys.
- Requires your own Alibaba Cloud Bailian API key (bring-your-own-key; model calls billed by Bailian). Android 10+.

UI is Chinese only for now. APK: https://github.com/Fischer-pixel/yingge/releases

If you try it, the two things I most want to know: is the three-step onboarding clear enough, and where does Final Cut fail on your device?

---

## 4. X / Twitter thread

1/ I built an open-source Android app that turns one sentence into a finished vertical short drama — node canvas + tool-calling Agent + on-device Final Cut. Free, AGPL-3.0. Demo and APK: https://github.com/Fischer-pixel/yingge

2/ The Agent isn't a chat wrapper. 12 tools read and write the canvas directly: add/update/connect nodes, run image / video / TTS generation, web search, load skills. Up to 64 tool rounds; failed runs keep their progress so you can say "continue".

3/ When the shots look right, Final Cut stitches the selected video nodes with Media3 Transformer on the phone, keeps original audio or mixes voice-over, and writes a 9:16 720P/1080P MP4 to your gallery.

4/ Local-first: projects, media, skills and chats stay on device; the API key is encrypted with AndroidKeyStore. Models go through Alibaba Cloud Bailian with your own key — image, video, TTS, ASR, LLM, search and PDF parsing all on one key.

5/ Honest limits for v0.1.0: Android 10+ only, Chinese UI, no iOS, BYOK required, no foreground service yet. Roadmap and architecture notes are in the repo — feedback very welcome.

---

## 5. GitHub repository About

**Description**

Open-source Android AI short-drama studio: node canvas + tool-calling Agent + on-device 9:16 final cut.

**Topics**

`android` `kotlin` `jetpack-compose` `ai-agent` `function-calling` `short-drama` `video-generation` `image-generation` `tts` `asr` `media3` `dashscope` `bailian` `happywan` `agpl` `local-first`

**Website**

Set to the GitHub Pages URL after enabling Pages (`/docs`).
