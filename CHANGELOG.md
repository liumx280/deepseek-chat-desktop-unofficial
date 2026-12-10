# 更新记录

## 1.0.3

- 修复手机版启动白屏：ChatInput 引用了未导入的 IconMicOutline16，运行时抛 ReferenceError 导致整页空白。
- 设置弹窗里的「关于」页签在窄屏下改为自适应宽度，消除横向滚动条。
- 修复：点「拍照」实际打开相册（第二轮）。WebView 的 `isCaptureEnabled()` 在部分机型上并不可靠，改为页面拦截「拍照」按钮后通过 `addJavascriptInterface` 直接调原生相机，照片以 dataURL 回填给页面；原生侧新增 `FilesProvider`、`ClipData` 授权与 Android 11+ 的 `<queries>` 声明，去掉会误判的 `resolveActivity` 硬判断，并移除多余的 `CAMERA` 权限声明（声明了却没运行时授予，反而会让 `ACTION_IMAGE_CAPTURE` 抛 `SecurityException`）。
- 修复：点「拍照」实际打开相册。WebView 会忽略 `<input capture>`，现改为 `onShowFileChooser` 里检测 `isCaptureEnabled()` 后直接调起系统相机（`ACTION_IMAGE_CAPTURE` + 自带 `FilesProvider` 输出 `content://` 地址），相机不可用时才回落到文件选择器。
- 界面：手机版主界面对齐官方 App —— 鲸鱼标志缩小到 34px 并与问候语成组居中，问候语 17px/600，输入卡整体抬高，附件面板保持三卡片布局。

桌面版同步改进：

- 新增：麦克风等网页权限改为显式放行，只允许 `127.0.0.1` 页面的语音输入与剪贴板读取，其余权限一律拒绝。
- 新增：「设置 → 关于」里增加了「检查更新」，直接读取 GitHub 最新 Release 与当前版本比较，有新版本时给出下载链接。
- 改进：记住的窗口位置如果落在已经拔掉的显示器上，启动时自动回到本机屏幕居中显示。
- 版本：Windows 安装包与便携版同样升到 1.0.3。

手机版修复与界面调整：

- **修复：手机版语音输入没反应。** WebView 默认拒绝一切网页权限请求，现已实现 `WebChromeClient.onPermissionRequest`，并在授予 `RECORD_AUDIO` 运行时权限后放行麦克风；拒绝时给出提示。
- **修复：手机版附件按钮点不开。** 之前没有实现 `onShowFileChooser`，`<input type=file>` 在 WebView 里是死的。现已接管文件选择并支持多选、拍照、相册。
- 新增：输入框「+」改为底部面板（拍照 / 相册 / 文件），与 DeepSeek App 的手机版交互一致。
- 界面：移动端问候语改为「你好，让我们开始聊天吧」并加鲸鱼标志；输入框占位符改为「发消息或按住说话」；深度思考 / 智能搜索改成淡蓝色胶囊；顶栏右侧为停止朗读与开启新对话。
- 版本：`versionCode=3`，`versionName=1.0.3`。

## 1.0.2

- **修复：端口被占用时会静默换端口**，那等于又一次把浏览器存储搬到新源，数据照样读不到。现在固定 127.0.0.1:17890，被占用时先等 4 秒重试 3 次，仍然失败就明确弹窗告诉你是谁占着、怎么办，不再偷偷换端口。
- 新增：崩溃或页面加载失败时自动重新加载（最多两次），不再停在白屏。
- 新增：便携版使用自己目录下的 `DeepSeekChat-data`，不再和安装版抢 `%APPDATA%\DeepSeek Chat`。
- 新增：应用内「设置 → 关于」入口（版本号、Electron/Chromium 版本、数据目录、日志位置、项目主页），不再放浮动按钮。
- 改进：原生菜单栏默认收起（按 Alt 呼出），顶部不再出现「标题栏 + 菜单行 + 侧栏品牌」三层堆叠。
- 改进：页面标题与窗口标题统一为 DeepSeek，补上 favicon。
- 新增 **Android 版**（`DeepSeek-Chat-1.0.2-android.apk`）：WebView + 内置 `127.0.0.1` 静态服务，同一个前端、同一套主题，只申请 `INTERNET` 权限；「关于」同样收在「设置 → 关于」里。顺手修了 Windows 上 `aapt2` 把 assets 写成反斜杠条目导致的白屏问题，并开启 `UseWideViewPort`，手机上不再只显示页面左边一截。

## 1.0.1

- **修复：关闭后 API Key 与聊天记录丢失。** 内置静态服务原来用随机端口启动，端口一变浏览器就把它当成另一个站点，localStorage / IndexedDB 全部读不到。现在固定使用 127.0.0.1:17890（被占用时才顺延），数据可以稳定保留。
- 新增数据迁移开关（开发者用）：--dump-storage=<json> / --load-storage=<json>，可用于把旧端口下的 localStorage 搬到新源。

## 1.0.0

- 首个版本：把 chat-demo 打包装进 Electron，固定窗口、应用图标、DeepSeek 风格主题，附带 NSIS 安装包与便携版。