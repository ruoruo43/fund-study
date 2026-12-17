# 组件、参考项目与取舍

应用使用 Android 原生界面和 Kotlin，直接复用已整理的 SQLite 表与本地图片格式。下列仓库通过 GitHub 连接器核对，组件通过 Google Maven 或 Maven Central 引入。没有执行未知模板仓库的构建脚本，也没有把其他人的签名、API、后端或远程配置打包。页面业务代码为本项目编写。

| 上游 | 采用方式 |
|---|---|
| [AndroidX Material 3](https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/samples/src/main/java/androidx/compose/material3/samples/BottomSheetSamples.kt) | 实际使用 ModalBottomSheet、Surface、NavigationBar、FilterChip 和 AlertDialog。参考原生面板的显示、隐藏与销毁，悬浮入口使用 Compose 手势，不申请跨应用覆盖权限 |
| [Google Jetchat](https://github.com/android/compose-samples/tree/main/Jetchat/app/src/main/java/com/example/compose/jetchat/conversation) | 参考 Conversation.kt 与 UserInput.kt 的消息列表和输入区分离、回调式发送、键盘适配。按题隔离、发送预览、图片选择和参数限制自行实现 |
| [Now in Android](https://github.com/android/nowinandroid/blob/main/core/data/src/main/kotlin/com/google/samples/apps/nowinandroid/core/data/repository/OfflineFirstNewsRepository.kt) | 参考离线数据层独立于 UI 的组织方式。本项目使用 Android 原生只读 SQLiteDatabase 与独立进度存储，未引入其远程同步层 |
| [Kotlin 协程](https://github.com/Kotlin/kotlinx.coroutines) | 实际用于读取数据库、图片解码、取消过期请求和网络任务，界面由 ViewModel 驱动 |
| [OkHttp MockWebServer](https://github.com/square/okhttp/tree/master/mockwebserver) | 仅测试依赖。以临时测试证书运行本地 HTTPS，两轮模拟消息和下载跳转测试不会访问真实 AI 或发送学习资料 |

Jetchat、AndroidX 和 Now in Android 参考文件对应的 Git blob 标识分别为 333aa8ec97f3a34d7e6291472c5fad2238c4c7fc（Conversation）、7e52cdc0bccb643f93da68d0a72080bf0577b95b（UserInput）、d25310dd79efd714ccf2882e73da4b02274e901b（BottomSheetSamples）和 d33c904e5bc260c78dbbbd9439596e42904899f7（OfflineFirstNewsRepository）。主项目仓库与依赖采用 [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) 等上游许可，依赖的版权与许可随上游组件保留。灯塔与帆船主题插画与私人数据分开管理。

题库不用网页抓取或 WebView 脚本执行。生产网络传输用系统 HttpsURLConnection，没有第三方模型 SDK、动态代码下载或分析 SDK。为便于复核，Gradle 校验文件锁定各依赖实际工件的 SHA-256，运行时坐标另用 [OSV](https://google.github.io/osv.dev/post-v1-querybatch/) 查询。哈希锁定能发现本次基线之后的文件变化，不能证明软件绝对没有漏洞。
