# 发布前检查与发布日清单

按顺序执行。标了「必须」的项没过，不要对外发链接。

## 一、发布前 24 小时（必须）

### 1. 仓库与链接

- [ ] 仓库地址确认是 `https://github.com/Fischer-pixel/yingge`；若改过名字，全局搜索并替换 `docs/launch/`、`docs/index.html`、README 里的旧地址
- [ ] `git status` 干净；最近的提交数与你预期一致；最近一次全仓安全扫描通过（无 Key、手机号、本机绝对路径、真实机型名、外部产品引用）
- [ ] `.env`、`local.properties`、`keystore.properties`、`*.keystore` 都仍被 `.gitignore` 忽略，`git ls-files` 中不存在
- [ ] README 的 `../../releases` 链接在 GitHub 上点开能到 Releases 页
- [ ] 仓库 About：Description 用 `docs/launch/announcement-zh.md` 第 10 节，Topics 粘贴同一节的列表
- [ ] Social preview：上传 `docs/launch/assets/og-cover.png`（Settings → General → Social preview）
- [ ] 开启 Issues；建议同时开启 Discussions（社区问答 / 作品展示）

### 2. Release 签名（最容易翻车的一项）

`release.yml` 在 `ANDROID_KEYSTORE_*` Secrets 缺失时会产出**未签名** release APK，无法安装。发 tag 前必须确认：

- [ ] 本地准备正式 keystore（例如 `release.jks`，妥善备份，不要进仓库）
- [ ] GitHub → Settings → Secrets and variables → Actions 新增：
  - `ANDROID_KEYSTORE_BASE64`（`base64 -w0 release.jks`）
  - `ANDROID_KEYSTORE_PASSWORD`
  - `ANDROID_KEY_ALIAS`
  - `ANDROID_KEY_PASSWORD`
- [ ] 或本地 `keystore.properties` 指向 keystore，跑 `./gradlew :app:assembleRelease`，用 `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` 确认已签名
- [ ] 如果只能在 Actions 里构建：打 tag 后下载 Release 资产，用 `apksigner verify` 或真机安装确认是已签名包；若搞不定签名，先不要发布该 Release

### 3. 真机验收（用 Release APK，不要用 debug 包）

- [ ] 卸载旧版本，从零安装 Release APK
- [ ] 首次启动三页引导：跳过 / 填入百炼 Key 并验证通过 / 选择起点
- [ ] 生成一张图、一段视频、一段配音（确认 Key、计费、模型均有额度）
- [ ] 文档解析：PDF 与 DOCX 各一份；语音输入识别一次
- [ ] 画布到成片：勾选视频节点 → 排序 → 选择原声/配音 → 720P 导出 → 相册 `Movies/Yingge/` 可见 → 分享面板能发出
- [ ] Agent：失败一次后发「请继续」能续做；重新编辑能整轮替换
- [ ] 冷启动后历史对话、上次画布、资产库内容都在

### 4. 文案与素材

- [ ] `docs/launch/release-notes-v0.1.0.md`：把 APK 的 SHA-256 与大小填进注释位置并取消注释
- [ ] `docs/launch/assets/` 里的封面图、海报、剧照、原始镜头均能找到；`docs/video/yingge-showcase-vertical.mp4` 能正常播放
- [ ] 按渠道挑好文案：`announcement-zh.md`、`announcement-en.md`、`faq.md`
- [ ] 提前 1–2 天向少数派 / B 站 / 媒体投递或预约发布（审核有延迟）；联系博主时发 `press-kit.md`
- [ ] 准备好用于各平台的账号、封面、话题；抖音 / 小红书 / 视频号提前做好定时发布草稿

## 二、发布当天（Day 0）

### 1. 仓库上线

1. 推送 `master`：
   ```bash
   git remote add origin https://github.com/Fischer-pixel/yingge.git
   git push -u origin master
   ```
2. 打 tag 触发 Release：
   ```bash
   git tag -a v0.1.0 -m "v0.1.0"
   git push origin v0.1.0
   ```
3. 等 Actions 跑完，检查 Release：
   - APK 资产存在且已签名
   - 把 `release-notes-v0.1.0.md` 正文贴入 Release 描述（可补充 Known issues）
   - 下载同一份 APK 在干净手机再装一次
4. 开启 GitHub Pages：Settings → Pages → Source `Deploy from a branch`，Branch `master` / `/docs`；访问 `https://fischer-pixel.github.io/yingge/`，确认封面、宣传片、截图、下载按钮全部正常；把该地址填回仓库 About 的 Website。

### 2. 渠道顺序（北京时间）

