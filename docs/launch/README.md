# 发布物料 · v0.1.0

这里放影格首次公开发布要用到的全部文案、清单和视觉素材，均不含密钥与个人联系方式。GitHub 仓库地址按 `https://github.com/Fischer-pixel/yingge` 编写，若仓库名不同请全局替换。

| 文件 | 用途 |
| --- | --- |
| [checklist.md](checklist.md) | 发布前检查、签名与 Release 核验、发布日时间线、指标表 |
| [release-notes-v0.1.0.md](release-notes-v0.1.0.md) | GitHub Release 正文（可直接粘贴） |
| [announcement-zh.md](announcement-zh.md) | 中文各平台文案：少数派 / 酷安 / 即刻 / V2EX / 知乎 / B 站 / 抖音 / 小红书 / 朋友圈 |
| [announcement-en.md](announcement-en.md) | 英文文案：Product Hunt / Show HN / Reddit / X |
| [press-kit.md](press-kit.md) | 媒体与博主资料包：标准简介、关键事实、素材索引、品牌规范 |
| [faq.md](faq.md) | 用户与评论区常见问题（可直接贴作置顶评论或群公告） |
| [assets/README.md](assets/README.md) | 素材清单、HappyWan 生成提示词与来源说明 |
| [assets/](assets/) | 社媒封面、海报、横竖版剧照、独立 Logo SVG |
| [../index.html](../index.html) | GitHub Pages 落地页（Pages 源选 `master` / `/docs` 即可访问） |
| [../video/](../video/) | 16:9 宣传片（带 BGM / 无 BGM）与 9:16 竖屏展示片 |
| [../screenshots/](../screenshots/) | 12 张真机 / 模拟器截图与宣传片海报帧 |
| [../diagrams/](../diagrams/) | 工作原理图（drawio / svg / png） |

仓库级配套：根目录已补 [CONTRIBUTING.md](../../CONTRIBUTING.md)、[SECURITY.md](../../SECURITY.md)，`.github/` 下补了 Bug / Feature Issue 模板与 PR 模板；README 中英文已链接本目录、竖屏展示片与落地页。

## 建议使用顺序

1. 按 [checklist.md](checklist.md) 完成仓库设置、Release 签名 Secrets 准备，并用干净的 Release APK 在真机上走一遍完整链路。
2. 推送 `master` 并打 tag `v0.1.0`，等 Actions 生成 Release；把 [release-notes-v0.1.0.md](release-notes-v0.1.0.md) 贴入 Release 说明，确认 APK 已签名并可安装。
3. 仓库 About 填简介与 Topics，Social preview 上传 `assets/og-cover.png`；开启 GitHub Pages（`master` / `/docs`），检查 `docs/index.html` 能播放宣传片。
4. 发布日按 [checklist.md](checklist.md) 的渠道顺序投放：[announcement-zh.md](announcement-zh.md) 取各平台版本，[announcement-en.md](announcement-en.md) 用于海外平台；置顶评论用 [faq.md](faq.md)。
5. 有博主或媒体联系时，直接发 [press-kit.md](press-kit.md) 与 `assets/` 目录。

## 关于生成素材

`assets/still-rooftop.jpg`、`assets/hero-horizontal.jpg` 以及 9:16 竖屏展示片里的三个原创短剧镜头由阿里云百炼 HappyWan 生成（`happywan` 模型，720P，5 秒，9:16），提示词与制作方式见 [assets/README.md](assets/README.md)。它们只作为「影格可以做出什么」的示例作品，不冒充应用界面截图；产品界面截图全部来自真实运行画面。
