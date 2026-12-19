# 贡献指南

感谢愿意帮影格变好。提交前请先看下面几条，能省掉很多来回。

## 报告问题

- 先搜索已有 Issue，避免重复。
- 用 Bug Report 模板，写清：机型与 Android 版本、应用版本（设置页底部）、复现步骤、期望结果、实际结果；涉及 Agent / 生成问题时附上报错文案或截图。
- **不要**在 Issue、截图或日志里暴露 API Key、私人文档正文或未公开作品；截图前请打码。

## 提交代码

1. Fork 仓库并从 `main`（或当前默认分支）切出分支。
2. 环境：JDK 17+、Android SDK 35、Gradle 8.9（wrapper 已带）。
3. 构建与测试：

   ```bash
   ./gradlew :app:testDebugUnitTest
   ./gradlew assembleDebug
   ```

   纯逻辑改动（token 估算、上下文组装、截断、迁移、命名清洗等）必须带 JUnit 4 单测，放在 `app/src/test/java/com/yingge/frame/`。
4. 改动保持聚焦：一个 PR 解决一件事，不顺手重构无关文件；新增依赖前先在 Issue 里讨论，项目刻意保持轻依赖（无 Room / 无 Retrofit）。
5. 提交信息用中文 conventional commits（如 `feat(agent): …`、`fix(canvas): …`、`docs: …`）。
6. PR 描述写清：改了什么、为什么、怎么验证（命令或真机步骤）；界面改动附截图或短录屏。

## 许可与 CLA

- 项目以 AGPL-3.0 + 商业授权双许可发布。
- 首次提交 PR 即表示你同意 [CLA.md](CLA.md)，授权项目在商业许可下使用你的贡献。不同意 CLA 的改动请不要提交 PR。

## 安全漏洞

不要公开提交安全 Issue，按 [SECURITY.md](SECURITY.md) 私下报告。
