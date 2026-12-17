# 影格（Yingge）开源宣传片 · 设计 SPEC

> 制作模式：**自主自由创作**（video-shotcraft 八阶段流水线；阶段 0–3 由 Agent 自主定案并记录于此）。
> 成片：`out/promo.mp4`（带 BGM）/ `out/promo-nobgm.mp4`（保留 SFX，无 BGM），1920×1080 · 30fps · ≈44.4s（1333f）。
> 交付位置：`docs/video/yingge-promo.mp4`、`docs/video/yingge-promo-nobgm.mp4`。

---

## 阶段 0 · 产品简报

| 项 | 内容 |
|---|---|
| 产品 | 影格 Yingge —— Android 端 AI 短剧创作工具（Kotlin + Jetpack Compose，本地优先，开源 AGPL-3.0 + 商业双许可） |
| 一句话 | 把一句话，变成一部短剧。 |
| 核心能力（已核对源码） | 对话式 Agent（`get_canvas` / `add_node` / `connect_nodes` / `run_node` / `generate_image` / `generate_video` 等工具，qwen3.8-max）；无限画布节点：文本 / 图片 / 视频 / 音频 / 生图 / 生视频 / 配音 / 转写；文生图、图生视频（首帧驱动、多模型 wan3.0-video / happywan）；配音 TTS（CosyVoice 音色）；语音输入 / 转写；内置技能与模板（短剧分镜、角色三视图、口播视频、HappyWan PE、Wan3.0 视频经验）；资产库、工具箱、画布集合；**合成成片**（Media3 Transformer 按序拼接 + 混入配音，720P/1080P 竖屏 MP4 导出相册 `Movies/Yingge` 并记入资产库）；首次启动引导（Onboarding）；API Key 用 AndroidKeyStore 加密 |
| 受众 | GitHub 开发者 / 独立创作者 / AI 短剧玩家；README 首屏与 Release 页 |
| 必须展示 | ① 一句灵感 → Agent 编排 ② 节点画布 ③ Agent 工具调用轨迹 ④ 资产库/工具箱/技能/画布集合/新手引导 ⑤ 合成成片全流程 ⑥ 真实成片播放与导出 ⑦ 开源品牌收尾 |
| 非目标（本片不宣称） | 不宣称"分镜表视图、口型对齐、声音克隆、后台任务、付费确认"等尚未落地或已推迟功能 |
| 时长 / 画幅 / 语言 | 1920×1080，30fps，约 44.4s；中文主文案 + 等宽英文标签 |
| 音频 | BGM：`assets/audio/bgm/house-vibez.mp3`（121.98 BPM，House）；SFX：Freesound CC0（`public/audio/sfx/`，见 `audio-manifest.json` / `FREESOUND-CREDITS.md`）；交付带 BGM + 无 BGM 两版 |
| 数据口径 | 所有产品画面均出自 Android 模拟器内**虚构演示数据**（自建项目"雨夜天台 / 雨巷谜案 / 竹林剑客"，AI 生成图像与虚构对话），不含真实用户数据、API Key、手机号或本机路径。截图原始尺寸 1080×2400，`textures/` 内未做手搓复刻。引导页只使用第 1 页欢迎页（第 2 页含 Key 输入框，不出现） |

### 需求 → 执行决策表

| 需求 | 执行决策 |
|---|---|
| 开源仓库首屏演示片 | 16:9 横屏，H.264 + AAC，`+faststart`，另出无 BGM 版方便平台配乐 |
| 深色 UI 产品 | 全片墨夜底 `#07070C` + 品牌紫 `#8B5CF6` / 青 `#22D3EE` / 粉 `#FF4D8D` 光晕；不套用 Ink Press 纸墨风，不漂移赛博朋克 |
| 真实页面 | 11 张模拟器真实界面截图 + 1 段真实导出的成片 `final-cut.mp4`（5.06s，720×1280，AAC 立体声）；手搓 UI 仅限非复刻场景（字标、标题卡、聚光舞台、卡面标签、流程说明条） |
| 快节奏 BGM | 先做节拍网格分析（`analysis/beat_analysis.py` → `beat_data.json` / `grid_drift.json`），全部镜头边界锚到 `beatF(n)`；渲后回测切点 |
| 单一动效原则 | 每个镜头一个主动效：墨线字标 / 聚光推近 / 画布运镜 / 条目打勾流 / 发牌 / 字卡 / 三态流程 / 成片播放 / 合影收尾 |
| 时长控制 | 9 个镜头：4 个 12 拍段（首页/画布/Agent/发牌）+ 4 个 8 拍段（开场/字卡/流程/成片）+ 收尾 150f（含 ~1.7s 字标 hold），能量递进 |

