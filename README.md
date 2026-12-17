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
- 技能是可安装的 `SKILL.md`（YAML frontmatter + 提示词）或 JSON Manifest，不含可执行代码

## 功能

| 模块 | 说明 |
| --- | --- |
| 无限画布 | 双指缩放、拖动平移、双击加节点、单指拖拽移动、节点连线、自动整理 |
| 画布入口 | 底部「画布」Tab 是项目集合，可新建画布、重命名 / 复制 / 删除；点开任意画布进入编辑器；最后一次打开的画布会记在本机，冷启动后从首页进入 Agent 也对应它 |
| 节点类型 | 文本、图片、视频、音频、生图、生视频、配音、语音转写 |
| 素材版本 | 同一节点多次生成会保留历史素材；多版本时卡片右上角显示「素材版本 N」，点击进入节点可在底部切换版本并查看该次生成参数 |
| 直接播放 | 生成完成的视频 / 音频可在画布节点上直接点击播放，无需先进入节点；节点编辑器内也会自动预览视频 |
| 参考资产 | 生视频提示词用 `@图1` / `@视频1` / `@音频1`（或 `@节点标题`）引用已连线素材；无 `@` 时沿用首帧图 |
| 生成参数 | 生图尺寸、视频分辨率（480P/720P/1080P）可选；视频时长支持模型范围内任意整数（wan3.0-video 2–30 秒，happywan 2–45 秒） |
| Agent | OpenAI 兼容 `chat/completions` + function calling，默认最多 64 轮工具循环（设置可调）；支持 15 个可切换模型、5 档思考强度、图片上传、Markdown 渲染（含表格）；工具可新建并命名画布、选择内置参考音色、读写尺寸 / 分辨率 / 时长 / 模型 / 音色等画布参数；`web_search` 可调用百炼联网检索；按 token 级上下文窗口（默认 400k，可调 200k–1M）自动裁剪旧工具结果并压缩为检查点摘要，支持 `load_skill` 技能按需加载 |
| 对话 | 发送后用户消息立即落盘并显示、输入区立即清空；Agent 在后台继续执行，离开 Agent 页面再进入仍能看到进行中或已完成的结果；工具调用的中间输出不展示，只显示工具步骤与最终总结；执行失败会保留已完成步骤并把报错作为消息落盘展示，之后可发送「请继续」接着做，或重新编辑上一条清除错误轨迹并替换该轮历史；多轮记忆；可查看、切换、删除历史对话；消息气泡下方支持复制、重新生成与编辑上一条（重新编辑入口在最新用户消息下方），正文支持长按选择部分文字 |
| 语音输入 | Agent 输入框右侧麦克风可录音（最长 3 分钟，实时计时与波形），完成后用 `qwen-audio-3.0-asr-flash` 转成文字追加到输入框，由用户确认后再发送，不自动发出 |
| 文档解析 | Agent 输入区可上传 PDF / Word（.docx）/ Markdown / TXT；选中时只复制原文件并标记「发送后解析」，发送后在 Agent 执行链路里解析（MD/TXT/DOCX 本地解析，PDF 调用百炼 PDF 理解，支持扫描件）；解析文本存本机并随对应消息注入上下文，单文档最多保留 60,000 字 |
| 技能 | 内置 HappyWan PE、Wan3.0 社区经验、短剧分镜师、分镜转视频、角色设定师、口播编导、爆款复刻；支持导入/下载 `.md` 与 JSON |
| 原子工具 | 独立生图 / 生视频 / 配音 / 转写页面，产物自动存本地并自动进入资产库，可一键加入画布 |
| 资产库 | 底部「资产」Tab 全局汇总工具产物、画布生成版本、文本和本地导入；按图片 / 视频 / 音频 / 文本筛选，支持搜索、收藏、重命名、删除；可一键插入任意作品画布，内置 7 个官方音色 |
| 本地优先 | 项目 JSON + 私有目录素材；可导出项目 JSON（不含媒体文件） |
| 语音兜底 | 云端不可用时，可用系统 TTS 朗读、系统听写转文字 |

## 模型

默认值来自构建期 `.env`，应用内「设置」可覆盖。

