# 构建与分发

## 公开程序包

不提供 privateLibraryDir 时，构建的 assets 来源为空。默认安装包须通过 tools/check_release.py 检查，不能含 study.bundle、独立数据库、测试凭据或资料图目录。

1. 设置 versionName 和 versionCode。标签格式为 v主.次.修订，版本码为主版本乘 10000 加次版本乘 100 加修订。内部升级验证专用参数 qaPrevious 不得用于发布。
2. 通过仅本机环境变量 FUND_KEYSTORE 和 FUND_SIGN_PASS 提供自己的签名配置，别名 fundstudy。密钥和口令必须留在仓库外。覆盖升级需要使用与原安装包相同的签名。
3. 完成单元测试、Lint、严格依赖校验、签名校验、恶意软件扫描及模拟器回归。运行 python tools/check_release.py APK文件路径 版本码。
4. GitHub 稳定发布使用 FundStudy.apk 作为唯一 APK 附件，大小不超过 64 MiB。不得把内置版、学习资料、测试截图、个人路径、用户记录或凭据放入 Git 或 Release。
5. 用未登录请求确认最新正式版和附件可读，复核 Git 标签、签名和下载摘要。

应用主动检查 [公开发布接口](https://docs.github.com/en/rest/releases/releases#get-the-latest-release)，不附带认证信息。下载 [Release asset](https://docs.github.com/en/rest/releases/assets#get-a-release-asset) 允许一次跳转到指定的 GitHub HTTPS 资源域名。若网络受限或受匿名访问频率限制，可改用浏览器下载后在应用内选择本地 APK 验证，或交给系统安装。更新操作需要用户确认，不会静默安装。

## 1.4.0 离线图解核验

- 正式渠道仍是 `app.lumos.fund`，版本 1.4.0 / 10400。核对实际 APK 的版本、证书 SHA-256、v2 验签和 4 字节对齐。先用正式上个版本做覆盖测试，再检查稳定渠道和下载摘要。未签名构建只用于本地检查，不能发布。
- 编译时带上 `-PexportAtlas` 可按[图解说明](ATLAS.md)复核公开数据、计算和界面。公开图解直接从源码生成，不需安装私人学习库。网页和 JSON 不应混入 APK 的 assets。
- `-PatlasPreview` 仅用于分离的离线测试应用，包名后缀 `.atlas`，无联网和更新权限，不能作为正式升级。用 `python tools/check_release.py 待检文件 10400 --atlas-preview` 核对测试变体，随后必须重新构建并核对正常变体。

### 升级兼容性

旧版若提示「软件包名或签名证书不同」，不要卸载原应用，也不要跳过身份检查。部分 Android 系统在解析 APK 时，仅请求现代签名字段不会触发证书采集，连原版安装包也会被旧程序误拒。先从本仓库正式 Release 核对文件名和 SHA-256，再用系统文件管理器打开同签名的 `FundStudy.apk` 覆盖更新。若 Android 自身拒绝更新，应停止安装并核实来源。

1.4.0 对归档解析同时请求两种证书读取标志，只使用 `SigningInfo.apkContentsSigners` 的完整当前证书集合做比对。拒绝缺失、不同或不完整的证书集合，且包名必须相同、版本码必须更高。手动选择文件和线上下载使用同一套身份核验；后者另外校验发布版本、大小和摘要。

## 仅供本地的内置版

资料包必须与应用支持的专用库表、版式及文件结构一致。不得使用未知来源、不可信或无权使用的资料。程序不提供商业题库下载器。

使用 Python 3.11 及以上，通过 tools/prepare_library.py 处理自己的离线归档。输入包、资料目录和签名密钥均应位于本仓库之外。

```sh
python tools/prepare_library.py /local/source.zip /local/embedded --sha256 "<独立核对过的归档摘要>"
./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease -PprivateLibraryDir=/local/embedded --dependency-verification strict
python tools/check_release.py /local/app-release.apk 10400 --embedded
```

生成目录只允许包含 study.bundle。构建脚本计算其摘要，仅在内置版中写入。运行时从签名 APK 流式写入本机临时目录，校验路径、文件数量、大小、完整性和数据库结构，通过后再整体切换。目录已准备好时直接复用，更新程序不会重置进度。资料内容不因内置而获得加密保护，持有内置 APK 的人可能提取其中的数据。内置版仅供本地持有，切勿与公开版混发。

## 覆盖安装回归

使用与待发布包同签名的真实旧版，在测试设备上留下答题、收藏、笔记、进度和未结束模拟。用纯程序包覆盖安装，分别核验两科、练习位置、答题卡和模拟状态。安装后切科并重启，验证历史统计没有因为迁移而重复累加。旧版仅保存最后一题的本轮选择，迁移不会补造其他题号的作答。

用全新设备离线安装专用内置版，检查首次解包、题目、配图和讲义颜色。另行在无资料的设备使用纯程序包时，必须进入离线图解，而不是只显示更新提示；检查切科、图解、顺序阅读、参数实验、自评、笔记、导入与导出。不得把验证截图、真实题目、个人信息或本地路径提交到仓库。

公开安装包还应核对字体文件的来源与摘要、资源许可、APK 内的编译提交标识以及历史兼容性。不得将调试专用应用、试验回复、真实课堂记录、未脱敏的核验文件或 API 设置上传至发行区。