---

## 阶段 1 · 视觉方向：霓虹墨夜（Neon Ink · 深色工作室）

从产品自身设计系统（`ui/theme/Color.kt` 与 launcher icon）提取 tokens，全片复用：

| Token | 值 | 用途 |
|---|---|---|
| Ink | `#07070C` | 全片底色 / 暗场 |
| Elevated / Surface | `#101018` `#14141D` `#1C1C28` `#262635` | 面板、卡片、描边 |
| Stroke | `#2B2B3A` | 1px 描边（画面中用 `rgba(255,255,255,.07–.12)` 等价） |
| Text | `#F4F4F8` / `#9B9BAE` / `#6B6B7E` | 主 / 次 / 弱文案 |
| Violet（主） | `#8B5CF6` | 渐变起点、聚光/光晕主色 |
| Cyan（辅） | `#22D3EE` | 渐变终点、勾选、光束高光 |
| Pink | `#FF4D8D` | 三色渐变点缀、品牌 glint |
| Green | `#34D399` | 完成 / 已导出 |
| 渐变 | `linear-gradient(90deg,#8B5CF6,#22D3EE)`；三色 `#8B5CF6→#22D3EE→#FF4D8D`（logo 框描边） | 按钮、下划、强调词、光束 |
| Logo | `ic_launcher_foreground` 矢量：渐变胶片画框 + 四角节点连线 + 中心光点 | S1/S5/S9 与面板头部 |

字体：中文/西文主文案 `Inter, Segoe UI, Microsoft YaHei, PingFang SC`（800/900 粗体标题 + 300 细体对比，延续模板"粗/细两行"节奏）；标签与数字 `JetBrains Mono, Cascadia Code, Consolas`。圆角：手机 52–54px、卡片 20–28px、胶囊 999px（与 App 的圆角气质一致）。材质：冷白聚光（`rgb(214,224,255)`）、体积光柱 + 浮尘（青/紫/白）、细点阵/网格（画布暗示）、feTurbulence 拉丝暗桌、胶片颗粒 0.05–0.06、暗角。

### 动效性格 tokens（品牌 → 动效参数）

- 能量轴：中高（AI 创作工具 / 开发者）→ 主入场 ~14–20f；调性轴：活泼但有序。
- 入场：`EASE.out = bezier(0.16,1,0.3,1)`；落地/弹起：`EASE.pop = bezier(0.2,1.25,0.3,1)`（y1>1 真过冲）；相机推进：`bezier(0.35,0,0.2,1)`；退场：`EASE.exit = bezier(0.5,0,0.75,0)`。
- hold 预算：S1 字标满态停留 ≈47f（1.57s，f58–104）；S2 归位 hold 35f；S8 信息全亮后 hold ≈54f，成片持续播放；S9 字标与标语满态停留 ≈50f（1.67s，f1273–1322）后 10f 淡出。
- 镜内子节拍全部落在拍点或其半拍上（见时间轴）。

### 参考片 motion breakdown

未使用用户参考片；每镜头按对应 lens card 的 demo TSX 调校参数适配（见阶段 2 表）。

---

## 阶段 2 · 功能 → 镜头映射

