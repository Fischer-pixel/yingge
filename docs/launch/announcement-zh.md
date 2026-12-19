# 中文发布文案

统一仓库地址：`https://github.com/Fischer-pixel/yingge`
下载地址：`https://github.com/Fischer-pixel/yingge/releases`
配图在 `docs/launch/assets/`、`docs/screenshots/`、`docs/video/`。

各平台发布前按实际账号补充一句你自己的话或当天状态即可，不要直接照搬全部平台，同一段文字发所有地方效果会差很多。

---

## 1. 少数派 / 公众号长文

**备选标题**

- 我在手机上做完了一部短剧，没打开剪辑软件
- 把一句话变成一部短剧：一个开源的 Android AI 创作台
- 影格：在手机画布上，让 Agent 替你搭好一部短剧

**正文**

我一直觉得手机上做 AI 短剧这件事差了最后一公里：生图、生视频、配音都有现成工具，但把它们串成一条完整片子，还是要回到电脑上剪辑。

所以做了影格（Yingge）。它是一块 Android 手机上的节点画布：文本、图片、视频、配音都是节点，连线决定素材流向。你可以手动拖节点，也可以直接把想法丢给 Agent，让它自己拆需求、排分镜、调工具、连节点，最后一步在本机把选中的视频节点合成 9:16 竖屏 MP4，存进相册。

**它具体能做什么**

- 让 Agent 干活：不是聊天框套壳。它有 12 个工具，能读画布、建节点、改参数、连线、执行生成、配音、转写、联网检索、加载技能。一次最多跑 64 轮，中途失败会保留已完成步骤，发「请继续」能从断点接着做。
- 一次解决生图、视频、配音、识别、对话：全部走阿里云百炼，一个 DashScope Key 就够，不用自己拼五六家服务。
- 画布到成片：勾选视频节点、调整顺序、决定保留原声还是混入画布配音，选 720P 或 1080P，Media3 在本机合成，自动写入相册 `Movies/Yingge/` 并记入资产库。
- 本地优先：作品、素材、资产库、技能、聊天记录都在应用私有目录，卸载即清；Key 用 AndroidKeyStore 加密保存，release 包不内嵌任何密钥。
- 一些省事的细节：输入框可以按住说话转文字；支持丢 PDF / Word / Markdown 给 Agent 读；同一节点多次生成保留素材版本；7 个内置音色可以当参考音频；内置 HappyWan PE 等 7 个技能，支持导入自己的 `SKILL.md`。

**几个真实的设计取舍**

- 画布和素材都在手机本地，但生成必须联网。影格不碰模型权重，它是调度台。
- Agent 的上下文做了专门的预算和压缩：稳定内容放 system 前缀吃缓存，旧工具结果先按 60% 头 + 20% 尾确定性截断，不够再生成检查点摘要，尽量不让长任务把上下文撑爆。
- 需要自备百炼 API Key，模型调用按百炼计费。这是目前最大的门槛，也是我把 Key 存储、引导和用量错误提示做得比较认真的原因。
- 协议是 AGPL-3.0 + 商业授权双许可。个人玩、改、自部署没问题；想闭源拿去卖或者做 SaaS，需要单独授权。

**现在还没做好的**

没有 iOS，没有多端同步；后台没有前台服务，进程被系统杀掉时生成会断（可以继续）；精剪、字幕条、片头片尾还没有；只支持百炼这一家模型。

**试用方式**

仓库里直接下 APK（Android 10+），首次启动会带你填百炼 Key。源码、原理图、44 秒演示片和验证记录都在仓库里：

- 源码与下载：https://github.com/Fischer-pixel/yingge
- 演示片：https://github.com/Fischer-pixel/yingge/blob/master/docs/video/yingge-promo.mp4

用下来有什么别扭的地方、缺的功能，直接提 Issue，或者评论里骂我几句都行。

**配图建议**

1. `docs/screenshots/00-promo-poster.jpg`（头图）
2. `docs/screenshots/03-canvas.jpg`、`07-agent.jpg`、`08-assets.jpg`（三联）
3. `docs/screenshots/04-finalcut-sheet.jpg`、`06-finalcut-done.jpg`
4. `docs/launch/assets/poster-9x16.png`（文末海报）

---

## 2. 酷安

**标题**：影格 v0.1.0：在手机上把一句话做成 9:16 短剧（开源 · 自备百炼 Key）

**正文**：

放一个自己写的 Android 应用，开源，叫「影格」。

一句话概括：节点画布 + AI Agent，把文字、生图、视频、配音串成一部竖屏短剧，最后在本机合成 MP4 存相册。

主要功能：

- 节点画布：缩放拖拽、连线、素材版本、资产库、多画布集合
- 内置 Agent：function calling 直接操作画布，最多 64 轮工具循环，失败可「请继续」
- 生图 / 生视频 / 配音 / 转写 / 联网搜索 / 文档解析：全走阿里云百炼，一个 Key 搞定
- 合成成片：选视频节点排序，保留原声或混入画布配音，输出 720P / 1080P 竖屏 MP4，自动进 `Movies/Yingge`，可系统分享
- 支持语音输入、PDF / Word / Markdown 文档、7 个内置技能，可导入自己的 `SKILL.md`
- 本地优先：数据都在应用私有目录；Key 用 AndroidKeyStore 加密，release 不内置密钥