| 时间 | 渠道 | 用哪份文案 | 备注 |
| --- | --- | --- | --- |
| 10:00 | GitHub + 即刻 | 仓库 + 即刻短文 | 便于其他平台转发引用 |
| 10:30 | 酷安 | 酷安版 | 置顶评论放 FAQ 与「需自备百炼 Key」说明 |
| 11:00 | V2EX 分享创造 | V2EX 版 | 持续回帖，技术问题优先答 |
| 12:00 | B 站（视频） | B 站简介 + 16:9 宣传片 | 简介前 3 行写清定位与开源地址 |
| 13:00 | 抖音 / 视频号 | 抖音文案 + 9:16 竖屏展示片 | 链接放评论区 / 主页 |
| 15:00 | 知乎 | 知乎版 | 同步发一篇文章 |
| 17:00 | 小红书 | 小红书版 + `cover-xhs-3x4.png` | 正文不放外链，放评论区 |
| 21:00 | 少数派 / 公众号 | 长文版 | 若已过审；否则次日早高峰发 |
| 次日 20:00–23:00 | Product Hunt | `announcement-en.md` Product Hunt 段 | 按太平洋时间周中发布更佳；提前找好 3–5 位朋友首日支持 |
| 次日 | Show HN / Reddit | 对应段落 | 遵守自荐规则；先回帖再贴链接，被删不要反复重发 |

### 3. 置顶内容

- 酷安 / 小红书 / 抖音评论区第一条直接贴 `docs/launch/faq.md` 的前 5 个问答与仓库地址
- 所有渠道统一口径：免费开源、Android 10+、自备百炼 Key、APK 在 Releases、不支持 iOS、有 Bug 请提 Issue

## 三、发布后 7 天

- [ ] 2 小时内回复每个平台的评论；把重复问题补进 `faq.md`
- [ ] 每天看一次 Issues，带 `bug` 标签的 24 小时内给出结论（能复现 / 需要日志 / 已修复）
- [ ] 第 3 天：发一条开发日志（下载量、Star 数与已修复问题），配 1 张真实用户反馈截图（打码）
- [ ] 第 7 天：把常见问题修进 v0.1.1 或更新 Roadmap；整理优秀用户作品到后续 Showcase
- [ ] 若遇到「需要 Key 太麻烦」的集中反馈，再评估免费试用额度或录制零配置演示视频，不要一开始就自掏腰包

## 四、指标表（建议每周记一行）

| 日期 | GitHub Star | Fork | Release 下载 | 落地页访问 | 新 Issue 数 | 关闭 Issue 数 | 备注（爆点 / 故障） |
| --- | --- | --- | --- | --- | --- | --- | --- |
|  |  |  |  |  |  |  |  |

辅助看：酷安下载与评论、B 站播放 / 完播、抖音播放 / 评论里问链接的数量、小红书收藏数、7 日留存（如果以后接入统计，保持本地优先原则，先告知用户并允许关闭）。

北极星指标：**每周完成「合成成片」的用户数**（若没有埋点，用 Release 下载转化为 Issue / 群反馈的定性判断，或做一次自愿问卷）。

## 五、风险与应对

| 风险 | 预兆 | 应对 |
| --- | --- | --- |
| Release APK 未签名装不上 | `apksigner verify` 失败 | 立即补签名重打，必要时先手工上传签名 APK 替换资产 |
| 评论集中问「Key 怎么弄」 | 前 10 条评论 3 条以上 | 置顶 FAQ + 发一条 60 秒 Key 申请截图教程 |
| 百炼额度 / 限流报错 | Issue 出现 429 | 公开说明 Token Plan 与普通 Key 的额度规则，给出检查路径 |
| 有人把 Key 贴进 Issue | 通知 / 巡查 | 第一时间编辑 Issue 删除密钥并提醒重置 Key |
| 安全漏洞报告 | 收到私信 / Advisory | 按 `SECURITY.md` 处理，修复后发安全公告与补丁版本 |
| 平台审核不过（AIGC 类应用商店） | 应用商店驳回 | 先以 GitHub + 酷安 + 官网落地页为主，补齐备案 / 资质后再上国内商店 |
| 英文社区反响好但界面是中文 | Reddit / HN 评论抱怨 | 记入下一版计划（i18n 在 Roadmap 里），先提供英文 README 与英文演示片字幕说明 |

## 六、本次发布资料完成度

已就绪：README（中英）、License / 商业授权 / CLA / NOTICE、验证记录、Agent 文档、架构图、11 张截图、16:9 宣传片两版、9:16 竖屏展示片、社媒封面三套、示例镜头与剧照、HappyWan 提示词记录、Release 说明、中英文各平台文案、Press Kit、FAQ、Issue / PR 模板、SECURITY、CONTRIBUTING、GitHub Pages 落地页。

需要你本人完成：GitHub 仓库创建/推送、keystore 与 Secrets、社会平台账号发布、少数派/博主沟通。