| 功能 / 信息 | 镜头 | 镜头卡与变体（Gallery） | 参考 demo TSX | 适配要点 |
|---|---|---|---|---|
| 品牌立名 + 主张 | S1 开场 | `brand-ink-open` | `demos/typography/brand-ink-open/BrandInkOpen.tsx` | 准星描画→逐字铅印（渐变 glint）→打字机眉题；深色底 + 品牌渐变；2 字字标加宽间隔（12/23f），满 51f hold 后上浮消散 |
| 核心定位：手机里的短剧创作台 | S2 首页主视觉 | `spotlight-hero-card`（graphite·钨丝聚光 → 冷白聚光） | `demos/opening/spotlight-hero-card/SpotlightHeroCard.tsx` | 保留完整时间表：开灯 2f 亮/1f 回闪/稳、光池 3 站游走、LOCK=34、PUSH 40–58、RISE 56–66（POP_EASE）、双圈轮廓光束 68–82 / 88–108、注记 70–84 + 马克条 84–96、RESEAT 124–142、hold；3D 相机改绕单台手机（zoom 0.92→1.38, rotY 13°）；轮廓光束改品牌渐变+白芯 |
| 无限画布 + 节点流水线 | S3 画布 | **自建（PageCam 2.5D 运镜）** | 参考 `template` 的 PageCam2D 坐标数学 | 真实 `canvas.png` 在手机屏幕内做焦点推拉（全景→节点簇 1.5x→下摇视频/配音 1.58x→拉回）；左栏 3 条流水线卡片按拍出现。风险：新写运镜，用静帧 + 成片抽帧验证取景 |
| Agent 一句话编排 + 工具轨迹 | S4 Agent | `ai-stream-response`（卡文档在 `references/shots/interaction/`，**不在 `gallery/api/library.json` 124 张索引内**，本地无参考样片与 style-key；按 demo TSX 核对） | `demos/interaction/ai-stream-response/StreamResponse.tsx` | 保留面板结构（头部 / 用户气泡 / 摘要 clip-path 展开 +18..32 / 5 条带 CheckIcon 的轨迹行 cue 46/56/66/76/86 / 底部完成行 +104..116 / 完成脉冲 +110..120）；摘要落定后 hold 14f、首行 cue ≥42（命门）；左侧面板承载轨迹，右侧放真实 `agent.png`；行内容对齐真实工具调用（get_canvas / add_node / connect_nodes / generate_image / generate_video + 旁白配音） |
| 资产库 / 工具箱 / 技能 / 画布集合 / 引导 / 成片 | S5 六屏发牌 | `deck-deal-flyin` | `demos/ui-entrance/deck-deal-flyin/DeckDealFlyin.tsx` | 保留牌堆 orbit + 预备（26–36 下压 48px/回拉 30px）+ 硬加速发牌（DIVE_EASE 9f + SETTLE_EASE 4f，残影/过冲/落定影）+ Hermite 相机拉远（+58 rotX 12）→追牌升起→俯看落位（+88 rotX 21, persp 2100）→回正缓推（+118 rotX 3） + 左下粗/细两行标题与落地计数；26 张样板卡换成 6 张真实界面卡（188×418），堆高 6×12px，落位标签 32px 随卡飞行 |
| 成片能力主旨 | S6 字卡 | `paper-title-card`（深色品牌蒙皮） | `template/src/aifl/PaperTitleCard.tsx` | 保留逐词铅印（delay 8+5i、scale 1.26→1、blur→0）、渐变斜体强调词、下划 scaleX（20–38）、mono 副标（14–28）；纸底换墨夜 + 品牌光晕；时长 118f（满态 hold 70f，超出卡片 50–55f 定式，有意放缓作呼吸段）；kicker「FINAL CUT · 竖屏成片」不占编号，副标点题「合成成片」 |
| 合成成片操作流 | S7 流程三态 | **自建（真实界面三态切换）** | — | `fc-sheet → fc-progress → fc-done` 真实截图硬切（30/58f，无叠化重影），点击涟漪对准「开始合成成片」按钮（x50% y80.9%）；右侧清单 3 条 + 状态卡（就绪 → 合成中：不确定进度条，不给与截图「3%」矛盾的百分比 → 成片已导出文件卡） |
| 真实成片 + 导出结果 | S8 成片播放 | `ClipCard` 思路（9:16 竖屏画框） | `assets/lib/ClipCard.tsx` | 直接播放真实导出的 `final-cut.mp4`（OffthreadVideo，静音）；画内进度条与右侧读数、时间码同源 `cur = f/30`（上限 5.0s，`progress = cur/5.0`），随成片播放同步前进（镜头 119f 播到 3.9s/5.0s）；右侧导出要点 + 文件卡（真实文件名 `yingge-雨夜天台-20261217-164323.mp4`） |
| 品牌收尾 + 开源信息 | S9 合影 | `outro-group-photo-launch` | `demos/outro/outro-group-photo-launch/OutroGroupPhotoLaunch.tsx` | 保留 9 元素四方向飞入（cue 4..28 每 3f，FLY_EASE y1=1.4）+ 落地压实 + recede（42–50）+ crane（rotateX 4°→0, scale 1.06→1）+ 缓推 + 光带扫过（2–14）+ 舞台光（42–58）+ 字标逐字（42+i）+ 短线（58–70）+ 延长线（58–66→72）+ 浮尘/bokeh + 细颗粒；元素=6 台真实界面手机 + 3 张剧集封面；字标=LogoBadge+「影格」+ 标语「把一句话，变成一部短剧」(44px) + 开源行与仓库地址 (34px)；**适配说明**：未移植 demo 的 SpeedBlur 方向性运动模糊（Web 端无逐元素方向模糊原语），以 FLY_EASE 过冲 + 落定压实 + 影子滞后替代 |

