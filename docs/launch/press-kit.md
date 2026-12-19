# 媒体与博主资料包（Press Kit）

> 给报道、测评、视频制作直接引用。所有产品界面截图与演示片来自真实运行画面；`docs/launch/assets/still-rooftop.jpg`、`hero-horizontal.jpg` 与 `clips/` 是使用 HappyWan 生成的原创示例画面，不属于产品界面，引用时请标注。

## 一句话

影格（Yingge）是一个开源的 Android 端 AI 短剧创作台：在手机节点画布上编排素材，或让 Agent 拆需求、调工具、连节点，最后一键在本机合成 9:16 竖屏成片。

## 标准简介

**50 字**

开源 Android AI 短剧创作台：节点画布 + Agent 工具编排 + 手机本机合成 9:16 成片，一个百炼 Key 跑通全流程。

**150 字**

影格（Yingge）把 AI 短剧的全流程放进 Android 手机：在节点画布上摆放文本、图片、视频与配音，或让内置 Agent 拆剧本、排分镜、调用生图 / 生视频 / 配音 / 转写工具并自动连线；拍完后选择视频节点排序，本机合成 720P / 1080P 竖屏 MP4，自动存入相册并进入资产库。数据默认留在本地，开源协议 AGPL-3.0 + 商业授权双许可，模型调用使用用户自己的阿里云百炼 API Key。

**English blurb**

Yingge is an open-source Android studio for AI short dramas: a node canvas, a tool-calling Agent that plans shots and runs image / video / voice models, and an on-device 9:16 final cut saved straight to the gallery. One Alibaba Cloud Bailian API key covers generation, TTS, ASR, chat, web search and document parsing; projects and media stay on the device.

## 关键事实

| 项目 | 内容 |
| --- | --- |
| 名称 | 影格（Yingge），中文读音 yǐng gé |
| 类型 | AI 短剧创作 / 节点画布 / Agent 工具编排 / 本地成片合成 |
| 平台 | Android 10 及以上（安装包 `minSdk 28`，旧系统成片回退到应用外置私有目录） |
| 当前版本 | v0.1.0（versionName `0.1.0`，包名 `com.yingge.frame`） |
| 价格 | 开源免费；模型调用由用户向阿里云百炼按实际用量付费（自带 API Key，应用不内置 Key） |
| 开源协议 | GNU AGPL-3.0 + 商业授权双许可（[LICENSE](../../LICENSE)、[COMMERCIAL.md](../../COMMERCIAL.md)、[CLA.md](../../CLA.md)） |
| 仓库 | https://github.com/Fischer-pixel/yingge |
| 下载 | GitHub Releases（APK）；源码编译见 README「开始构建」 |
| 界面语言 | 简体中文（英文界面在 Roadmap） |
| 首次发布 | 2026 年 12 月 |
| 联系方式 | 仅 GitHub Issues / Discussions（不公开个人邮箱或电话） |

## 数字一览

- 8 种节点：文本、图片、视频、音频、生图、生视频、配音、语音转写
- 12 个 Agent 工具，其中 4 个基础工具（`get_canvas`、`update_node`、`load_skill`、`web_search`）在任意技能白名单下都可用
- Agent 工具循环上限默认 64 轮（1–200 可调）；默认模型 `qwen3.8-max`，共 15 个模型与 5 档思考强度
- 7 个内置技能：短剧分镜师、分镜转视频、角色设定师、口播编导、爆款复刻、HappyWan PE、Wan3.0 社区经验；支持导入 `SKILL.md`
- 成片规格：9:16 竖屏，720P / 1080P，H.264 + AAC；视频模型时长 `wan3.0-video` 2–30 秒、`happywan` 2–45 秒
- 27 个 JUnit 单元测试；真机 / 模拟器验证清单见 [docs/verification.md](../verification.md)

## 核心差异点