需要说明的几点：

1. 必须自备阿里云百炼 API Key，模型调用按百炼计费，应用不内置 Key。
2. 需要 Android 10 及以上。
3. 没有后台常驻服务，进程被杀时生成会中断，可以重新发「请继续」或重试节点。
4. 当前只支持百炼模型，精剪 / 字幕还没做。
5. 开源协议 AGPL-3.0 + 商业授权双许可，个人自用和修改免费。

下载与源码：https://github.com/Fischer-pixel/yingge

用着有问题回帖或提 Issue 都行，带上机型、系统版本和复现步骤最好。

**标签**：AI、Android、开源、短剧、Agent、画布、阿里云百炼

---

## 3. 即刻

**标题/正文**：

开源了一个 Android 应用叫影格，把「一句话做短剧」这件事塞进了手机。

它是一块节点画布：文字、图片、视频、配音都是节点。内置 Agent 会自己拆剧本、排分镜、调用生图 / 生视频 / 配音 / 转写工具、把节点连好，最后在本机合成 9:16 MP4 直接进相册。一个百炼 Key 跑全流程，数据都在本地。

不是概念演示，能装能用：https://github.com/Fischer-pixel/yingge

需要 Android 10+ 和自己去百炼开个 API Key；免费开源（AGPL-3.0），欢迎拿去试，回我点吐槽。

**配图**：`docs/launch/assets/cover-xhs-3x4.png` 或 `poster-9x16.png`

---

## 4. V2EX（分享创造节点）

**标题**：影格：开源的 Android AI 短剧创作台，节点画布 + Agent + 本机合成成片

**正文**：

写了一个 Android 应用叫影格（Yingge），开源（AGPL-3.0 + 商业授权双许可），刚发 v0.1.0。

它解决的问题：手机上用 AI 生成短剧素材不难，难的是把文字、图片、视频、配音组织成一条能发出去的竖屏片子。

技术构成：

- Kotlin + Jetpack Compose（BOM 2024.10），单 Activity，无 Room / 无 Retrofit：作品是 JSON 文件，HTTP 用 HttpURLConnection
- 节点画布 + 资产库 + 技能库 + 工具页
- Agent：OpenAI 兼容 Chat Completions + function calling，12 个工具直接读写画布；上下文做了 token 预算、旧工具结果 head/tail 裁剪和检查点摘要，稳定 system 前缀
- 生图 / 视频 / TTS / ASR / LLM / 联网检索 / PDF 解析全部走阿里云百炼 DashScope 原生接口
- 合成成片用 Media3 Transformer 1.7.1 本机拼接 + 混音，输出 720P / 1080P 9:16 MP4，写相册 `Movies/Yingge`，FileProvider 分享
- API Key 用 AndroidKeyStore AES-256-GCM 加密；release BuildConfig 不内嵌任何密钥

现状与限制：

- 需要自备百炼 API Key（普通 Key 或 Token Plan Key 均可），模型调用按百炼计费
- 仅 Android 10+
- 后台没用 WorkManager / 前台服务，进程被杀生成会中断，失败轨迹会保留，可发「请继续」
- 精剪、字幕条、片头片尾尚未内置；Provider 只支持百炼
- 27 个 JUnit 单测，真机 / 模拟器验证记录在 docs/verification.md

仓库（APK 在 Releases）：https://github.com/Fischer-pixel/yingge

想做或看哪部分细节可以直接回帖，欢迎拍砖。

---

## 5. 知乎

**标题**：如何评价开源 Android 应用「影格」——在手机上用 Agent 画布做 AI 短剧？

**回答/文章正文**：

利益相关：项目作者。

先说结论：影格不是又一个 AI 绘画或视频生成工具，它想解决的是「从想法到一条能发的竖屏成片」中间的编排和剪辑环节。v0.1.0 已经开源，APK 可直接安装。

**它的工作方式**

1. 一块无限画布，上面有文本、图片、视频、配音、生图、生视频、转写等 8 种节点。
2. 对 Agent 说需求，它通过工具读写画布：读画布 → 建节点 → 改参数 → 连线 → 执行生成，最多 64 轮。失败会保留现场，支持「请继续」。
3. 对结果满意后，打开「合成成片」勾选视频节点排序，选保留原声 / 混入配音与 720P / 1080P，Media3 在手机本机合成为 9:16 MP4，写入相册并进入资产库。

**和同类方案的区别**

- 本地与云端的分工清楚：编排、素材管理、合成本地；模型调用全部走阿里云百炼，一个 Key 跑通生图、视频、配音、转写、LLM、联网检索和 PDF 解析。
- 对 Agent 上下文做了工程化处理：稳定 system + tools 前缀，用户消息带时间与画布快照信封，token 预算、工具结果截断、检查点摘要分层处理，而不是把整段聊天记录硬塞进去。
- 开源：AGPL-3.0 + 商业授权双许可，自部署、改代码、审计 Key 存储都可以。

