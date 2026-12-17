# 知屿 · 基金从业

基于 Kotlin、Jetpack Compose 与 Material 3 的离线学习应用，支持 Android 9 及以上。提供分类练习、间隔复习、考点自测、模拟考试和可选的随题 AI 答疑。

**本仓库提供脱敏的程序源码和更新包，不分发课件和个人数据。** [下载公开更新包](https://github.com/ruoruo43/fund-study/releases/latest)。检查版本和下载不需要 GitHub 账号、令牌或应用登录。

## 安装和更新

- **首次使用**需要自行准备有权使用的离线学习库，构建或安装含资料的专用版。内置版离线启动后，自动校验并准备资料，无需选择文件。
- **已安装用户**在“设置 → 应用更新”检查版本。下载后会核验 SHA-256、包名、版本和签名，再交给 Android 确认安装。也可直接用系统文件管理器打开同签名的新版 APK。
- 公开的 FundStudy.apk 适用于已有本地学习库的设备。它不下载题库，也不会替换本机的学习记录。若直接在空设备上安装此更新包，只能看到初始化说明与设置界面。
- 覆盖安装时请勿卸载或清除数据。请妥善保存自己的内置版安装文件以备更换设备。

## 使用

| 功能 | 用法 |
|---|---|
| 今日练习 | 按距离目标还差的题数，每轮至多 10 题。优先处理到期题、回顾错题，并补入新题 |
| 双向对照 | 从解析查看相关讲义，或从知识点预览关联题目并练习 |
| 试卷进度 | 按卷保留位置和答题卡。题库统计同题共享，答题卡按本轮题号区分 |
| 复习计划 | 设置每日目标，查看近七天趋势、到期题与待复习的知识点 |
| 阅读外观 | 跟随系统或指定深浅色，在试题和讲义中调节正文字号 |
| 薄弱考点 | 依据答题记录选择同一标签的其他题目 |
| 考点自测 | 在揭晓前写出关键词或推导过程，按需存为笔记 |
| 模拟考试 | 本地计时和复盘。未作答题不记为个人新错题 |
| 随题答疑 | 点击可拖动的“问 AI”，预览当前内容，主动发送后才访问配置的服务 |
| 离线资料 | 阅读文本与原版图，空格分隔多个关键词，匹配同时包含这些词的条目 |

## 开发

使用 JDK 17、Android SDK 35、Build Tools 35.0.0。依赖校验文件和 Gradle wrapper 散列均已提交。默认构建不包含任何学习库资源。

```sh
./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease :app:runtimeInventory --dependency-verification strict
python tools/check_osv.py
```

发布包需要由自己的密钥签名。未提供签名环境时，发布构建输出未签名 APK。调试版使用不同包名。源码中的测试仅使用合成数据和本地 HTTPS 服务。详见 [构建与分发](docs/RELEASE.md)、[隐私和答疑接口](docs/PRIVACY.md)、[组件来源](docs/UPSTREAM.md)、[学习设计与性能核验](docs/LEARNING.md)。

目录 app/src/main/java/app/lumos/fund 下，Library.kt 负责只读资料和首次初始化，Ledger.kt 负责进度事务和迁移，Engine.kt 负责搜索和练习选题，Coach.kt 与 StudyModel.kt 负责学习状态，Tutor.kt 与 Protocol.kt 负责上下文和接口，Network.kt 与 Settings.kt 负责更新校验和设置。
