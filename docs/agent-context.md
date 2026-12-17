# Agent 能力细节

本文记录影格 Agent 的联网检索、语音输入、文档解析、上下文组装与压缩、内置参考音频等实现细节。

## 联网检索

`web_search` 是所有技能都可用的基础工具，实现为一次独立的非流式 Chat Completions 请求（不依赖 MCP，普通 API Key 和 Token Plan Key 都可用）：

- 请求体带 `enable_search: true`、`search_options: { search_strategy: "max", forced_search: true, freshness?: 7|30|180|365 }` 与 `include_tool_usage: true`
- 使用独立的「工具辅助模型」（默认 `qwen3.8-flash`），即使 Agent 主模型是 GLM / Kimi 也能联网；如果没有可用模型会回退到默认辅助模型
- Chat Completions 协议不返回结构化来源列表，工具结果是检索后的归纳摘要（≤600 字），并附带 `search_count`；计数为 0 时提示模型可能未实际联网或触发限流
- 回答时由主模型整合检索摘要；搜索按百炼联网搜索计费，主账号首次有 2000 次免费额度，之后按策略计费，单账号默认 15 RPS

## 语音输入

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

## 上下文与压缩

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

这些链接是百炼官方 CosyVoice 音色试听的公网 MP3 地址，可直接访问。原生 AIGC 接口会从兼容模式 Base URL 自动推导：

```
https://<workspace>.cn-beijing.maas.aliyuncs.com/compatible-mode/v1
        ↓
https://<workspace>.cn-beijing.maas.aliyuncs.com/api/v1
```
