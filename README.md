# 影格 · Yingge

> 一格一镜，一画成片。

影格是一个开源的移动端 AI 短剧工作台：在手机上用**节点画布**把文字、画面、视频、配音连成一条片子，也可以让内置 **Agent** 拆剧本、建节点、调用生图 / 生视频 / TTS / STT 工具。

<p align="center">
  <img src="docs/screenshots/01-home.jpg" width="23%" />
  <img src="docs/screenshots/03-canvas.jpg" width="23%" />
  <img src="docs/screenshots/06-image-result.jpg" width="23%" />
  <img src="docs/screenshots/10-agent.jpg" width="23%" />
</p>
<p align="center"><sub>首页 · 节点画布 · 原子生图 · Agent</sub></p>

- 画布、素材、技能、聊天记录全部保存在本机
- 云端只负责模型推理（阿里云百炼 DashScope）
- 技能是可安装的 JSON Manifest：提示词 + 工具白名单，不含可执行代码

## 功能

| 模块 | 说明 |
| --- | --- |
| 无限画布 | 双指缩放、拖动平移、双击加节点、单指拖拽移动、节点连线、自动整理 |
| 节点类型 | 文本、图片、视频、音频、生图、生视频、配音、语音转写 |
| Agent | OpenAI 兼容 `chat/completions` + function calling，可读取画布事实，创建节点、连线、执行 |
| 技能 | 内置短剧分镜师、分镜转视频、角色设定师、口播编导、爆款复刻；支持导入/导出 JSON |
| 原子工具 | 独立生图 / 生视频 / 配音 / 转写页面，产物自动存本地，可一键加入画布 |
| 本地优先 | 项目 JSON + 私有目录素材；可导出项目 JSON（不含媒体文件） |
| 语音兜底 | 云端不可用时，可用系统 TTS 朗读、系统听写转文字 |

## 模型

默认值来自构建期 `.env`，应用内「设置」可覆盖。

- 生图：`wan2.7-image`、`wan2.7-image-pro`、`qwen-image-3.0-pro`
- 视频：`wan3.0-video`（3/5/10s）、`happywan`（5/10/20/30s）
- TTS：`qwen-audio-3.0-tts-plus`（音色：灵心 / 鲁风）
- STT：`qwen-audio-3.0-asr-flash`（本地音频 Base64 直传，≤10MB / 5 分钟）
- Agent：`qwen3.8-max`（可在设置里改为任意 OpenAI 兼容模型）

原生 AIGC 接口会从兼容模式 Base URL 自动推导：

```
https://<workspace>.cn-beijing.maas.aliyuncs.com/compatible-mode/v1
        ↓
https://<workspace>.cn-beijing.maas.aliyuncs.com/api/v1
```

## 构建

要求：JDK 17+、Android SDK 35、Gradle 8.9（wrapper 已带）。

```bash
# 1. 配置密钥（不会入库）
cp .env.example .env
# 编辑 .env，填入 DASHSCOPE_API_KEY / DASHSCOPE_BASE_URL

# 2. 构建
./gradlew assembleDebug
```

Windows + 中文目录：项目已开启 `android.overridePathCheck=true`。若命令行没有 JDK 17，可指向 Android Studio 自带 JBR：

```bash
JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

## 技能格式

把下面 JSON 保存后，在「技能库 → 导入 JSON」安装：

```json
{
  "id": "my-skill",
  "name": "我的导演技能",
  "emoji": "✦",
  "description": "一句话说明",
  "systemPrompt": "你是……先 get_canvas 读取画布，再用 add_node 建节点……",
  "allowedTools": [
    "get_canvas", "add_node", "connect_nodes", "run_node",
    "generate_image", "generate_video", "generate_tts"
  ]
}
```

`allowedTools` 是白名单：技能只能调用列出的画布工具。技能不包含可执行代码。

## 数据与隐私

- 作品、素材、技能、聊天记录：`filesDir/yingge/`（应用私有目录，卸载即删）
- API Key：构建期注入 `BuildConfig`，应用内覆盖值存在本机 `SharedPreferences`
- `.env`、`local.properties`、签名文件均在 `.gitignore` 中
- 云端请求只发生在本机主动触发生成 / 识别 / Agent 对话时

## 技术栈

Kotlin 1.9.24 · Jetpack Compose (BOM 2024.10) · Material 3 · Navigation Compose · Coil · Coroutines
无 Room / 无 Retrofit：作品以 JSON 文件持久化，HTTP 使用 `HttpURLConnection`，减少依赖与构建负担。

## 验证状态

- Debug 构建通过（AGP 8.7.2 / Gradle 8.9 / JDK 21 运行）
- 模拟器走通：首页、画布拖拽缩放、节点面板、工具页、技能库
- 应用内真实调用：生图落盘（2.3MB）、配音落盘（75KB mp3）
- 接口直连验证：生图 200、TTS 200、STT 200（TTS 音频回灌识别）、Agent function calling 正常返回 `tool_calls`
- 视频接口未跑付费任务；调用路径沿用同机 前作已验证的 `wan3.0-video` / `happywan` 实现

## 目录

```
app/src/main/java/com/yingge/frame/
├── cloud/CloudAigc.kt        # 生图 / 视频 / TTS / STT / LLM
├── data/                     # 模型、存储、仓库、技能
├── agent/AgentEngine.kt      # function calling 编排循环
└── ui/                       # 首页 / 画布 / Agent / 工具 / 技能 / 设置
```

## License

GPL-3.0