1. **画布到成片的一条链路**：多数 AI 视频工具停在“生成片段”，影格把视频节点排序、保留原声 / 混入配音、本机合成 9:16 MP4、写入相册与资产库、系统分享都做完了。
2. **Agent 直接操作画布**：不是聊天框套壳。工具读写画布节点、连线、参数并执行生成；失败保留已完成步骤，支持「请继续」与重新编辑整轮替换。
3. **一个 Key 跑全流程**：生图、视频、TTS、ASR、LLM、联网检索、PDF 解析全部走阿里云百炼 DashScope，普通 Key 与 Token Plan Key 均可用。
4. **本地优先与安全存储**：作品、素材、技能、对话都在应用私有目录，卸载即清；Key 用 AndroidKeyStore AES-256-GCM 加密，release 包不内嵌任何密钥。
5. **上下文工程可查**：稳定前缀吃缓存、每条用户消息携带时间与画布快照信封、token 估算校准、旧工具结果 head/tail 裁剪与检查点摘要，完整文档见 [docs/agent-context.md](../agent-context.md)。
6. **真开源**：AGPL-3.0 + 商业授权双许可，可自部署与审计；技能只包含提示词与工具白名单，无可执行代码。

## 功能清单（按模块）

| 模块 | 说明 |
| --- | --- |
| 节点画布 | 缩放、平移、双击加节点、拖拽、连线、自动整理；多画布集合，冷启动恢复上次打开 |
| 素材与版本 | 同一节点多次生成保留历史版本与生成参数；全局资产库支持筛选、搜索、收藏、重命名、删除、跨作品复用、本地导入 |
| 合成成片 | Media3 Transformer 本机拼接与混音；720P / 1080P；自动写入 `Movies/Yingge/`、资产库；FileProvider 分享 |
| Agent | OpenAI 兼容 function calling；工具可改尺寸 / 分辨率 / 时长 / 模型 / 音色；新建画布并复制对话；失败续做 |
| 对话体验 | 发送即落盘、清空输入区；失败轨迹保留；消息复制、重新生成、编辑上一条；历史会话切换 / 删除 |
| 语音与文档 | 输入框录音转文字（`qwen-audio-3.0-asr-flash`）；PDF / DOCX / Markdown / TXT 文档解析并注入上下文 |
| 联网检索 | `web_search` 走百炼联网搜索，返回摘要与 `search_count` |
| 技能 | 7 个内置技能；导入 / 下载 `SKILL.md`；按需 `load_skill` 加载；`allowed-tools` 白名单 |
| 原子工具 | 独立生图 / 生视频 / 配音 / 转写页面，产物自动入库并可加入画布 |
| 首次启动引导 | 三页引导：认识影格 → 填写并验证百炼 Key → 选择起点（模板 / Agent / 先逛逛） |

## 模型支持（阿里云百炼 DashScope）

- **生图**：`wan2.7-image`、`wan2.7-image-pro`、`qwen-image-3.0-pro`
- **视频**：`wan3.0-video`（2–30s）、`happywan`（2–45s）
- **配音**：`qwen-audio-3.0-tts-plus`（灵心·女声 / 鲁风·男声），另有 7 个官方 CosyVoice 参考音色
- **语音识别**：`qwen-audio-3.0-asr-flash`
- **对话**：默认 `qwen3.8-max`；另有 `qwen4-max`、`qwen3.7-max`、`qwen3.7-plus`、`qwen3.8-flash`、`qwen3.6-flash`、`glm-5.4`、`glm-5.3`、`glm-5.2`、`deepseek-v4-pro`、`deepseek-v4-pro-0813`、`deepseek-v4-flash-0731`、`deepseek-v4.1-flash`、`deepseek-v4.1-flash-1017`、`auto`
- **工具辅助模型**：默认 `qwen3.8-flash`（联网检索、PDF 解析）

## 已知限制（如实引用）

- 需要用户自备阿里云百炼 API Key，生成与识别按百炼计费；没有免 Key 的官方托管额度。
- 仅 Android 10+，暂无 iOS / 桌面端 / 多端同步。
- 界面目前为简体中文。
- 没有常驻前台服务：应用被系统彻底结束时进行中的生成会中断，已完成步骤会保留，可重新「请继续」或重试节点。
- 只支持阿里云百炼一家模型 Provider；精剪、字幕条、片头片尾尚未内置。
- Token Plan 额度用尽时，视频 / 图片生成会被平台拒绝（返回 429 insufficient_quota），需等额度重置或购买用量包。

## 视觉素材索引