- 生图：`wan2.7-image`、`wan2.7-image-pro`、`qwen-image-3.0-pro`
- 视频：`wan3.0-video`（3/5/10/15/30s）、`happywan`（5/10/20/30/45s）
- TTS：`qwen-audio-3.0-tts-plus`（音色：灵心 / 鲁风）
- STT：`qwen-audio-3.0-asr-flash`（本地音频 Base64 直传，≤10MB / 5 分钟）
- Agent：`qwen3.8-max` 默认，另有 `qwen4-max`、`qwen3.7-max`、`qwen3.7-plus`、`qwen3.8-flash`、`qwen3.6-flash`、`glm-5.4`、`glm-5.3`、`glm-5.2`、`deepseek-v4-pro`、`deepseek-v4-pro-0813`、`deepseek-v4-flash-0731`、`deepseek-v4.1-flash`、`deepseek-v4.1-flash-1017` 与 `auto`
- 思考强度：关闭 / 低 / 中 / 高 / 极高，对应 `enable_thinking=false` 或 `reasoning_effort=low|medium|high|xhigh`；GLM 部分型号强制思考，自动省略关闭参数
- 工具辅助模型：默认 `qwen3.8-flash`，用于 `web_search` 联网检索与 PDF 上传解析；设置里可改为任意支持 `enable_search` / PDF 理解的模型（Qwen3.6 及以后、Qwen4、DeepSeek V4 系列等）

## Agent 联网检索

`web_search` 是所有技能都可用的基础工具，实现为一次独立的非流式 Chat Completions 请求（不依赖 MCP，普通 API Key 和 Token Plan Key 都可用）：

- 请求体带 `enable_search: true`、`search_options: { search_strategy: "max", forced_search: true, freshness?: 7|30|180|365 }` 与 `include_tool_usage: true`
- 使用独立的「工具辅助模型」（默认 `qwen3.8-flash`），即使 Agent 主模型是 GLM / Kimi 也能联网；如果没有可用模型会回退到默认辅助模型
- Chat Completions 协议不返回结构化来源列表，工具结果是检索后的归纳摘要（≤600 字），并附带 `search_count`；计数为 0 时提示模型可能未实际联网或触发限流
- 回答时由主模型整合检索摘要；搜索按百炼联网搜索计费，主账号首次有 2000 次免费额度，之后按策略计费，单账号默认 15 RPS

## Agent 语音输入

Agent 输入框右侧麦克风图标可把口述需求转成文字：点击开始录音（首次会申请麦克风权限），输入框上方显示计时、波形以及「取消 / 完成」；点「完成」或再点一次麦克风结束录音，自动上传百炼同步语音识别并把结果追加到当前输入，确认或修改后再发送。

- STT 选用 `qwen-audio-3.0-asr-flash`：与普通 Key / Token Plan Key 共用现有百炼配置（`/api/v1/services/aigc/multimodal-generation/generation`），本地音频 Base64 直传，≤5 分钟，中文、方言与中英混说效果稳定，约 0.00022 元/秒，适合短指令口述；当前不采用实时流式 ASR，实现更简单且无需额外 WebSocket 协议
- 录音格式为 AAC / MPEG-4（`.m4a`），优先 16kHz 单声道 32kbps，个别机型不支持时自动退回编码器默认参数；录音上限 3 分钟自动结束
- 识别期间可点「取消」中止；识别失败或没录到声音会在输入框上方提示错误，可直接重试；离开 Agent 页面只取消未完成的录音，已在识别的结果返回后仍会填入输入框

## 上传文档解析

Agent 输入区左下角「+」可添加图片或文档。文档在**发送后由 Agent 执行链路解析一次**：选中文档时只把原文件复制到项目媒体目录并显示「发送后解析」，不阻塞输入和发送；发送后输入区立即清空，执行链路第一步在后台解析（状态行显示「正在解析文档：…」），解析结果写回该条消息附件并保存为项目媒体目录里的 Markdown 文本；之后每轮请求直接从本地文件读取并注入，不会重复上传原文件：