**不足**

- 必须自备百炼 API Key，生成按量计费，这对普通用户是门槛。
- 没有 iOS 和多端同步，没有后台常驻服务，仅支持百炼一家 Provider，精剪 / 字幕没有内置。

GitHub：https://github.com/Fischer-pixel/yingge

---

## 6. B 站视频

**标题备选**

- 我用 AI 在手机上做完了一部短剧（开源 Android 应用）
- 把一句话变成一部短剧：影格 44 秒演示
- 手机上的 AI 短剧流水线：Agent 搭画布，一键合成竖屏成片

**简介**

影格（Yingge）是一个开源的 Android 端 AI 短剧创作台：节点画布 + Agent 工具编排 + 本机合成 9:16 成片。一个阿里云百炼 Key 跑通生图、生视频、配音、转写、对话、联网检索和文档解析。宣传片中的产品画面全部来自真实运行界面与真实导出成片。

项目开源（AGPL-3.0 + 商业授权），Android 10+，需要自备百炼 API Key。
GitHub / 下载：https://github.com/Fischer-pixel/yingge

时间轴可选：
00:02 一句话开始
00:04 节点画布
00:11 Agent 编排
00:16 资产库 / 技能 / 画布集合
00:22 合成成片
00:28 成片存入相册、系统分享
00:35 开源与下载

**封面**：`docs/launch/assets/og-cover.png` 或从 `docs/video/yingge-promo.mp4` 00:38 处截帧
**标签**：AI、短剧、Android、开源、Agent、阿里云百炼、独立开发

---

## 7. 抖音 / 视频号

**文案备选 A（展示向）**

一句话，在手机上变成一部短剧。
Agent 自己拆分镜、生成画面和配音，最后一键合成竖屏成片。
开源 Android 应用「影格」，源码和 APK 在 GitHub：Fischer-pixel/yingge

**文案备选 B（过程向）**

没开电脑，没开剪辑软件，一部 9:16 短剧在手机上做完了。
从一句话到成片：节点画布 → Agent 编排 → 本机合成 → 进相册。
影格 Yingge，开源，自备百炼 Key 即可用。

**话题**：#AI短剧 #AI工具 #开源项目 #Android #独立开发 #Agent #阿里云百炼

**建议画面**：9:16 竖屏展示片；评论区置顶说明 GitHub 地址与「需要自备百炼 Key」。

---

## 8. 小红书

**标题备选**

- 我用 AI 在手机上做完了一部短剧（开源 App）
- 不用电脑剪辑，一句话在手机上生成竖屏短剧
- 开源了一个安卓 AI 短剧工具，欢迎来玩

**正文**

最近把自己的开源项目「影格」发出来了。它做的事很简单：在手机上把一句话变成一部 9:16 短剧。

流程是三步：
1. 说需求：一句话描述剧情，或者直接丢剧本 / 文档给它
2. Agent 自己干活：拆分镜、建节点、连画布、调用生图生视频配音，最多跑 64 轮，失败还能说「请继续」
3. 合成成片：勾选视频节点排序，保留原声或混入配音，720P / 1080P 竖屏 MP4 直接存入相册

我喜欢的几个点：
- 数据都在手机本地，Key 用系统密钥库加密
- 画布上每个节点的历史素材版本都能回看
- 自带资产库、技能库、语音输入、文档解析
- 开源（AGPL-3.0），不是闭源套壳

需要说明：目前只有 Android 10+，要自己准备一个阿里云百炼 API Key，生图生视频按百炼计费；没有 iOS，精剪和字幕也还没做。

GitHub 搜 Fischer-pixel/yingge，APK 在 Releases 里。

**标签**：#AI短剧 #AI工具 #开源项目 #安卓应用 #独立开发 #Agent #AI创作 #效率工具

**配图**：`docs/launch/assets/cover-xhs-3x4.png` 作封面；内页放 `03-canvas.jpg`、`07-agent.jpg`、`06-finalcut-done.jpg`、`poster-9x16.png`

---

## 9. 朋友圈 / 微信群

做了一个开源 Android 应用「影格」：在手机上把一句话做成一部短剧。节点画布 + Agent 自动排分镜、生图生视频配音，最后本机合成 9:16 成片进相册。需要自备百炼 API Key，Android 10+ 可装。
GitHub：https://github.com/Fischer-pixel/yingge
欢迎试用拍砖，也欢迎转发给做短剧 / AI 工具的朋友。

---

## 10. GitHub 仓库 About

**Description（中文，GitHub 只显示一条，建议英文）**

Open-source Android AI short-drama studio: node canvas + tool-calling Agent + on-device 9:16 final cut.

**Topics**

`android` `kotlin` `jetpack-compose` `ai-agent` `function-calling` `short-drama` `video-generation` `image-generation` `tts` `asr` `media3` `remotion` `dashscope` `bailian` `happywan` `agpl`

**Website**

GitHub Pages 落地页地址（开启 Pages 后填写）。