| 素材 | 路径 | 说明 |
| --- | --- | --- |
| 16:9 宣传片（带 BGM） | `docs/video/yingge-promo.mp4` | 1920×1080 · 30fps · 44.48s · 32.2MB |
| 16:9 宣传片（无 BGM） | `docs/video/yingge-promo-nobgm.mp4` | 同上，无 BGM 版，保留音效 |
| 9:16 竖屏展示片 | `docs/video/yingge-showcase-vertical.mp4` | 1080×1920 · 30fps · 25.0s · 15.5MB，含 HappyWan 示例镜头与真实界面 |
| 宣传片海报帧 | `docs/screenshots/00-promo-poster.jpg` | 1920×1080 |
| 真实界面截图 11 张 | `docs/screenshots/01-home.jpg` … `11-skills.jpg` | 1080×2400，模拟器 / 真机运行画面 |
| 工作原理图 | `docs/diagrams/architecture.png`（另有 `.svg` / `.drawio`） | 架构与上下文流程 |
| OG 封面 / 链接卡片 | `docs/launch/assets/og-cover.png` | 1280×640 |
| 竖版海报 | `docs/launch/assets/poster-9x16.png` | 1080×1920 |
| 小红书封面 | `docs/launch/assets/cover-xhs-3x4.png` | 1080×1440 |
| 横版剧照 | `docs/launch/assets/hero-horizontal.jpg` | 1280×720，左侧留字区 |
| 竖版剧照 | `docs/launch/assets/still-rooftop.jpg` | 720×1280 |
| 示例镜头原始素材 | `docs/launch/assets/clips/rooftop-01…03*.mp4` | 720×1280 · 24fps · 5.04s，HappyWan 生成 |
| Logo | `docs/launch/assets/icon.svg` | 深色底圆角方形 + 渐变胶片画框与节点连线 |

## 截图说明（配图时可直接作 caption）

- `01-home.jpg`：首页
- `02-onboarding.jpg`：首次启动引导（三页）
- `03-canvas.jpg`：节点画布
- `04-finalcut-sheet.jpg`：合成成片 · 勾选镜头与排序
- `05-finalcut-progress.jpg`：合成中 · 进度
- `06-finalcut-done.jpg`：成片已导出 · 保存位置与分享入口
- `07-agent.jpg`：Agent 对话与工具调用
- `08-assets.jpg`：资产库
- `09-tools.jpg`：原子工具页
- `10-canvas-list.jpg`：画布项目集合
- `11-skills.jpg`：技能库
- `00-promo-poster.jpg`：宣传片海报帧

## 品牌规范

- 名称写法：中文「影格」，英文「Yingge」；首次出现可写「影格（Yingge）」，不要写成「影格APP」作为专有名。
- 主色：背景 `#07070C`；强调渐变 `#8B5CF6 → #22D3EE → #FF4D8D`。
- Logo：优先使用 `docs/launch/assets/icon.svg`，请勿拉伸、改色或添加描边；小尺寸场景可使用深色底圆角方形版本。
- 字体：中文使用系统无衬线（微软雅黑 / 苹方），代码与数字可用等宽字体。
- 引用规范：报道、测评、视频中请注明「影格 Yingge」并附仓库或 Releases 链接；使用示例镜头（`clips/`、`still-rooftop.jpg`、`hero-horizontal.jpg`）时请说明为 HappyWan 生成的示例内容。
- 视觉素材可用于报道影格，允许转载截图与宣传片片段；如需修改画面或用于其他产品宣传请先通过 GitHub Issues 联系。

## 可直接引用的事实核查

- 仓库公开可读，根提交起每个提交都包含 AGPL-3.0 `LICENSE`；
- release 构建的 `BuildConfig` 中 `DASHSCOPE_API_KEY` / `DASHSCOPE_BASE_URL` 强制为空字符串，不内嵌任何密钥；
- `.env`、`local.properties`、`keystore.properties`、`*.keystore` 均在 `.gitignore` 中，从未入库；
- 成片文件名格式：`yingge-<作品名清洗后>-<yyyyMMdd-HHmmss>.mp4`，保存在相册 `Movies/Yingge/`；
- 单元测试命令：`./gradlew :app:testDebugUnitTest`；Release 签名与 CI 说明见 README。