- **Markdown / TXT**：本地读取，自动识别 UTF-8 / UTF-16 / GB18030 编码
- **Word（.docx）**：本地解压 `word/document.xml`，还原标题、段落、换行与表格为 Markdown；旧版 `.doc` 暂不支持，会在选文件时提示另存为 `.docx` 或 PDF
- **PDF**：优先调用百炼 PDF 理解（兼容模式 Chat Completions 的 `file` 内容块，`file_data` Base64 直传 + `filename`），使用工具辅助模型（默认 `qwen3.8-flash`）一次解析成 Markdown；支持扫描件 OCR，按页计费（0.02 元/页 + 模型 tokens），单文件本地上限 10MB（百炼上限 150MB / 256 页），最长等待 300 秒。若网关或模型不接受 `file` 内容块（例如部分 Token Plan / 兼容网关场景），自动改用系统 `PdfRenderer` 本地逐页渲染（最多 60 页），按每批 3 页交给视觉模型提取 Markdown；兜底路径只消耗视觉模型 tokens，普通 Key 与 Token Plan Key 均可使用
- 附件状态（待解析 / 已解析 / 解析失败）实时写回消息：解析失败会在附件上标记并显示错误气泡，保留原文件，重新编辑该消息再次发送即可重试；解析成功后删除原文件
- 解析结果以 `<attached_document name="文件名" chars="N" [truncated="true"]>` 附在用户消息末尾（环境快照之后），过长时保留前 60,000 字并提示截断
- 只发文档不写文字时，自动使用「请阅读并解析这份文档，概括主要内容。」作为消息正文
- 文档元数据（原文件名、字数、是否截断）写入聊天记录；新建画布/复制作品时解析后的文本会随附件一起复制
- 本地复制原文件上限 25MB；PDF 解析上限 10MB / 60 页

## Agent 上下文与压缩

请求固定为 `system + tools + transcript` 的 OpenAI 兼容范式，尽量复用前缀缓存：

- `system` 只放稳定内容：身份与画布约定、工具约定、设备档案（机型 / Android 版本 / 屏幕 / 语言 / 应用版本，跨轮次固定，参与前缀缓存）、`<available_skills>` 技能目录摘要（按 id 排序），不含动态时间、当前画布快照与技能正文
- 每条用户消息携带一次 `<environment_context>`：每轮变化的当前时间/时区，以及当前画布快照（节点/连线/参数）；历史消息 append-only，原样回放 `user`、`assistant(tool_calls)` 与 `tool(tool_call_id, content)`，不重写旧消息
- 工具结果先按单条上限（窗口的 1%，最高 8000 tokens）做 head 60% / tail 20% 确定性截断；估算 token 包含 CJK / ASCII 文本、图片固定成本与固定开销，并用服务端 `usage.prompt_tokens` 校准
- 当估算超过预算触发线（窗口约 80%，预留输出与 headroom）时：先裁掉保留区外较早的工具结果；仍超限则复用同一 `system + tools + 消息前缀`，末尾追加压缩指令让模型生成 `<compacted-summary>` 检查点，旧区间替换为检查点、最近消息按窗口 16% 保留，边界对齐到用户/技能轮次或 assistant `tool_calls` 组起点，不拆开 tool-call 组
- 检查点摘要与边界持久化到会话，原始消息仍完整保存在本地历史中，界面顶部显示压缩提示条
- 技能：目录摘要常驻 system；选中技能时以受保护的 `role=skill` 消息注入完整 `SKILL.md` 内容块，压缩时 pinned 保留；模型也可随时调用 `load_skill` 读取已安装技能正文
- 设置项：上下文窗口 tokens（默认 400000，范围 200000–1000000）、最长输出 tokens（0 为模型默认）、工具调用最大轮数（默认 64）

## 内置参考音频

生视频节点可把音频素材作为 `@音频1` 参考。画布底部「音频」新建节点后，可从内置列表一键填入公网链接：

- 龙安洋 · 阳光男声
- 龙安欢 · 元气女声
- 龙小淳 · 知性女声
- 龙飞 · 磁性男声
- 龙呼呼 · 童声
- Riko · 二次元日语女声
- loongandy · 美式英文男声