---

## 阶段 3 · 分镜与帧级时间轴

音乐结构（`analysis/beat_data.json`）：121.98 BPM，`t0=0.05s`，`T=0.491884s`；主律动自 b16（7.92s）进入；能量抬升在 b32（15.79s）与 b64（31.53s）。切点全部用 `beatF(n) = round((SOURCE_BEAT0 + OUTPUT_AUDIO_OFFSET_SEC + n·T)·30)`，输出偏移 `OUTPUT_AUDIO_OFFSET_F = 1.28`（见阶段 6 实测记录）。

- **冷白闪转场**（R4：全画面闪帧 ≤3 处且间距 ≥16 拍）：仅 b20（S3 入）、b44（S5 入）、b72（S8 入）3 处，间隔 24 / 28 拍。
- **底部解说字幕**：54px Sans 粗体 + 深色胶囊 + 渐变编号（≥5% 帧高），底距 16px；每条停留 ≥2.5s。

| # | 镜头 | 拍号 | 帧区间（from→to，dur） | 页面状态 / 素材 | 主动作 | 字幕 | 转场与 SFX（目标峰值帧） |
|---|---|---|---|---|---|---|---|
| S1 | 品牌开场 | b0–8 | 0→121（121f） | 无截图（手搓字标） | 准星描画 → 「影格」逐字铅印（12/23f，glint）+ 标语逐词（38/45f）+ 打字机眉题（34f 起，30px）→ 满态 hold ≈47f → 上浮消散（105→121） | — | —（S1 无 SFX，音乐自开场进入） |
| S2 | 首页主视觉 | b8–20 | 121→298（177f） | `home.png`（雨夜天台等真实作品） | 开灯（+1..6）→ 光池 3 站（+4..28）→ LOCK +34 → 3D 推进 +40..58 → 手机弹起 +56..66 → 光束两圈 +68..82 / +88..108 → 注记卡 +70..84「从一句灵感，到一部短剧。/ Agent 排好分镜、生图、配音、连线。」、马克条 +84..96 → 归位 +124..142 → hold | 01 竖屏短剧创作台，装进一部手机（+54，112f） | 灯闸 click(+2)、深 whoosh(+48)、pass-by(+60)、Shine(+70)、Impact(+142) |
| S3 | 画布 | b20–32 | 298→475（177f） | `canvas.png`（5 节点 4 连线） | 手机浮入 → 焦点推近节点簇（+24..66）→ 下摇视频/配音节点（+78..116）→ 拉回全景（+130..160）；左栏标题/副标/3 条流水线卡（+44/62/80，头 34px / 尾 30px） | 02 无限画布：每个节点，都是一镜（+34，126f） | 冷白闪 @298；轻 whoosh(+2)、pass-by(+88) |
| S4 | Agent | b32–44 | 475→652（177f） | `agent.png`（真实对话 + 工具调用） | 面板浮入 → 摘要 +18..32 → 轨迹行 5 条逐条打勾（+46/56/66/76/86，32px 行文）→ 完成行 +104..116 → 完成脉冲 +110..120 → hold；右侧手机入场 | 03 Agent 编排：拆需求、调工具、连节点（+40，120f） | 轻 whoosh(+2)、Toast(+114) |
| S5 | 六屏发牌 | b44–56 | 652→829（177f） | 6 张真实界面：`assets / tools / skills / canvaslist / onboard / fc-done` | 牌堆 orbit（0–28）→ 预备（26–36）→ 6 张卡按 36/49/60/69/77/84 发出（9f 飞行 + 4f 落定）→ 相机拉远 → 追牌升起 → 俯看落位（+88 rotX 21）→ 回正缓推（+118 rotX 3）；网格上移至 y40–898 让出字幕位 → 标题两行（+98/106）+ 计数行（+94）→ hold | 04 资产库、技能、画布集合，全内置（+84，92f） | 冷白闪 @652；深 whoosh(+6)、翻牌 ×6（cue+10，A/B 双样本交替，峰值 −7→−8.8 dBFS 阶梯）、轻 Impact(+97) |
| S6 | 字卡「一格一镜，一画成片。」 | b56–64 | 829→947（118f） | 纯字卡 | 眉题「FINAL CUT · 竖屏成片」(32px) → 逐词铅印（+8 起每 5f）+ 渐变斜体「一画」+ 下划（+20..38）+ 副标「合成成片 · 按序拼接 · 混入配音 · 9:16 MP4」(34px，+14..28) → 末 10f 淡出 | — | 轻 whoosh(+2)、Sparkle Burst(+24) |
| S7 | 合成成片流程 | b64–72 | 947→1065（118f） | `fc-sheet.png` → `fc-progress.png` → `fc-done.png` | 手机三态硬切（+30 / +58，无叠化重影）；点击涟漪（+25..38）对准开始合成按钮（y 80.9%）；状态卡：就绪 → 合成中（+30..58，不确定进度条，不给与截图「3%」矛盾的读数）→ 「成片已导出」勾选弹出 + 文件名/说明（+58 起）→ hold | 05 选镜头、混配音，一键合成（+32，84f） | 轻 whoosh(+2)、Click(+25)、Toast(+58) |
| S8 | 成片播放 | b72–80 | 1065→1183（118f） | `final-cut.mp4`（真实导出，720×1280） | 9:16 画框（484×860）入场即播放；画内进度条与右侧读数/时间码同源 `cur=f/30`（上限 5.0s）；右栏标题（+12..28）+ 3 条要点（+36/48/60）+ 文件卡（+52..64）+ 播放器读数（+40..52）→ hold（视频继续播） | 06 9:16 MP4 存入相册，随时分享（+42，76f） | 冷白闪 @1065；深 whoosh(+4) |
| S9 | 合影收尾 | b80–b85 + hold | 1183→1333（150f） | 6 界面手机 + 3 封面 + Logo/字标 | 9 元素飞入（4/7/10/13/16/19/22/25/28）→ recede（42–50）→ 字标：Logo（38–46）+「影格」逐字（42/45）→ 渐变短线（58–70）+ 延长线 → 标语 44px（68–80）+ 开源行 34px（78–90）→ hold ≈50f → 淡出（140–150） | —（outro 保持干净） | riser（峰值对准 +58）、Deep Impact(+58)、Sparkle Burst(+70) |

