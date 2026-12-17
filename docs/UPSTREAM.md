# 组件、参考项目与取舍

应用使用 Android 原生界面和 Kotlin，直接复用已整理的 SQLite 表与本地图片格式。下列仓库通过 GitHub 连接器核对，组件通过 Google Maven 或 Maven Central 引入。没有执行未知模板仓库的构建脚本，也没有把其他人的签名、API、后端或远程配置打包。页面业务代码为本项目编写。

| 上游 | 采用方式 |
|---|---|
| [AndroidX Material 3](https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/samples/src/main/java/androidx/compose/material3/samples/BottomSheetSamples.kt) | 实际使用 ModalBottomSheet、Surface、NavigationBar、FilterChip 和 AlertDialog。参考原生面板的显示、隐藏与销毁，悬浮入口使用 Compose 手势，不申请跨应用覆盖权限 |
| [Google Jetchat](https://github.com/android/compose-samples/tree/main/Jetchat/app/src/main/java/com/example/compose/jetchat/conversation) | 参考 Conversation.kt 与 UserInput.kt 的消息列表和输入区分离、回调式发送、键盘适配。按题隔离、发送预览、图片选择和参数限制自行实现 |
| [Now in Android](https://github.com/android/nowinandroid/blob/main/core/data/src/main/kotlin/com/google/samples/apps/nowinandroid/core/data/repository/OfflineFirstNewsRepository.kt) | 参考离线数据层独立于 UI 的组织方式。本项目使用 Android 原生只读 SQLiteDatabase 与独立进度存储，未引入其远程同步层 |
| [Kotlin 协程](https://github.com/Kotlin/kotlinx.coroutines) | 实际用于读取数据库、图片解码、取消过期请求和网络任务，界面由 ViewModel 驱动 |
| [OkHttp MockWebServer](https://github.com/square/okhttp/tree/master/mockwebserver) | 仅测试依赖。以临时测试证书运行本地 HTTPS，两轮模拟消息和下载跳转测试不会访问真实 AI 或发送学习资料 |

Jetchat、AndroidX 和 Now in Android 参考文件对应的 Git blob 标识分别为 333aa8ec97f3a34d7e6291472c5fad2238c4c7fc（Conversation）、7e52cdc0bccb643f93da68d0a72080bf0577b95b（UserInput）、d25310dd79efd714ccf2882e73da4b02274e901b（BottomSheetSamples）和 d33c904e5bc260c78dbbbd9439596e42904899f7（OfflineFirstNewsRepository）。主项目仓库与依赖采用 [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) 等上游许可，依赖的版权与许可随上游组件保留。学习计划插画为独立生成的透明素材，与私人数据分开管理。

题库不用网页抓取或 WebView 脚本执行。生产网络传输用系统 HttpsURLConnection，没有第三方模型 SDK、动态代码下载或分析 SDK。为便于复核，Gradle 校验文件锁定各依赖实际工件的 SHA-256，运行时坐标另用 [OSV](https://google.github.io/osv.dev/post-v1-querybatch/) 查询。哈希锁定能发现本次基线之后的文件变化，不能证明软件绝对没有漏洞。

## 1.3.0 的界面素材和参考项目

- 实际复用 [Lucide 官方图标](https://github.com/lucide-icons/lucide/tree/4efd7845f98665cbc764c055fa90f3ac526ffc90/icons) 的一组选定轮廓，转换为 Compose ImageVector。MIT 与 ISC 许可随包提供，见 [图标声明](../app/src/main/res/raw/lucide_license)。没有引入运行时下载器。
- 中文使用 [LXGW WenKai GB Screen 1.530](https://github.com/lxgw/LxgwWenKai-Screen/releases/tag/v1.530)，常规与加粗西文备用字体来自 [Google Fonts 的 Tinos](https://github.com/google/fonts/tree/main/ofl/tinos)。保留未改字形的原始 TTF 和 [文楷](../app/src/main/res/raw/wenkai_license)、[Tinos](../app/src/main/res/raw/tinos_license) 的 OFL 许可。Tinos 的设计字宽兼容 Times New Roman，详见 [字体说明](https://github.com/google/fonts/blob/main/ofl/tinos/DESCRIPTION.en_us.html)。
- 主导航与大屏分栏参考 [Now in Android](https://github.com/android/nowinandroid/blob/2982e63cb691ad49cd009aab43dc206fee6699c2/core/designsystem/src/main/kotlin/com/google/samples/apps/nowinandroid/core/designsystem/component/Navigation.kt)。周计划与统计的分栏排布参考 [JetLagged](https://github.com/android/compose-samples/tree/main/JetLagged)。答题进度和反馈体验对照了 [New Quiz](https://github.com/joaomanaia/newquiz)、[Quizzy](https://github.com/cnrture/Quizzy-Compose-Multi-Module) 和 [题匣](https://github.com/Tnmying/Quizcrate)。使用本项目的原生布局与交互。
- 课堂的已选项反馈和切换课节后丢弃旧回复的逻辑，依据 [OpenMAIC 的反馈筛选](https://github.com/THU-MAIC/OpenMAIC/blob/main/lib/server/pbl-v3/quiz-feedback.ts) 和 [课堂上下文检查](https://github.com/THU-MAIC/OpenMAIC/blob/main/lib/chat/quiz-results-for-store-state.ts) 改写为 Kotlin。[MIT 声明](../app/src/main/res/raw/openmaic_license) 随包提供。学习位置和授课顺序参考了 [DeepTutor 的学习日志](https://github.com/HKUDS/DeepTutor/blob/main/deeptutor/services/learning_journal/store.py) 与 [BloomTutor](https://github.com/Li-Evan/BloomTutor) 的学习流程。没有部署其他项目的服务。

## 1.3.1 的阅读标注

- 文字使用 [Compose AnnotatedString 与 SpanStyle](https://developer.android.com/develop/ui/compose/text/style-text) 排版。参考 [AnnotatedText 的前景色、背景色映射](https://github.com/Aghajari/AnnotatedText/blob/main/SpannedToAnnotatedString/src/main/java/com/aghajari/compose/text/SpanMapper.kt) 和[样式范围合并](https://github.com/Aghajari/AnnotatedText/blob/main/SpannedToAnnotatedString/src/main/java/com/aghajari/compose/text/ToAnnotatedString.kt)，将其范围处理方式用于本项目的颜色标注，另见 [Apache 2.0 许可](https://github.com/Aghajari/AnnotatedText/blob/main/LICENSE)。
- 阅读位置和视觉标记分离的组织参考 [Readium HighlightsManager](https://github.com/readium/kotlin-toolkit/blob/develop/demos/navigator/src/main/java/org/readium/demo/navigator/decorations/HighlightsManager.kt) 和 [Compose Rich Editor 关于高亮的说明](https://github.com/MohamedRejeb/Compose-Rich-Editor/blob/main/docs/highlights.md)。本机页图的色彩检测、字宽拟合、表格单元格定位和深色配色在本应用中实现，无需额外网络、编辑器或 WebView。
