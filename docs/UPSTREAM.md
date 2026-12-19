# 组件、参考项目与取舍

应用使用 Android 原生界面和 Kotlin，直接复用已整理的 SQLite 表与本地图片格式。下列仓库通过 GitHub 连接器核对，组件通过 Google Maven 或 Maven Central 引入。没有执行未知模板仓库的构建脚本，也没有把其他人的签名、API、后端或远程配置打包。页面业务代码为本项目编写。

| 上游 | 采用方式 |
|---|---|
| [AndroidX Material 3](https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/samples/src/main/java/androidx/compose/material3/samples/BottomSheetSamples.kt) | 实际使用 ModalBottomSheet、Surface、NavigationRail 和 AlertDialog。参考原生面板的显示、隐藏与销毁 |
| [Now in Android](https://github.com/android/nowinandroid/blob/main/core/data/src/main/kotlin/com/google/samples/apps/nowinandroid/core/data/repository/OfflineFirstNewsRepository.kt) | 参考离线数据层独立于 UI 的组织方式。本项目使用 Android 原生只读 SQLiteDatabase 与独立进度存储，未引入其远程同步层 |
| [Kotlin 协程](https://github.com/Kotlin/kotlinx.coroutines) | 实际用于读取数据库、图片解码、取消过期请求和网络任务，界面由 ViewModel 驱动 |
| [OkHttp MockWebServer](https://github.com/square/okhttp/tree/master/mockwebserver) | 仅测试依赖。以临时测试证书运行本地 HTTPS，更新检查和下载跳转测试只访问本机服务 |

主项目仓库与依赖采用 [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) 等上游许可，依赖的版权与许可随上游组件保留。初始化插画为独立生成的透明素材，与私人数据分开管理。

题库不用网页抓取或 WebView 脚本执行。生产网络传输用系统 HttpsURLConnection，没有第三方模型 SDK、动态代码下载或分析 SDK。为便于复核，Gradle 校验文件锁定各依赖实际工件的 SHA-256，运行时坐标另用 [OSV](https://google.github.io/osv.dev/post-v1-querybatch/) 查询。哈希锁定能发现本次基线之后的文件变化，不能证明软件绝对没有漏洞。

## 1.3.0 的界面素材和参考项目

- 实际复用 [Lucide 官方图标](https://github.com/lucide-icons/lucide/tree/4efd7845f98665cbc764c055fa90f3ac526ffc90/icons) 的一组选定轮廓，转换为 Compose ImageVector。MIT 与 ISC 许可随包提供，见 [图标声明](../app/src/main/res/raw/lucide_license)。没有引入运行时下载器。
- 中文使用 [LXGW WenKai GB Screen 1.530](https://github.com/lxgw/LxgwWenKai-Screen/releases/tag/v1.530)，常规与加粗西文备用字体来自 [Google Fonts 的 Tinos](https://github.com/google/fonts/tree/main/ofl/tinos)。保留未改字形的原始 TTF 和 [文楷](../app/src/main/res/raw/wenkai_license)、[Tinos](../app/src/main/res/raw/tinos_license) 的 OFL 许可。Tinos 的设计字宽兼容 Times New Roman，详见 [字体说明](https://github.com/google/fonts/blob/main/ofl/tinos/DESCRIPTION.en_us.html)。
- 主导航与大屏分栏参考 [Now in Android](https://github.com/android/nowinandroid/blob/2982e63cb691ad49cd009aab43dc206fee6699c2/core/designsystem/src/main/kotlin/com/google/samples/apps/nowinandroid/core/designsystem/component/Navigation.kt)。答题进度和反馈体验对照了 [New Quiz](https://github.com/joaomanaia/newquiz)、[Quizzy](https://github.com/cnrture/Quizzy-Compose-Multi-Module) 和 [题匣](https://github.com/Tnmying/Quizcrate)。使用本项目的原生布局与交互。

## 1.3.1 的阅读标注

- 文字使用 [Compose AnnotatedString 与 SpanStyle](https://developer.android.com/develop/ui/compose/text/style-text) 排版。参考 [AnnotatedText 的前景色、背景色映射](https://github.com/Aghajari/AnnotatedText/blob/main/SpannedToAnnotatedString/src/main/java/com/aghajari/compose/text/SpanMapper.kt) 和[样式范围合并](https://github.com/Aghajari/AnnotatedText/blob/main/SpannedToAnnotatedString/src/main/java/com/aghajari/compose/text/ToAnnotatedString.kt)，将其范围处理方式用于本项目的颜色标注，另见 [Apache 2.0 许可](https://github.com/Aghajari/AnnotatedText/blob/main/LICENSE)。
- 阅读位置和视觉标记分离的组织参考 [Readium HighlightsManager](https://github.com/readium/kotlin-toolkit/blob/develop/demos/navigator/src/main/java/org/readium/demo/navigator/decorations/HighlightsManager.kt) 和 [Compose Rich Editor 关于高亮的说明](https://github.com/MohamedRejeb/Compose-Rich-Editor/blob/main/docs/highlights.md)。本机页图的色彩检测、字宽拟合、表格单元格定位和深色配色在本应用中实现，无需额外网络、编辑器或 WebView。

## 1.6.0 的界面与插画

界面沿用 Jetpack Compose、Material 3、原图标和学习字体。日间海岛、夜景灯塔和书页小岛是本项目使用 OpenAI ImageGen 生成的原创插画。插画不含学习资料，以本地资源随程序提供，无需联网下载。

| 资源 | 用途 | 像素尺寸 |
| --- | --- | --- |
| island_day.jpg | 浅色模式的每日一练 | 1440 × 576 |
| island_night.jpg | 深色模式的每日一练 | 1440 × 576 |
| island_book.png | 续读、设置与首次启动 | 540 × 360 |

界面中的日期、科目、标题、进度和操作按钮由原生控件呈现，均未写入插画。题干、选项、解析和讲义使用独立的文字与表格布局。