能量曲线：S1 低（品牌呼吸）→ S2 中（聚光主角）→ S3 中 → S4 中高（条目录入）→ S5 高（发牌 + 相机追逐）→ S6 呼吸（字卡）→ S7 高（状态流）→ S8 高（真实成片落证，恰逢 b64 后主抬升段）→ S9 最高（riser → impact → sparkle + 合影）。

### 验收帧（静帧自检用，绝对帧）

- S1：30 / 70 / 112 · S2：133 / 185 / 220 / 271 · S3：307 / 368 / 420 / 463 · S4：495 / 530 / 565 / 615 / 640 · S5：666 / 708 / 750 / 790 / 820
- S6：849 / 889 · S7：962 / 980 / 990 / 1017 / 1040 · S8：1085 / 1145 / 1175 · S9：1195 / 1233 / 1293（共 34 帧，`scripts/qa-stills.mjs` 默认清单，终版已重出到 `out/qa/`）

---

## 阶段 4 · 最终素材

- 来源：Android 模拟器（虚构演示数据）1080×2400 PNG 真实界面截图 × 11（`home / canvas / agent / assets / tools / skills / canvaslist / onboard / fc-sheet / fc-progress / fc-done`）；真实导出成片 `final-cut.mp4`（`Movies/Yingge/yingge-雨夜天台-20261217-164323.mp4`，5.056s，720×1280，H.264 + AAC）；封面 4 张（`cover-rain / cover-alley / cover-rooftop / cover-bamboo`，720w JPG，源自演示项目里的 AI 生成图，无 EXIF）。
- 存放：`promo/public/textures/`、`promo/public/final-cut.mp4`；无需 dev server（原生 App 无 Web 页面），无可重跑 capture 脚本（截图在模拟器手工采集，已在制作记录中列明）。

