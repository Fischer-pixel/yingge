# 影格 · Yingge

**把一句话，变成一部短剧。**

影格是一个开源的 Android 端 AI 短剧创作台：在手机的一块**节点画布**上用文字、图片、视频、配音搭出一条片子，也可以让内置 **Agent** 拆剧本、排分镜、调用生图 / 生视频 / 配音 / 转写工具、连好节点，最后**一键合成 9:16 竖屏成片**导出到相册。

<p>
  <img alt="AGPL-3.0" src="https://img.shields.io/badge/license-AGPL--3.0-8B5CF6" />
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-22D3EE" />
  <img alt="Kotlin 1.9" src="https://img.shields.io/badge/Kotlin-1.9.24-FF4D8D" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.10-34D399" />
  <a href="../../releases"><img alt="Release APK" src="https://img.shields.io/badge/下载-Release%20APK-8B5CF6" /></a>
</p>

[演示视频](docs/video/yingge-promo.mp4) · [竖屏展示](docs/video/yingge-showcase-vertical.mp4) · [工作原理](#工作原理) · [功能](#功能) · [开始构建](#开始构建) · [Roadmap](#roadmap) · [English](README.en.md)

[![影格开源宣传片](docs/screenshots/00-promo-poster.jpg)](docs/video/yingge-promo.mp4)

<p><sub>▲ 点击观看 44 秒演示片（<a href="docs/video/yingge-promo.mp4">带 BGM 版</a> · <a href="docs/video/yingge-promo-nobgm.mp4">无 BGM 版</a>）。片中所有产品画面都来自 Android 模拟器里的真实界面与真实导出的成片。另有 <a href="docs/video/yingge-showcase-vertical.mp4">25 秒 9:16 竖屏展示片</a>（含 HappyWan 生成的示例镜头，适合抖音 / 视频号 / 小红书）。</sub></p>

## 为什么是它

- **本地优先**：画布、素材、资产库、技能、聊天记录、API Key 全部留在本机私有目录，卸载即清；只有生成 / 识别 / 对话请求会发往云端。
- **一个 Key 就能用**：生图、生视频、TTS、ASR、LLM、联网检索、文档解析全部走阿里云百炼 DashScope，不需要自己拼五六家服务。
- **从画布一直到成片**：出片不再依赖电脑剪辑软件 —— 勾选视频节点、定好顺序、决定是否混入配音，合成 720P / 1080P 竖屏 MP4 直接进相册。
- **Agent 是真干活的**：不是聊天框套壳。Agent 通过工具直接读写画布（`get_canvas` / `add_node` / `connect_nodes` / `update_node` / `run_node` / `generate_image` / `generate_video` …），失败会保留现场、支持「请继续」。
- **开源但不欢迎闭源白嫖**：AGPL-3.0 + 商业授权双许可，详见 [License](#license)。

## 截图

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
<p><sub>首页 · 首次启动引导 · 节点画布 · Agent 编排 · 资产库 ｜ 合成成片 · 合成中 · 成片已导出 · 工具箱 · 技能库（另有 <a href="docs/screenshots/10-canvas-list.jpg">画布集合</a>）</sub></p>

## 工作原理

![影格工作原理](docs/diagrams/architecture.png)

<p><sub>可编辑源文件：<a href="docs/diagrams/architecture.drawio">docs/diagrams/architecture.drawio</a>（draw.io 打开）。</sub></p>

## 功能

| 模块 | 说明 |
| --- | --- |
| 节点画布 | 双指缩放、拖动平移、双击加节点、单指拖拽、节点连线、自动整理；底部「画布」Tab 是项目集合，可新建 / 重命名 / 复制 / 删除，冷启动恢复上次打开的画布 |
| 节点类型 | 文本、图片、视频、音频、生图、生视频、配音、语音转写；生成完成的视频 / 音频可在画布节点上直接播放 |
| 素材版本 | 同一节点多次生成保留历史素材；多版本卡片右上角显示「素材版本 N」，进入节点可切换版本并查看当次生成参数 |
| 参考资产 | 生视频提示词用 `@图1` / `@视频1` / `@音频1`（或 `@节点标题`）引用已连线素材；无 `@` 时沿用首帧图；内置 7 个官方 CosyVoice 参考音色 |
| 生成参数 | 生图尺寸、视频分辨率（480P / 720P / 1080P）可选；视频时长支持模型范围内任意整数（wan3.0-video 2–30 秒，happywan 2–45 秒） |
| **合成成片** | 画布菜单 / 底部「合成成片」：勾选视频节点并调整顺序，选择是否保留原声、是否混入画布配音，720P / 1080P 竖屏输出。基于 Media3 Transformer 在本机拼接与混音，完成后自动写入相册 `Movies/Yingge/`、自动记入资产库，并可通过系统分享面板发出（FileProvider） |
| Agent | OpenAI 兼容 `chat/completions` + function calling，最多 64 轮工具循环（可调）；默认 `qwen3.8-max`，支持 15 个模型与 5 档思考强度；工具可新建并命名画布、改尺寸 / 分辨率 / 时长 / 模型 / 音色、调用生图 / 生视频 / 配音 / 转写 / 联网检索 / 技能 |
| Agent 对话 | 发送即落盘并清空输入区，后台继续执行；失败保留已完成步骤与报错，可「请继续」或重新编辑上一轮；多轮记忆、历史对话切换 / 删除；消息可复制、重新生成、编辑上一条 |
| 语音输入 | Agent 输入框麦克风录音（最长 3 分钟，实时计时与波形），`qwen-audio-3.0-asr-flash` 转文字后回填输入框，不自动发送 |
| 文档解析 | 支持 PDF / DOCX / Markdown / TXT；发送后由执行链路解析一次（MD / TXT / DOCX 本地解析，PDF 优先百炼 PDF 理解，兜底 `PdfRenderer` + 视觉模型），解析结果随消息注入上下文 |
| 技能 | 内置 HappyWan PE、Wan3.0 社区经验、短剧分镜师、分镜转视频、角色设定师、口播编导、爆款复刻；支持导入 / 下载 `SKILL.md`，按需 `load_skill` 加载，不含可执行代码 |
| 原子工具 | 独立生图 / 生视频 / 配音 / 转写页面，产物自动存本地并进入资产库，可一键加入画布 |
| 资产库 | 全局汇总工具产物、画布生成版本、文本与本地导入；按图片 / 视频 / 音频 / 文本筛选，搜索、收藏、重命名、删除，可插入任意作品画布 |
| 首次启动引导 | 三页引导：认识影格 → 填入并验证百炼 Key → 选择起点（模板 / Agent / 先逛逛）；也可跳过或一键打开百炼控制台 |
| 安全存储 | 应用内保存的 API Key 使用 AndroidKeyStore（AES-256-GCM）加密后落盘，旧版明文自动迁移；release 构建的 `BuildConfig` 强制不内嵌任何密钥 |
| 本地优先 | 项目 JSON（带 `schemaVersion` 与迁移入口）+ 私有目录素材；可导出项目 JSON；提供系统 TTS / 听写兜底 |

Agent 上下文组装、压缩流水线、联网检索、文档解析等实现细节见 [docs/agent-context.md](docs/agent-context.md)。

## 模型

默认值来自构建期 `.env`，应用内「设置」可覆盖。

- 生图：`wan2.7-image`、`wan2.7-image-pro`、`qwen-image-3.0-pro`
- 视频：`wan3.0-video`（3/5/10/15/30s）、`happywan`（5/10/20/30/45s）
- TTS：`qwen-audio-3.0-tts-plus`（音色：灵心 / 鲁风）
- STT：`qwen-audio-3.0-asr-flash`（本地音频 Base64 直传，≤10MB / 5 分钟）
- Agent：`qwen3.8-max` 默认，另有 `qwen4-max`、`qwen3.7-max`、`qwen3.7-plus`、`qwen3.8-flash`、`qwen3.6-flash`、`glm-5.4`、`glm-5.3`、`glm-5.2`、`deepseek-v4-pro`、`deepseek-v4-pro-0813`、`deepseek-v4-flash-0731`、`deepseek-v4.1-flash`、`deepseek-v4.1-flash-1017` 与 `auto`
- 思考强度：关闭 / 低 / 中 / 高 / 极高（`enable_thinking=false` 或 `reasoning_effort=low|medium|high|xhigh`；GLM 部分型号强制思考，自动省略关闭参数）
- 工具辅助模型：默认 `qwen3.8-flash`，用于 `web_search` 与 PDF 解析，可在设置里更换

## 开始构建

要求：JDK 17+、Android SDK 35、Gradle 8.9（wrapper 已带）。

```bash
# 1. 配置密钥（不会入库）
cp .env.example .env
# 编辑 .env，填入 DASHSCOPE_API_KEY / DASHSCOPE_BASE_URL

# 2. 构建 debug
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

- **Release 签名**：在项目根目录创建 `keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`），`./gradlew assembleRelease` 会自动签名并开启 R8 混淆与资源压缩；没有该文件时输出未签名 APK。release 构建不会内嵌 `.env` 里的 Key。
- **CI / 发布**：`.github/workflows/ci.yml` 在 push / PR 时跑单元测试并上传 debug APK；`release.yml` 在推送 `v*` tag 时跑测试、用 Secrets（`ANDROID_KEYSTORE_BASE64` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD`）还原签名并发布 GitHub Release。
- **单元测试**：`./gradlew :app:testDebugUnitTest`（覆盖 token 估算、工具结果截断、上下文组装、项目 JSON 迁移、接口推导与成片文件名清洗）。
- **Windows + 中文目录**：项目已开启 `android.overridePathCheck=true`。若命令行找不到 JDK 17，可指向 Android Studio 自带 JBR：`JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ./gradlew assembleDebug`。受非 ASCII 路径影响，Gradle 单测 worker 在 Windows 中文目录下可能报 `ClassNotFoundException`，可在 ASCII 路径副本中运行，详见 [docs/verification.md](docs/verification.md)。

## 技能格式

推荐 `SKILL.md`：YAML frontmatter + 系统提示正文。在「技能库 → 导入 SKILL.md」安装，详情页可下载 `.md`：

```markdown
---
name: my-skill
title: 我的导演技能
emoji: ✦
description: 一句话说明
allowed-tools: get_canvas, add_node, connect_nodes, run_node, generate_image, generate_video
---

你是短剧导演。先调用 get_canvas 读取画布，
再把剧本拆成镜头，用 add_node 创建生图 / 生视频节点，
用 connect_nodes 连线，必要时 run_node 执行。
```

也兼容旧 JSON Manifest（`id` / `name` / `emoji` / `description` / `systemPrompt` / `allowedTools`）。`allowed-tools` 是白名单：技能只能调用列出的画布工具，留空表示不限制。技能不包含可执行代码。

内置技能中，`happywan-pe` 来自 HappyWan 官方 Skill，`wan3-video-guide` 是社区验证过的 Wan3.0 提示词、参考素材与镜头节奏经验摘要。

## 数据与隐私

- 作品、素材、技能、聊天记录：`filesDir/yingge/`（应用私有目录，卸载即删）；项目 JSON 带 `schemaVersion`，升级前自动迁移
- 资产库索引：`filesDir/yingge/assets/index.json`；导入 / 工具产物文件在 `filesDir/yingge/library/`
- 合成成片：临时文件在应用 `cacheDir/finalcut/`，成品写入相册 `Movies/Yingge/`（MediaStore，Android 10+；旧系统回退到应用外置私有目录），并复制一份登记到资产库
- 上传文档：待解析时原文件临时保存在 `filesDir/yingge/media/<作品id>/`，解析成功后替换为 Markdown 文本并删除原文件；PDF 仅在 Agent 执行链路解析时上传百炼一次
- Agent 语音输入：录音临时文件保存在 `cacheDir`，识别完成或取消失败后删除；仅在点「完成」识别时上传百炼一次
- 资产收录规则：工具产物自动入库；画布生成版本只引用作品原文件，不重复占空间；手动「存入资产库」会复制一份
- API Key：应用内保存的值经 AndroidKeyStore（AES-256-GCM）加密后写入 `SharedPreferences`（`api_key_enc`），旧明文自动迁移；`.env` 仅用于 debug 构建期注入，release 固定为空
- `.env`、`local.properties`、`keystore.properties`、`*.keystore` 均在 `.gitignore` 中
- 云端请求只发生在本机主动触发时

## 技术栈

Kotlin 1.9.24 · Jetpack Compose（BOM 2024.10）· Material 3 · Navigation Compose · Coil · Coroutines · Media3 Transformer 1.7.1 · AndroidKeyStore · JUnit 4

无 Room / 无 Retrofit：作品以 JSON 文件持久化，HTTP 使用 `HttpURLConnection`，减少依赖与构建负担。

## 目录

```
app/src/main/java/com/yingge/frame/
├── cloud/CloudAigc.kt            # 生图 / 视频 / TTS / STT / LLM
├── data/FinalCut.kt              # 合成成片（Media3 Transformer）与相册发布
├── data/SecretStore.kt           # AndroidKeyStore AES-GCM 加解密
├── data/ProjectMigrations.kt     # 作品 JSON schemaVersion 迁移
├── data/DocumentParser.kt        # 上传文档解析（MD/TXT/DOCX 本地，PDF 百炼 PDF 理解）
├── agent/AgentEngine.kt          # function calling 编排循环
├── agent/ContextAssembler.kt     # system / 消息信封 / 请求组装与压缩边界
├── agent/ContextCompactor.kt     # token 预算、工具结果裁剪与检查点摘要
├── agent/TokenMeter.kt           # token 估算与 usage 校准
├── agent/ToolResultTruncator.kt  # 工具结果 head/tail 截断
└── ui/                           # 首页 / 画布 / 资产 / Agent / 工具 / 技能 / 设置 / 引导
app/src/test/                     # JUnit 单元测试
docs/                             # 截图、工作原理图、演示视频、Agent 细节、验证状态
promo/                            # 演示片的 Remotion 工程（video-shotcraft 制作）
```

## 文档

- [docs/agent-context.md](docs/agent-context.md)：Agent 上下文组装与压缩、联网检索、语音输入、文档解析、内置参考音频
- [docs/verification.md](docs/verification.md)：单元测试清单与模拟器 / 真机验证记录
- [docs/diagrams/architecture.drawio](docs/diagrams/architecture.drawio)：工作原理图源文件
- [promo/SPEC.md](promo/SPEC.md)：演示片设计 SPEC、帧级时间轴与声音设计
- [docs/launch/README.md](docs/launch/README.md)：发布物料（各平台文案、Release 说明、媒体资料包、FAQ、发布清单）
- [docs/index.html](docs/index.html)：GitHub Pages 落地页（Pages 源选 `master` / `/docs`）
- [CHANGELOG 由 Release 生成](../../releases)

## Roadmap

发布后按需迭代，欢迎认领：

- Agent 付费生成前的确认与单次预算上限
- 后台任务（WorkManager / 前台服务）与断点续跑
- 分镜表视图（镜头列表批量编辑）
- 角色一致性（跨镜头参考同一角色资产）
- 项目打包导入导出（含媒体文件的 zip）
- 多语言（i18n）与 Kotlin 2.x / Compose 编译器迁移
- 模型 Provider 抽象，不再限定单一云端

## 贡献

- 提交 Issue 前请先搜索是否已有相同问题；附上机型、Android 版本、复现步骤与日志
- PR 请保持改动聚焦，补充或更新 `app/src/test` 下对应单测
- 首次提交 PR 即表示同意 [CLA.md](CLA.md)（用于双许可下的商业授权）

## License

- 本项目以 **GNU Affero General Public License v3.0（AGPL-3.0）** 开源，见 [LICENSE](LICENSE)。
- 如果你希望在闭源产品或服务中使用影格（包括但不限于把修改后的版本作为 SaaS 提供而不公开源码），需要另行取得**商业授权**，见 [COMMERCIAL.md](COMMERCIAL.md)。
- 第三方内容与依赖许可见 [NOTICE](NOTICE)。
