# 验证状态

记录发布前已在本地（模拟器 + Android 真机 + 单元测试 + Release 构建）验证过的路径。

## 单元测试

`app/src/test/java/com/yingge/frame/`，27 个用例（JUnit 4），覆盖核心纯逻辑：

- `agent/TokenMeterTest.kt`：CJK / ASCII 估算、图片成本、usage 校准
- `agent/ToolResultTruncatorTest.kt`：head 60% / tail 20% 确定性截断
- `agent/ContextAssemblerTest.kt`：system 稳定前缀、环境信封、检查点触发与边界
- `data/ProjectJsonTest.kt`：项目 JSON 序列化往返、schemaVersion 迁移
- `data/CloudEndpointAndNamingTest.kt`：原生接口 Base URL 推导、成片文件名清洗（`FinalCutStore.sanitizeName`）

```bash
./gradlew :app:testDebugUnitTest
```

> Windows + 中文目录下，Gradle 测试 worker 可能因非 ASCII 路径报 `ClassNotFoundException`（CI 的 ubuntu 不受影响）。可在 ASCII 路径的副本里跑测试，或用 `java -cp <test classes + deps> org.junit.runner.JUnitCore <测试类>` 直接运行。

## 构建

- Debug 构建通过（AGP 8.7.2 / Gradle 8.9 / JDK 17+）
- Release 构建通过：`isMinifyEnabled = true` + `isShrinkResources = true`（R8），release 的 `BuildConfig.DASHSCOPE_API_KEY` / `DASHSCOPE_BASE_URL` 强制为空字符串，不内嵌任何密钥；未配置 `keystore.properties` 时输出未签名 APK（约 4.4MB）
- GitHub Actions：`.github/workflows/ci.yml`（push / PR：单测 + debug APK + artifact）、`release.yml`（tag `v*`：单测 → 可选 keystore 签名 → release APK → GitHub Release）

## 模拟器 / 真机实测

- 首页、画布拖拽缩放、节点面板、工具页、技能库、音频节点、内置音色试听
- 素材版本：多版本节点显示「素材版本 N」，点击进入详情可切换版本并查看右侧生成参数；视频节点点击画布缩略图直接全屏播放，音频节点直接播放
- Agent：模型下拉、思考强度切换、图片上传与视觉识别、多轮记忆、Markdown 渲染、历史对话恢复；发送即落盘显示用户消息，工具调用中间输出隐藏，只展示最终总结
- 对话交互：发送后立即显示用户消息、输入区立即清空且无「发送中」；消息下方复制 / 重新生成 / 编辑上一条；长按回复可选择部分文字；冷启动后历史对话与上次打开的画布恢复
- Agent 语音输入（模拟器 + 本地模拟服务）：点击麦克风出现「正在聆听」计时/波形/取消/完成，结束录音后状态切到「正在识别」，请求以 `qwen-audio-3.0-asr-flash`、`format=m4a`、`input_audio` Data URI 发出，识别文本自动填入输入框且不自动发送
- 文档链路（模拟器 + 本地模拟服务）：选中 `testdoc.md` 后仅复制原文件并显示「发送后解析」，未调用模型；发送后输入区立即清空，执行链路先完成 `parse_document` 再调用主模型，`<attached_document>` 注入正文，附件字数写回消息并在冷启动后保留
- 失败续做（模拟器 + 本地模拟服务）：工具调用一轮后第二轮模型返回 500，已完成的工具步骤与红色报错消息写入会话并展示；发送「请继续」时模型请求包含上一轮的 tool_calls、工具结果与失败消息，并正常补完；重新编辑失败消息后旧工具步骤与报错记录被整轮替换清除
- 环境上下文：稳定的设备档案位于 system 的 `<device_profile>`（跨轮次不变、可命中前缀缓存），每条用户消息的 `<environment_context>` 只携带每轮变化的当前时间/时区与画布快照
- Agent 工具：`get_canvas` 读取分辨率/时长等参数，`update_node` 成功把视频节点改为 1080P、7 秒且未触发执行
- Agent 联网检索（本地模拟服务）：`web_search` 在工具列表中且技能白名单下仍可用；辅助模型默认为 `qwen3.8-flash`，请求携带 `enable_search: true`、`forced_search: true`、`search_strategy: max`、`freshness: 7` 与 `include_tool_usage: true`；返回摘要与 `search_count` 进入工具消息并由主模型继续整理
- 文档解析（模拟器 + 本地模拟服务）：`sample.md`、`sample.docx`（标题/段落/表格还原为 Markdown）、`sample.pdf`（辅助模型 `qwen3.8-flash` 携带 `file_data` Base64、`filename`、`include_tool_usage`、`max_tokens` 一次解析出 Markdown）、`big.txt`（截断为 60,024 字并带 `truncated="true"`）；每次发送只在对应消息中注入 `<attached_document>`，`old.doc` 显示明确的不支持提示，附件元数据持久化到项目 JSON
- PDF 兜底（本地模拟服务对 `fallback.pdf` 的 `file` 内容块返回 400）：自动用 `PdfRenderer` 渲染 2 页并转成 `image_url`，以 `qwen3.8-flash` 视觉请求分页提取 Markdown 并正常注入对话
- 上下文引擎（本地模拟 OpenAI 兼容服务）：请求保持稳定 `system + tools + append-only transcript`，旧工具结果按上限 head/tail 截断；技能以 `<skill_content>` 注入且 `load_skill` 可用；超过预算自动裁剪并触发检查点摘要，压缩后保留受保护技能、不拆开 tool_calls 组，检查点持久化并在下一轮复用；新建画布后对话与压缩状态成功复制
- 技能：HappyWan PE / Wan3.0 内置技能安装、卸载、重启后状态保持，`SKILL.md` 格式说明与 `.md` 导出入口
- 参考资产：音频节点连线到生视频节点后出现 `@音频1` 插入 chip，点击写入提示词
- 资产库：首次启用自动补录已有作品版本、文本和工具产物；图片 / 视频 / 音频 / 文本筛选、搜索、收藏、重命名、删除；节点「存入资产库」复制副本并写入索引；资产跨作品加入画布、内置音色加入为音频节点；本地导入图片入库
- **合成成片**（模拟器）：画布「合成成片」入口 → 勾选视频节点并排序 → 选择保留原声 / 混入画布配音、720P / 1080P → 点击开始合成，进度实时更新 → 输出竖屏 MP4（`ffprobe` 校验 720×1280 H.264 + AAC）→ 自动保存到相册 `Movies/Yingge/yingge-雨夜天台-20261217-164323.mp4` → 自动记入资产库 → 「分享成片」通过 FileProvider 生成可用 URI。示例项目「雨夜天台」实测成片 5.06s。
- **首次启动引导**（模拟器）：三页引导（欢迎 → 填百炼 Key 并「测试并继续」→ 选择起点），支持跳过、直接打开百炼控制台；debug 构建检测到内置 Key 时给出提示；完成后冷启动不再出现
- **API Key 存储**：设置/引导保存的 Key 以 AndroidKeyStore（AES/GCM/NoPadding）加密后写入 SharedPreferences，旧版明文 `api_key` 会在首次读取时自动迁移为密文并删除明文
- 应用内真实调用：生图落盘（2.3MB）、配音落盘（75KB mp3）
- 接口直连验证：生图 200、TTS 200、STT 200（TTS 音频回灌识别）、Agent function calling 正常返回 `tool_calls`
- 视频生成接口沿用同一套原生 AIGC 调用路径；真实付费视频任务未在发布前跑满所有模型档位