## 阶段 6 · 声音设计

- **BGM**：`house-vibez.mp3`（Mixkit 免费许可，随 video-shotcraft `assets/audio/bgm` 提供），121.98 BPM；音量 0.27，4f 淡入、末 26f 淡出；`bgm` 为 inputProp，`props-nobgm.json` 渲无 BGM 版。
- **混音基线（终检 A6 修订）**：SFX 按 `audio-manifest.json` 的源峰值逐个定 `volume`（允许 >1 增益，如 `fs-120508` 源峰 −13.3 dBFS → 2.07/1.84/1.64 倍），使每条 SFX 渲染峰值落在 −3.4…−12 dBFS、高于同窗 BGM RMS ≥12 dB（此前 SFX 层整体比 BGM 低 12.4 dB，翻牌/Toast/Sparkle 等被掩蔽）。终渲响度见下方「渲后回测」。
- **SFX**（全部 Freesound CC0，11 个文件，`public/audio/sfx/audio-manifest.json` + `FREESOUND-CREDITS.md` 留档）：
  - `fs-701104` Whoosh stereo light（xkeril）—— 轻入场 whoosh
  - `fs-877977` Whoosh Deep Heavy（Qvantor）—— 相机推进/拉远
  - `fs-877978` Whoosh Fast Pass-By（Qvantor）—— 弹起/下摇
  - `fs-120508` 1cards.wav（bigmac4029）—— 发牌翻牌 A
  - `fs-554208` cardsound32562（memes_hodachy）—— 发牌翻牌 B（与 A 交替防机枪感）
  - `fs-859482` Cinematic Riser #3 subtle（BeaconStudio）—— 收尾 riser
  - `fs-754422` DSGNImpt_Deep Cinematic Impact 3_ZAZZ（zazz.sound.design）—— 落地/字标
  - `fs-879797` Shine Chime（Qvantor）—— 光束
  - `fs-880771` Sparkle Burst（Qvantor）—— 下划/延长线
  - `fs-872341` Click_9（SignatureSoundsOrg）—— 灯闸/点击
  - `fs-878254` UI Toast Notification（Qvantor）—— 执行完成/导出完成（叙事理由：系统 Toast 提示）
- **钉帧公式**：`Sequence.from = round(目标峰值帧 − 音源峰值滞后帧 − 输出音轨偏移帧)`；逐文件 `PEAK_LAG_F` 来自 `energy_peak_seconds × 30`（`fs-554208` 峰值滞后 0.155s = 4.65f）；`OUTPUT_AUDIO_OFFSET_F` 按本渲染管线（Remotion 4.0.484 + AAC 48kHz + mp4）实测并记录于 §实测记录。
- **S5 发牌双样本**：`fs-120508`（A）与 `fs-554208`（B）交替，音量按目标峰值递减（−7.0 → −8.8 dBFS），间隔 13→11→9→8→7f 跟随动画加速。
- 长样本（impact 7.9s、riser 3.0s、whoosh 2.3–3.0s）全部给 `durationInFrames` 窗口。

