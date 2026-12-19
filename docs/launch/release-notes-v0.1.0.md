# 影格 v0.1.0 · 首个公开版本

**把一句话，变成一部短剧。**

影格是一个开源的 Android 端 AI 短剧创作台：在手机的一块节点画布上摆放文字、图片、视频和配音，或者让内置 Agent 拆剧本、排分镜、调用生图 / 生视频 / 配音 / 转写工具、连好节点，最后在本机一键合成 9:16 竖屏 MP4 并存入相册。

这是第一个公开版本，功能与基础验证已经完成，欢迎试用、提 Issue 和一起完善。

## 下载

- **APK**：见本页下方的 Assets（`app-release.apk`）
- **系统要求**：Android 10 及以上
- **首次启动**：三页引导会帮你填入阿里云百炼 API Key（在 [百炼控制台](https://bailian.console.aliyun.com/) 创建）。没有 Key 也可以先跳过，浏览界面与示例模板。

- **SHA-256**：`644ae5883a649d0595525aa8fd4139ee3eac48dcd6d2436da47e5501a249c737`（文件大小约 4.2 MB）

## 这一版能做什么

- **节点画布**：双指缩放、拖拽平移、双击加节点、节点连线、自动整理；底部「画布」Tab 是项目集合，可新建 / 重命名 / 复制 / 删除，冷启动恢复上次打开的画布。
- **八种节点**：文本、图片、视频、音频、生图、生视频、配音、语音转写；生成结果可直接在画布上播放，同一节点多次生成保留历史素材版本。
- **Agent 编排**：OpenAI 兼容 function calling，最多 64 轮工具循环。Agent 通过 12 个工具直接读写画布（`get_canvas` / `add_node` / `update_node` / `connect_nodes` / `run_node` / `generate_image` / `generate_video` / `generate_tts` / `web_search` / `load_skill` 等），不是聊天框套壳。
- **失败可续做**：执行中途出错会保留已完成步骤与报错信息，发「请继续」从断点接着做；也可以重新编辑上一条，整轮替换重来。
- **合成成片**：勾选视频节点并排序，选择保留原声、是否混入画布配音，输出 720P / 1080P 竖屏 MP4。基于 Media3 Transformer 在本机完成拼接与混音，自动写入相册 `Movies/Yingge/`、自动记入资产库，并可通过系统分享面板发出。
- **语音输入与文档解析**：输入框麦克风调用 `qwen-audio-3.0-asr-flash` 转文字回填；支持 PDF / DOCX / Markdown / TXT，PDF 优先走百炼 PDF 理解，失败自动回退本地渲染 + 视觉模型。
- **联网检索**：`web_search` 使用百炼联网搜索，普通 Key 与 Token Plan Key 均可用；所有技能白名单下始终可用。
- **技能系统**：内置 HappyWan PE、Wan3.0 经验、短剧分镜师、分镜转视频、角色设定师、口播编导、爆款复刻；支持导入 `SKILL.md`，技能只包含提示词与工具白名单，不含可执行代码。
- **本地优先**：作品、素材、资产库、技能、聊天记录、API Key 全部保存在应用私有目录，卸载即清；只有生成 / 识别 / 对话请求会发往云端。应用内保存的 Key 使用 AndroidKeyStore（AES-256-GCM）加密，release 包不内嵌任何密钥。
- **上下文工程**：稳定 `system + tools` 前缀（跨轮不变、可命中前缀缓存），用户消息携带时间与画布快照的信封；token 预算、旧工具结果 head/tail 裁剪与检查点摘要组成上下文压缩流水线，细节见 [docs/agent-context.md](https://github.com/Fischer-pixel/yingge/blob/master/docs/agent-context.md)。

## 支持的模型（阿里云百炼 DashScope）

- 生图：`wan2.7-image`、`wan2.7-image-pro`、`qwen-image-3.0-pro`
- 视频：`wan3.0-video`（2–30s）、`happywan`（2–45s）
- 配音：`qwen-audio-3.0-tts-plus`（灵心 / 鲁风）
- 语音识别：`qwen-audio-3.0-asr-flash`
- 对话：默认 `qwen3.8-max`，另有 Qwen / GLM / DeepSeek 等 15 个模型可选，支持 5 档思考强度
- 工具辅助模型：默认 `qwen3.8-flash`（联网检索与 PDF 解析）

## 已知限制

- **需要自备百炼 API Key**：应用不内置 Key，模型调用按百炼官方计费。Token Plan 订阅与普通按量 Key 都可以用；额度用尽时生成会失败，请在控制台查看用量。
- **生成依赖云端模型**：画布编辑、素材管理、合成成片在本机完成；生图、生视频、配音、转写、对话和文档 PDF 解析需要联网。
- **后台执行**：目前没有常驻前台服务，应用被系统彻底杀掉时进行中的生成会中断；失败轨迹会保留，可重新发送「请继续」或重试节点。
- **成片规格**：竖屏 9:16，720P / 1080P，H.264 + AAC；片头片尾、字幕条等精剪尚未内置。
- **平台范围**：仅 Android，暂无 iOS / 桌面端 / 多端同步。

## 反馈与贡献

- 问题与建议：[GitHub Issues](https://github.com/Fischer-pixel/yingge/issues)（附机型、Android 版本、复现步骤与截图）
- 参与开发：`./gradlew :app:testDebugUnitTest` 跑单元测试；构建与提交说明见 [README](https://github.com/Fischer-pixel/yingge/blob/master/README.md#开始构建) 与 [CONTRIBUTING.md](https://github.com/Fischer-pixel/yingge/blob/master/CONTRIBUTING.md)
- 安全漏洞：请按 [SECURITY.md](https://github.com/Fischer-pixel/yingge/blob/master/SECURITY.md) 私下报告，不要公开贴出 API Key 或利用细节

## 开源协议

- 代码以 **GNU Affero General Public License v3.0（AGPL-3.0）** 开源，见 [LICENSE](https://github.com/Fischer-pixel/yingge/blob/master/LICENSE)。
- 闭源产品或 SaaS 使用需要另行取得商业授权，见 [COMMERCIAL.md](https://github.com/Fischer-pixel/yingge/blob/master/COMMERCIAL.md)；首次提交 PR 即视为同意 [CLA.md](https://github.com/Fischer-pixel/yingge/blob/master/CLA.md)。
- 第三方内容与依赖许可见 [NOTICE](https://github.com/Fischer-pixel/yingge/blob/master/NOTICE)。

## 致谢

谢谢阿里云百炼提供的模型与接口，HappyWan / Wan3 官方与社区分享的提示词经验，以及所有开源依赖的作者。宣传片与部分示例素材使用 HappyWan 生成，宣传片由 Remotion 渲染。