这些链接是百炼官方 CosyVoice 音色试听（与第三方平台的配音同源），可直接公网访问。第三方平台官网的音频素材接口需要登录，未暴露稳定的独立 MP3 地址，因此没有把站内鉴权资源写进应用。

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

也兼容旧 JSON Manifest，字段为 `id` / `name` / `emoji` / `description` / `systemPrompt` / `allowedTools`。`allowed-tools` 是白名单：技能只能调用列出的画布工具，留空表示不限制。技能不包含可执行代码。

内置技能中，`happywan-pe` 来自 HappyWan 官方 Skill，`wan3-video-guide` 是把社区反复验证的 Wan3.0 提示词、参考素材与镜头节奏整理成的浓缩版。卸载状态按技能 ID 记录在本机，重启后仍然生效。

## 数据与隐私

- 作品、素材、技能、聊天记录：`filesDir/yingge/`（应用私有目录，卸载即删）
- 资产库索引：`filesDir/yingge/assets/index.json`；导入/工具产物文件在 `filesDir/yingge/library/`
- 上传文档：待解析时原文件临时保存在 `filesDir/yingge/media/<作品id>/`，解析成功后替换为 Markdown 文本并删除原文件；PDF 仅在 Agent 执行链路解析时上传百炼一次
- Agent 语音输入：录音临时文件保存在应用 `cacheDir`，识别完成或取消失败后删除；仅在点「完成」识别时把音频上传百炼一次
- 资产收录规则：工具产物自动入库；画布生成版本自动登记但只引用作品原文件，不重复占空间；节点里点「存入资产库」或「把转写存入资产库」会复制一份，删除来源作品后仍保留
- 从资产库插入素材到其他作品时会复制一份到目标作品；删除资产库里的引用条目不会删除来源作品原素材
- API Key：构建期注入 `BuildConfig`，应用内覆盖值存在本机 `SharedPreferences`
- `.env`、`local.properties`、签名文件均在 `.gitignore` 中
- 云端请求只发生在本机主动触发生成 / 识别 / Agent 对话时

## 技术栈

Kotlin 1.9.24 · Jetpack Compose (BOM 2024.10) · Material 3 · Navigation Compose · Coil · Coroutines
无 Room / 无 Retrofit：作品以 JSON 文件持久化，HTTP 使用 `HttpURLConnection`，减少依赖与构建负担。

## 验证状态