### 实测记录（管线四要素 / 探针 / 测法 / 日期）

- 管线：Remotion 4.0.484 + `remotion render`（H.264 + AAC 48kHz，mp4）+ 系统 Chrome（`--browser-executable`，headless shell 下载过慢）；日期 2026-12-18（终检修订版重渲）。
- 输出音轨偏移测法（`analysis/measure_output.py`）：解码为 16kHz 单声道，取 BGM 原文件与渲出音轨各 0–30s 做 FFT 归一化互相关，峰值滞后 ÷ 16000 × 30 → 帧（互相关方向已用合成 +100 样本延迟校验）；结果写入 `analysis/render_backtest.json`。
- SFX 峰值滞后：`audio-manifest.json` 的 10ms RMS 能量峰时间 × 30fps。
- 回测：渲出成片抽音轨做全频带对数谱通量瞬态检测（hop 128 / win 512，自适应阈值 + 抛物线插值），与设计切点帧号逐拍比对。

### 渲后回测（终版，2026-12-18 终检修订后重渲）

输出音轨偏移：**+677 样本 @16k = +42.31 ms = +1.269 帧**（与时间线采用的 `OUTPUT_AUDIO_OFFSET_F = 1.28` 相差 0.011 帧；`docs/video/yingge-promo.mp4` faststart 重封装后复测同值）。

| 拍点 n | 设计切点帧 | 实测瞬态帧 | 误差（帧） | 误差（ms） |
|---|---|---|---|---|
| 8（S1→S2） | 121 | 120.81 | −0.19 | −6.2 |
| 20（S2→S3） | 298 | 297.84 | −0.16 | −5.2 |
| 32（S3→S4） | 475 | 474.83 | −0.17 | −5.7 |
| 44（S4→S5） | 652 | 651.86 | −0.14 | −4.7 |
| 56（S5→S6） | 829 | 828.90 | −0.10 | −3.4 |
| 64（S6→S7） | 947 | 946.87 | −0.13 | −4.5 |
| 72（S7→S8） | 1065 | 1064.96 | −0.04 | −1.4 |
| 80（S8→S9） | 1183 | 1183.00 | −0.00 | −0.0 |

最大绝对误差 **0.19 帧**（≤3 帧验收线），全部落在拍点当帧（−0.2…0 帧，AAC 管线偏移已补偿）。

音频终测（`ffmpeg volumedetect` 与逐条 SFX 窗）：
- 带 BGM 版：mean **−22.1 dB**，max **−2.1 dBFS**（无削波）；无 BGM 版（仅 SFX）：mean **−27.2 dB**，max **−3.4 dBFS**。BGM 层 RMS ≈ −23.75 dB。
- 26 条 SFX 实测峰值帧与目标帧误差 ≤ **0.73 帧**；每条 SFX 渲染峰值 −3.4…−12.0 dBFS，高于同窗 BGM RMS **≥12.0 dB**（修订前为 −14…−20 dB SNR）；S5 六连翻牌峰值 −7.0 / −6.8 / −8.1 / −7.8 / −9.1 / −8.8 dBFS（A/B 交替），S9 riser+impact 峰值 −3.4 dBFS。
- 两版容器：1920×1080 / 30fps / 1333f / 44.48s / H.264 + AAC 48k 立体声，约 32.2MB。

### 交付核验

- 两版成片：`out/promo.mp4`、`out/promo-nobgm.mp4`，均 1920×1080 / 30fps / 1333f / 44.48s 容器时长 / H.264 + AAC 48k 立体声，约 32.2MB；交付件 `docs/video/yingge-promo.mp4`、`yingge-promo-nobgm.mp4` 为 `-c copy -movflags +faststart` 无损重封装。
- 工作台一致性（修订后重跑 `parity`，9 帧：f185/420/560/700/790/889/1017/1145/1293）：**9/9 帧逐像素一致（差异像素 0）**，拆解无损。
- QA 静帧：34 帧终版重出 `out/qa/f*.png`、`out/qa/storyboard.jpg`、`out/qa/sheets/`；README 海报 `docs/screenshots/00-promo-poster.jpg` 取自终版 f1145。
- 独立终检：`promo/REVIEW.md`（干净上下文首检报告：7 必须修复 / 16 建议 / 7 无法验证）。修订处置见下节。