- Debug 构建通过（AGP 8.7.2 / Gradle 8.9 / JDK 21 运行）
- 模拟器走通：首页、画布拖拽缩放、节点面板、工具页、技能库、音频节点、内置音色试听
- 素材版本实测：多版本节点显示「素材版本 N」，点击进入详情可切换版本并查看右侧生成参数；视频节点点击画布缩略图直接全屏播放，音频节点直接播放
- Agent 模拟器实测：模型下拉、思考强度切换、图片上传与视觉识别、多轮记忆、Markdown 渲染、历史对话恢复；发送即落盘显示用户消息，工具调用中间输出隐藏，只展示最终总结
- 对话交互实测：发送后立即显示用户消息、输入区立即清空且无「发送中」；消息下方复制 / 重新生成 / 编辑上一条；长按回复可选择部分文字；冷启动后历史对话与上次打开的画布恢复
- Agent 语音输入实测（模拟器 + 本地模拟服务）：点击麦克风出现「正在聆听」计时/波形/取消/完成，结束录音后状态切到「正在识别」，请求以 `qwen-audio-3.0-asr-flash`、`format=m4a`、`input_audio` Data URI 发出，识别文本自动填入输入框且不自动发送
- 文档链路实测（模拟器 + 本地模拟服务）：选中 `testdoc.md` 后仅复制原文件并显示「发送后解析」，未调用模型；发送后输入区立即清空，执行链路先完成 `parse_document` 再调用主模型，`<attached_document>` 注入正文（ALPHA-42 标记验证），附件字数写回消息并在冷启动后保留
- 失败续做实测（模拟器 + 本地模拟服务）：工具调用一轮后第二轮模型返回 500，已完成的工具步骤与红色报错消息写入会话并展示；发送「请继续」时模型请求包含上一轮的 tool_calls、工具结果与失败消息，并正常补完；重新编辑失败消息后旧工具步骤与报错记录被整轮替换清除
- 环境上下文实测：稳定的设备档案位于 system 的 `<device_profile>`（跨轮次不变、可命中前缀缓存），每条用户消息的 `<environment_context>` 只携带每轮变化的当前时间/时区与画布快照
- Agent 工具实测：`get_canvas` 读取分辨率/时长等参数，`update_node` 成功把视频节点改为 1080P、7 秒且未触发执行
- Agent 联网检索实测（本地模拟服务）：`web_search` 在工具列表中且技能白名单下仍可用；辅助模型默认为 `qwen3.8-flash`，请求携带 `enable_search: true`、`forced_search: true`、`search_strategy: max`、`freshness: 7` 与 `include_tool_usage: true`；返回摘要与 `search_count` 进入工具消息并由主模型继续整理
- 文档解析实测（模拟器 + 本地模拟服务）：上传 `sample.md`（32 字）、`sample.docx`（98 字，标题/段落/表格还原为 Markdown）、`sample.pdf`（辅助模型 `qwen3.8-flash` 携带 `file_data` Base64、`filename`、`include_tool_usage`、`max_tokens` 一次解析出 129 字 Markdown）、`big.txt`（截断为 60,024 字并带 `truncated="true"`）；每次发送只在对应消息中注入 `<attached_document>`，`old.doc` 显示明确的不支持提示，附件元数据持久化到项目 JSON
- PDF 兜底实测（本地模拟服务对 `fallback.pdf` 的 `file` 内容块返回 400）：自动用 `PdfRenderer` 渲染 2 页并转成 `image_url`，以 `qwen3.8-flash` 视觉请求分页提取，得到 89 字 Markdown 并正常注入对话
- 上下文引擎模拟器实测（本地模拟 OpenAI 兼容服务）：请求保持稳定 `system + tools + append-only transcript`，旧工具结果按上限 head/tail 截断；技能以 `<skill_content>` 注入且 `load_skill` 可用；超过 200k 预算自动裁剪并触发检查点摘要，压缩后保留受保护技能、不拆开 tool_calls 组，检查点持久化并在下一轮复用；新建画布后对话与压缩状态成功复制
- 技能实测：HappyWan PE / Wan3.0 内置技能安装、卸载、重启后状态保持，`SKILL.md` 格式说明与 `.md` 导出入口
- 参考资产实测：音频节点连线到生视频节点后出现 `@音频1` 插入 chip，点击写入提示词
- 资产库实测：首次启用自动补录已有作品版本、文本和工具产物；图片 / 视频 / 音频 / 文本筛选、搜索、收藏、重命名、删除；节点「存入资产库」复制副本并写入索引；资产跨作品加入画布、内置音色加入为音频节点；本地导入图片入库
- 应用内真实调用：生图落盘（2.3MB）、配音落盘（75KB mp3）
- 接口直连验证：生图 200、TTS 200、STT 200（TTS 音频回灌识别）、Agent function calling 正常返回 `tool_calls`
- 视频接口未跑付费任务；调用路径沿用同机 前作已验证的 `wan3.0-video` / `happywan` 实现

## 目录

```
app/src/main/java/com/yingge/frame/
├── cloud/CloudAigc.kt        # 生图 / 视频 / TTS / STT / LLM
├── data/                     # 模型、存储、资产库、仓库、技能
├── data/DocumentParser.kt    # 上传文档解析（MD/TXT/DOCX 本地，PDF 百炼 PDF 理解）
├── agent/AgentEngine.kt      # function calling 编排循环
├── agent/ContextAssembler.kt # system / 消息信封 / 请求组装与压缩边界
├── agent/ContextCompactor.kt # token 预算、工具结果裁剪与检查点摘要
├── agent/TokenMeter.kt       # token 估算与 usage 校准
├── agent/ToolResultTruncator.kt # 工具结果 head/tail 截断
└── ui/                       # 首页 / 画布 / 资产 / Agent / 工具 / 技能 / 设置
```

## License

GPL-3.0