### 终检修订记录（2026-12-18）

| 必须修复项（REVIEW.md §五） | 处置 |
|---|---|
| 1 Q11 字幕与小字过小、04/05/06 停留过短 | 底部字幕 22px → **54px** Sans 粗体 + 深色胶囊 + 渐变编号（底距 16px），六条重排为 112/126/120/92/84/76f（均 ≥2.5s）并精简 03–06 文案；kicker 24 → 32px；S4 轨迹由 7 条压为 5 条换取 32px 行文（行高 76px）与 32px 摘要；S3 副标 32 / 行头 34+行尾 30 / 脚注 26；S5 卡签 32 / 计数 34+26；S6 副标 34；S7 清单 34 / 文件名 26 / 说明 24；S8 清单 34 / 文件名 26 / 元信息 24 / 时间码 28 / PLAYING 22；S9 标语 44 / 开源行 34；S1 眉题 30 |
| 2 A6 SFX 被 BGM 掩蔽 | BGM 0.44 → **0.27**（加 4f 淡入）；SFX 按源峰值逐个设 volume（允许 >1）；补第二翻牌样本 `fs-554208`（CC0）与 `fs-120508` 交替；实测每条 SFX 峰值 −3.4…−12 dBFS、高于同窗 BGM RMS ≥12 dB，promo max −2.1 dBFS 无削波 |
| 3 S8 进度条与时间码矛盾 | 画内进度条与右侧读数、时间码同源 `cur = f/30`、`progress = cur/5.0s`；镜头 119f 播到 3.9s/5.0s，收尾读数一致 |
| 4 S4 摘要→首行仅隔 2f（命门） | 摘要改 +18..32，轨迹首行 cue 46（hold 14f ≥12、首行 ≥42） |
| 5 S7 手机「3%」与右栏 86–99% 矛盾 | 右栏「合成中」改为不确定进度条（无百分比数字），三态在 +30/+58 硬切（同时消除 4f 叠字） |
| 6 R4 全画面闪帧 4 处、间隔不足 | 减为 **3 处**：b20 / b44 / b72（间隔 24、28 拍 ≥16） |
| 7 P3 文案与产品口径不符 | S7 清单改「可调整镜头顺序」（对应 FinalCutSheet 箭头）；S8 副标/要点/字幕 06 改为「随时分享」「系统分享，发送到任意应用」等与系统分享能力一致的表述 |

建议项处置：① S7 状态叠字 → 硬切解决；② 点击涟漪 y 82.3% → 80.9%；③ S5 相机补「追牌升起 → 俯看落位（+88 rotX 21）→ 回正（+118 rotX 3）」，预备 48/30、堆高 6×12，SPEC 已更正；④ 翻牌双样本已做；⑤ S6 kicker 去掉重复编号；⑥ S7/S8 版式同构保留（流程→结果两段叙事所需）；⑦ S3 放大清晰度保留现状（源图 1080w 缩放显示，3D 父层下 CSS zoom 会改布局盒）；⑧ S6 副标点题「合成成片」；⑨ S6 118f 放缓已记入 SPEC；⑩ S9 方向性运动模糊未移植，记入 SPEC 适配说明；⑪ S1 无声与 SPEC 修正一致；⑫ S8 分享措辞已收敛；⑬ 终版重出 34 帧 QA 静帧与 storyboard；⑭ SPEC 勘误全部修正（11 张截图 / 镜头分段 / S1 hold 47f / S5 相机 / S1 声音）；⑮ S2 注记衬底 560→500px（右缘 936 < 手机左缘 951）；⑯ BGM 加 4f 淡入。

保留的无法验证项（与 REVIEW.md §七一致）：Gallery 动态样片本地缺失，动态一致性以 demo TSX 为基准；`ai-stream-response` 不在 `gallery/api/library.json`（已在本文件阶段 2 注明）；模拟器截图采集过程无法在仓库内复现。
