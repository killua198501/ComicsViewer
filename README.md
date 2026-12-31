# ComicsViewer · PICO MR 阅读空间

ComicsViewer（早期代号 InkFolio；Android 工程目录延续旧名，应用包名已改为 `com.killuazoldik.comicsviewer` 以便上架）是为 PICO Space OS / PICO Spatial SDK 构建的 MR 漫画与小说阅读器。书架、阅读页和设置都放在同一个可留驻的 MR 窗口里。

## 交付物

- 可安装测试包：[dist/ComicsViewer-1.0.2-test-signed.apk](dist/ComicsViewer-1.0.2-test-signed.apk)（Release 变体，使用本机 Android debug keystore 签名，仅用于测试 / 侧载，不是商店发布签名）。
- SHA-256：`680729E98C39EDCA221F8B25A4AD4E314BB32D8974390BABA59AAF21576663AC`（67,157,790 字节，1.0.2 自定义启动器图标修复版）。
- 完整 Android 工程：`InkFolio/`（应用标签及界面品牌为 **ComicsViewer**；namespace / applicationId 为 `com.killuazoldik.comicsviewer`，旧测试包 `com.inkfolio.reader` 与 `com.inkfolio.comicsviewer` 可并存且不迁移旧数据，compileSdk/targetSdk 35，minSdk 35，versionCode 3、versionName 1.0.2）。

## 已实现功能

| 需求 | 实现 |
| --- | --- |
| 小说格式 | 内置按位图式书页阅读 PDF；文本重排阅读 TXT（UTF-8 / UTF-16 / GB18030 自动识别）、EPUB、DOCX、HTML、Markdown、FB2、RTF。EPUB 读取标题、作者与章节；DOCX 读取标题与正文。PDF 字体/纸色重排不适用于固定版式页面。 |
| 漫画格式 | 图片文件夹、单张 JPG/PNG/WebP/BMP/GIF/HEIC/AVIF、CBZ/ZIP、PDF。递归扫描并按带数字的自然顺序排列（1、2、10）；每页按比例适配画布、居中显示，不拉伸变形。单幅横图（跨页封面、扫描跨页图或末尾单页）在双页模式下独占整个阅读区域，不配一张空白页；单页模式下图片居中占满可用页面，周围保留中性留白。 |
| 漫画上下分页 | 高纵横比**图片**页面（高度达到宽度约 1.45 倍）自动拆为上半页/下半页，在 RTL 漫画模式下作为**连续单页**翻动；可在设置关闭智能分屏。**PDF 漫画保持原页，不再把竖长 PDF 页切成上下两页**；PDF 分页仍按每页一个画面计算。 |
| 纸张和字体 | 独立阅读设置栏：5 种纸张色、5 种墨色、4 个字体（霞鹜文楷、思源宋体、思源黑体、系统字体）、字号、行距、翻页动画时长与开关、自动翻页、自动翻页秒数、智能分屏、漫画从右向左、页面阅读方向。更改即时生效并持久化。字体资源内嵌，离线可用。 |
| 自动翻页 | 顶栏单独“自动翻页”开关，按设置秒数翻动；到末尾自动暂停并提示。 |
| 书架与导入 | 深色圆角书架卡片；搜索、分类筛选、删除、继续阅读进度。**在“偏好设置 → 漫画路径 / 小说路径”各选择一次文件夹即可自动递归读取所有子文件夹**：漫画支持 PDF / CBZ / ZIP / 单图 / 图片文件夹，小说支持 TXT / MD / HTML / EPUB / DOCX / FB2 / RTF / PDF；书名保留原文件名（含扩展名），多图文件夹漫画以文件夹名作书名（单图文件夹保留图片文件名）；应用启动时自动重扫，新增或移除文件可在设置里点“重新扫描”同步（也可“清除”路径）。PDF、漫画图片、CBZ 与文件夹漫画卡片显示真实首图缩略图，纯文字书使用带书名的排版封面。**右上角已取消“导入书册”按钮和导入弹窗**，路径设置即自动读取。首次选择路径会申请“所有文件访问权限”；若尚未授权，授权返回后会自动继续打开文件夹选择器（无需手动输入路径）。列表只显示可读格式并自然排序，原文件不被复制或改动。 |
| 外观与交互 | 统一使用普通圆角阅读框：深色半透明书窗外框、独立圆角纸页 / 图片框、圆角半透明顶栏、设置与底部工具条。**不再区分“书本造型 / 简洁界面”两种皮肤，也没有硬壳书皮、中缝、书脊、装饰性装订线或纸面渐变**。在“偏好设置 → 页面显示”或阅读页右上角设置浮层顶部的“页面显示”选择 **单页显示 / 双页显示**：单页显示用一块宽纸页；双页显示并排两页（中间保留窄间距），任意页面都按同一比例规则适配。切换时即时重排并保持当前阅读位置。阅读区域左右各 40% 都是翻页热区（含纸外到阅读框边缘的深色留白）：点左侧返回上一页 / 展开面，点右侧进入下一页 / 展开面；中心 20% 开关阅读栏。点击页面不会进入图片模式，也不会触发放大；放大缩小只通过双指捏合或底部工具条，放大后拖动平移。仍支持左右轻扫、键盘方向键、底部按钮和自动翻页；底部工具栏不遮住页脚。 |
| MR 窗口 | 主界面是 Spatial `WindowContainer`，书架、阅读页和设置都在同一个可留驻的 MR 窗口中完成。原有的独立 Stage 高斯 / 投射功能已移除。 |

> **投射功能已移除**：经确认 PICO 当前没有公开的 2D 图片 → 高斯泼溅或 2D → 3D 模型转换 API，本版本删除了独立高斯 Stage、手动 / 自动投射、PICO 2D→3D 交接和全部相关入口与设置，阅读器专注本地阅读。

## 已验证（Windows 11 + PICO Space OS 模拟器 `swan_x86_64`）

- **上架启动器图标修复（2026-12-31，VibeLab 审核拒绝）**：VibeLab 审核提示“应用安装后使用默认图标”。原因是模板自带的 `mipmap/ic_spatial_launcher.png`、`drawable/ic_launcher_foreground.png` 以及 `icon_3d_layer_*` / `icon_3d_sdf_*` 仍然全是 PICO 默认图标。已使用自定义琥珀书本图标（`dist/vibelab/icon-1024.png`）运行 `pico-cli project icon create --dir ... --target-module :app --type split --image ...` 重新生成 Spatial 图标层与 SDF，并移除默认 adaptive icon 模板残留。`aapt dump badging` 确认 package 为 `com.killuazoldik.comicsviewer`、versionCode `3`、versionName `1.0.2`、application-label `ComicsViewer`；从 APK 提取启动器图标 `res/n0.png` 确认是琥珀色书本图标；`apksigner verify` 通过（APK Signature Scheme v3）。模拟器安装启动正常，书架显示 `1 本小说 · 1 本漫画`；成品 67,157,790 字节，SHA-256 `680729E98C39EDCA221F8B25A4AD4E314BB32D8974390BABA59AAF21576663AC`，离线构建日志 `docs/build-icon-fix.log`。
- **漫画/小说路径自动扫描、缩略图与重命名后权限修复（2026-12-30 真机）**：签名包 SHA-256 `41CEA8EAA8F821C23F5D034152DCDA7BA6FB0AC91127BDA5E3B58252062A5D6F`（68,124,726 字节，离线构建日志 `docs/build-paths-root.log`），安装到 `PB3210MGL8210089B` 的 `com.inkfolio.comicsviewer`（当时包名，后被商店校验占用而再次改名）并启动成功。重命名后新包没有旧包的“所有文件访问权限”，且旧版选择器在未授权时只返回错误、不发起授权，因此表现为无法读取文件夹内容；现已改为选路径时检查权限、未授权先引导授权并在返回后自动重开选择器。设置页同时提供“漫画路径”和“小说路径”，真机分别设为 `/storage/emulated/0/ComicTest` 与 `/storage/emulated/0/NovelTest` 后自动扫描成功：书架侧栏显示 `4 本小说 · 3 本漫画`，语义树列出 `星海传说.txt`、`短篇漫画.pdf`、`深层测试.txt`（嵌套子目录）、`第一话.png`、文件夹漫画 `嵌套`（含 2 张图片）及 2 本默认示范书，书名/文件夹名与扩展名原样保留；加入第三张图后点“重新扫描”自动把该文件夹合并为文件夹漫画 `嵌套`。截图 `docs/screenshots/paths-roots-library.png` 显示新包前景窗口右上角只有搜索与刷新、没有“导入书册”，PDF / PNG / 文件夹漫画均显示首图缩略图，纯文字书显示带书名封面；`docs/screenshots/paths-roots-novel.png` 为小说路径扫描后的书架。打开 `星海传说.txt` 进入阅读页（`书页 1–2 / 2`），`logcat` 无 FATAL / AndroidRuntime 异常。说明：该截图背景中仍能看到旧版残留窗口的“导入书册”按钮，新包前景窗口已无该按钮；头显截图需先用 `pico-cli app-function view recenter` 重置视角。
- **上架包名第二次修改（2026-12-30，VibeLab 打包校验）**：VibeLab 自动化审核打包任务 54673 提示 `作品包名已被占用,请修改源码后重新提交`，确认 `com.inkfolio.comicsviewer` 已被商店占用。现将 namespace / applicationId 与全部源码包、目录、测试、README 改为 `com.killuazoldik.comicsviewer`，versionCode 2、versionName 1.0.1。`aapt dump badging` 确认 package 为 `com.killuazoldik.comicsviewer`、versionCode `2`、versionName `1.0.1`、application-label `ComicsViewer`；`apksigner verify` 通过（APK Signature Scheme v3），成品 68,124,726 字节，SHA-256 `88FBF01C86186A080B76CB46C61D2B7A0687EE8459A4FD453BB9366BE219C5A0`。已在模拟器 `emulator-5554` 安装启动并完成语义验证：默认书架显示 `1 本小说 · 1 本漫画`，打开《银河慢车》进入阅读页 `书页 1–2 / 13`，crash buffer 无异常记录。离线构建日志见 `docs/build-package-rename-v2.log`。
- **ComicsViewer 改名验证**：最终 Release 测试签名 APK 的 `application-label` 为 `ComicsViewer`；书架顶栏和设置“关于”使用新品牌，书脊布局正常。最终包已安装并实际冷启动进入《银河慢车》《墨海拾光》默认书架（`comicsviewer-library-brand.png`）。应用名改在 `strings.xml`、书架、设置、存储权限提示、示范作者、相册导出文件名与目录；历史记录：当时内部类名 / 包名未改以兼容旧数据，当前上架版已整体改名为 `com.killuazoldik.comicsviewer`。
- **上架包名改名验证**：`aapt dump badging` 确认当时 APK 的 package 为 `com.inkfolio.comicsviewer`、versionName `1.0`、应用标签 `ComicsViewer`；`apksigner verify` 通过（APK Signature Scheme v3），包大小 68,157,494 字节。真机 PB3210MGL8210089B 安装并启动成功，`dumpsys activity` 显示 `com.inkfolio.comicsviewer/.platform.LaunchActivity` 前台运行，语义查询已渲染默认书架《银河慢车》《墨海拾光》（视觉截图受头显取景限制未纳入）。离线构建日志见 `docs/build-rename-store.log`。
- 此前的 Release 冒烟验证已覆盖打开小说、双页显示和“投射本页”到高斯 Stage（`docs/screenshots/release-reading-projection.png`，为改名前的历史截图）。
- 内置小说：真实双页排版、书页翻动（1–2 → 3–4）、设置栏打开、纸色从宣纸切到青笺、字体切到霞鹜文楷、即时重排可见。
- 内置漫画：封面/内页双页展开；从顶栏开启自动翻页后，8 秒间隔由第 1 页自动进到最后一页并显示“下一页见 / 此页留白”。
- **统一后的页面显示（最终 Release）**：`aapt dump badging` 确认应用标签为 `ComicsViewer`，成品 68,206,646 字节；干净数据冷启动见 `final-unified-launch.png`。全局“偏好设置”的“页面显示”只有“单页显示 / 双页显示”两项（`unified-prefs.png`），阅读页浮层也同步改为同一组选项（`unified-overlay-double.png`）。同一套中性圆角外框在双页模式显示两张独立圆角纸页，无书皮、书脊、中缝或纸面渐变（`unified-novel-double.png`）；切到单页模式显示一块宽的居中纸页，页签 `书页 1 / 10`（`unified-novel-single.png`），再切回双页为 `书页 1–2 / 13`（`unified-novel-double-return.png`），返回位置一致、无跳页。旧的 `style-selector-*.png`、`style-fix-*.png`、`auto-final-*.png`、`auto-depth-final-*.png` 是重构前的历史验收记录，其中的“书本造型 / 简洁界面”UI 已被当前版本取代；字体纸张设置及其回归记录仍适用，自动投射 / 自动送交记录属于已移除功能的历史验收，当前版本重新安装和启动正常。
- **版式算法单元测试**：`ReaderLayoutTest` 10 项通过、0 项失败（`docs/unit-display-fix-direct.log`）：验证 contain 适配、确定性、非法尺寸、双页奇偶配对、横图独占双页、长条拆页单列与单页模式全部单列。`gradle testDebugUnitTest` 在本机中文工作目录触发测试 worker 的类路径问题，因此用直接 `JUnitCore` 运行同一个编译后的测试类；这不影响 Release 构建与安装。

> 以下自动投射、高斯与 PICO 2D→3D 条目均为已移除投射功能的历史验收记录，不代表当前版本功能。

- **自动投射高斯（Release）**：在简洁界面《银河慢车》第 1 页打开顶栏“自动投射”，底部按钮变琥珀色，混合现实 Stage 无需再按“投射本页”就出现“书页映场”及第 1 页缩略图和原生高斯“墨漪”。随后仅点右侧翻页到第 2 页，阅读窗口显示“第一章 雾里的站台 / 书页 2 / 10”，Stage 的标题/缩略图也在无需任何投射点击的情况下同步换成第 2 页（`auto-final-page1.png` 对比 `auto-final-page2.png`）。切到简洁界面后，高斯点和平面书页可同时留在房间。
- **自动持久化**：选择简洁界面、开启自动投射并翻到第 2 页后，对 Release 进程执行 `am force-stop` 再冷启动，打开该书仍是简洁文字框、第 2 页、自动投射为开启状态，Stage 自动重新出现该页缩略图（`auto-final-persisted.png`）。设置、进度与书籍数据在进入系统查看器前使用同步提交，避免切到外部窗口时丢偏好。
- **自动逐页送 PICO 2D→3D（Release）**：在阅读页设置浮层同时打开“自动投射每一页”和“同时自动送 PICO 2D→3D”（`auto-depth-final-return.png`）。打开此模式时当前第 2 页自动导出并进入 PICO 查看器（`auto-depth-final-first.png`，对应 `Pictures/ComicsViewer` 新 PNG）；返回后只翻到下一页，PICO 查看器自动弹出第 3 页内容、Stage 也同步更新为第 3 页，期间没有再点投射或 PICO 2D→3D 按钮（`auto-depth-final-next.png`，目录新增 134,508 字节 PNG）。这验证的是**逐页自动导出 + 交接**；模拟器没有公开 API/证据证明查看器已在该步完成真正的深度立体转换，也没有自动回导转换结果。
- **漫画页的高斯测试（最终 ComicsViewer Release）**：用应用内可视化 PICO 文件浏览器原位导入所传横版漫画图 `GZ01-000.jpg`，重启后仍在书架；打开该漫画并点“投射本页”，独立混合现实 Stage 实际显示“书页映场 / GZ01-000 · 第 1 页”、该漫画页缩略图以及“墨漪”原生高斯点云，同时平面阅读窗口仍显示同一漫画页。放大读数从 52% 变为 63%；模拟器截图中高斯点云本体大小变化不明显，真机上缩放视觉效果需复核。证据：`comicsviewer-picker-testfiles.png`、`comicsviewer-user-comic.png`、`comicsviewer-manga-gaussian.png`、`comicsviewer-manga-gaussian-panel-2x.png`、`comicsviewer-fresh-gaussian-zoom.png`、`comicsviewer-stage-after-viewer.png`。这里验证的是**将当前漫画页带入高斯映场并显示原生高斯示例**，不是把任意漫画页自动生成专属高斯模型。
- PICO 查看器交接：在最终 ComicsViewer Release 中，对所传漫画页点击 Stage 的“PICO 2D→3D”，`com.picoxr.viewer` 的 ImageActivity 实际打开导出的 PNG，标题为 `ComicsViewer_1798523416975.png`；MediaStore 中已出现 `Pictures/ComicsViewer/ComicsViewer_*.png`，Stage 继续保留在阅读窗口上方（`comicsviewer-manga-to-pico-depth.png`、`comicsviewer-stage-after-viewer.png`）。在模拟器查看器内没有完成由系统生成 3D 结果的闭环。
- 格式测试程序和真实共享存储样本：TXT/GB18030、EPUB、DOCX、RTF、PDF、长条 PNG、CBZ、图片文件夹均通过。长条 PNG 拆分后两半画布正确；PDF 作为小说保留整页（2 个书页），作为漫画可拆为上下页并可逐页翻动；CBZ 的 4 张图正常双页配对。最终 Debug 回归检查为 **30 项通过、0 项失败**（见 `docs/harness-style-anchor.log`；较上次新增 4 项重排字符锚点断言：两种页宽页数不同、非空白字符总数守恒、锚点定位及往返一致）。
- 可视化 PICO 存储选择：在模拟器共享存储放入提供的 `判处勇者刑/1.txt` 和测试 JPG。用控制器射线在应用内依次进入 `/Download/判处勇者刑` 和 `/Pictures/InkFolioTest`，点选文件后分别加入 `判处勇者刑 · 1` 与 `GZ01-000`，没有手动键入路径；原文件保持原位并可重启后继续读取。实拍见 `picker-novel-root.png`、`picker-novel-download.png`、`picker-comic-testfiles.png`、`picker-image-added.png`。
- 所传 TXT（400,688 字节，UTF-8）真实加载为 **755 个书页 / 378 个展开面**，保留章节与中文标点。点按书页纸面以及纸外深色书框留白均能翻页：点右侧 `书页 9–10 → 11–12`，点左侧 `书页 9–10 → 7–8`，点右留白 `7–8 → 9–10`，点左留白 `9–10 → 7–8`（`touch-before.png`、`touch-right-next.png`、`touch-left-prev.png`、`touch-right-margin.png`、`touch-left-margin.png`）。控制器模拟尚未覆盖手指触摸、多点捏合或真机手势。
- 所传 JPG（5457×2856，2,186,110 字节）原位导入后选择“漫画”打开成功；单幅横图使用完整跨页宽度显示，图像自适应留白，没有拉伸变形（`reader-user-image-fullspread.png`）。
  - 最终改名版 Release 完成覆盖安装且保留原有藏书状态；重新验证了“导入书册 → 选择漫画 → `/Pictures/InkFolioTest/GZ01-000.jpg`”可视化导入（`comicsviewer-import-dialog.png`、`comicsviewer-picker-pictures.png`、`comicsviewer-picker-testfiles.png`、`comicsviewer-jpg-added.png`）。所传 TXT 的 755 页与触摸翻页实拍来自改名前的 Debug 运行，相关代码未改动。
- 更多模拟器实拍见 `docs/screenshots/`：`reader-epub-clean.png`、`reader-docx.png`、`reader-pdf-comic-single.png`、`reader-pdf-comic-bottom.png`、`reader-pdf-novel-full.png`、`reader-cbz-spread.png`、`projection-refined-novel.png`、`reader-settings-live-green.png`、`release-fresh-launch.png`、`comicsviewer-fresh-gaussian-zoom.png` 等。

### 真机记录与待确认

- **2026-12-29 漫画路径自动扫描版真机实测**（头显 `PB3210MGL8210089B`，签名包 SHA-256 `596E7973B50D9EBA5416213085451D4AD2E2E8CABDD3FE0FCE92A93EAA9EF11D`）：在设置页点“选择路径”，经应用内选择器进入 `/sdcard/comic/墨鱼测试` 并点“设为漫画路径”，扫描完成自动回到设置页，书架顶部显示“1 本小说 · 6 本漫画”（含 2 本默认示范书）。自动发现的书名保留原名：`原样合集.cbz`、`第1话 原样.pdf`、`第2话 原样.pdf`、`唯一页.png`、文件夹 `画集 第一卷`，覆盖 PDF / CBZ / PNG 子文件夹 / 嵌套文件夹 / 单张长图 / 空目录。打开 `第1话 原样.pdf`（每页 500×1500 的竖长 PDF）显示 `画面 1–2 / 2`，确认 PDF 不再被拆成上下页。向测试目录推入 `新增 画页.png` 后强停并冷启动，书架自动重扫新增 `新增 画页.png`；删除该文件后再次冷启动，该书自动从书架移除。改动前在同一头显上已确认 PDF 书架卡片能显示真实页面缩略图（`build/screen4.png`）；本轮因头显前摄像头被遮挡，未能重新截取带缩略图的书架实拍，自动缩略图逻辑通过代码路径与既有 PDF 实拍核验。设备上临时目录 `/sdcard/comic/墨鱼测试` 为用户验收保留。
- **2026-12-29 无投射修复版真机实测**（头显 `PB3210MGL8210089B`，签名包 SHA-256 `C710A58935D901A9E723E660D70391CE195616DCA3A2EFE8034752DB19493FCE`）：覆盖安装成功并启动到前台，PID 29235；打开漫画《文件夹漫画》阅读页正常，顶栏仅显示“自动翻页”，无“自动投射 / 投射本页”等投射入口。连续快速点击下一页按钮 8 次，页码由 `画面 3 / 36` 到 `画面 11 / 36`（含一次上一页返回），全程无崩溃，`logcat -b crash` 无 inkfolio / FATAL / recycled 记录。此前真机出现的 `Canvas: trying to use a recycled bitmap` 闪退已由移除位图手动 recycle 根因修复。
- 尚未在佩戴头显状态下用真实手指验证左右 40% 点按翻页和双指捏合 / 拖动（已通过按钮翻页和语义控件确认阅读与翻页正常）；未声明实测平均 FPS。
- EPUB/HTML/Markdown 为文字优先重排，不执行脚本、不还原原书复杂 CSS/插图布局；DOCX 支持段落和基础标题，不含表格、批注、复杂绘图；加密/DRM 文档不在支持范围。

## 构建与安装

本次构建使用 PICO 随附 JDK 21 与本地 Gradle 8.13：

```powershell
$env:JAVA_HOME='E:\soft\PICO-Dev\.pico\primer-cli\jdk\jdk-21.0.13.1+2'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
& 'F:\白饭肥鱼工作区\.tools\gradle-8.13\bin\gradle.bat' -p 'F:\白饭肥鱼工作区\InkFolio' assembleDebug --offline
pico-cli app install 'F:\白饭肥鱼工作区\InkFolio\app\build\outputs\apk\debug\app-debug.apk' --device emulator-5554
```

Release 的 Kotlin/资源/Dex 编译通过，但本机离线 Gradle 缓存缺少 lint-gradle 31.13.2，所以产物构建时跳过了 `lintVital*` 任务：

```powershell
gradle.bat -p F:\白饭肥鱼工作区\InkFolio assembleRelease `
  -x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease --offline
```

生成的无签名 Release APK 位于 `app/build/outputs/apk/release/app-release-unsigned.apk`；交付包是用 Android SDK build-tools 的 apksigner 和本机 debug keystore 做的测试签名。正式上架前请替换发布签名并重新签名。Debug 变体额外包含验证工具 Activity，Release 不包含。本次上架包名修改版（`com.killuazoldik.comicsviewer`，1.0.1）离线构建日志见 `docs/build-package-rename-v2.log`；更早的上架包名改名版日志为 `docs/build-rename-store.log`，漫画路径自动扫描版离线构建日志为 `docs/build-comic-root-debug.log`、`docs/build-comic-root-release.log`，版式单测日志为 `docs/unit-comic-root-direct.log`（10 项通过）；更早的无投射版构建日志为 `docs/build-no-projection-release.log`，再早的版式单测与构建日志见 `docs/build-display-fix.log`、`docs/unit-display-fix-direct.log`。

## 直接读取 PICO 存储（可视化选择，无路径输入框）

1. 书架右上角点“导入书册”。
2. 右侧“直接读取 PICO 存储”区域中点“选择小说”或“选择漫画”。
3. 第一次使用会打开系统“所有文件访问权限”设置页；允许后回到 ComicsViewer，再次点击即可。应用内的 **选择 PICO 存储位置** 浏览器会列出共享存储根目录，只显示文件夹和当前模式支持的文件。
4. 点文件夹逐级进入（例如 `/Download/判处勇者刑` 或 `/Pictures/InkFolioTest`），然后点某个文件只导入该书；或者进入文件夹后点右下角“读取当前文件夹”整册原位读取（文件夹可包含数字卷名、多个图片、PDF 或 CBZ 等）。
5. 原位读取不复制文件，只保存路径与元数据，原文件留在 PICO 共享存储中。左侧“导入文件 / 选择文件夹”仍走系统 SAF，会把所选内容复制到应用私有存储，以便后续重启仍可读取。旧的文本路径输入框和“按小说导入 / 按漫画导入”按钮已移除。

对应的 Manifest 权限为 `MANAGE_EXTERNAL_STORAGE`，仅因用户明确选择本地文件 / 文件夹的原位阅读需求而申请；如果不需要直接浏览共享存储，可不授予并只用左侧系统选择器复制导入。

## 大面积点按翻页

- 单页显示、双页显示、漫画、重排小说和 PDF：阅读窗口内左侧 40% 点击返回上一页 / 展开面，右侧 40% 点击进入下一页 / 展开面；包含纸页两侧的深色留白，不必精确点中底部小箭头。点击不会进入图片模式或放大。单页模式每次只推进一个逻辑页；双页模式一次显示两张视觉页，遇到独占的宽图则单独一屏。
- 滑到开头 / 末尾时点按只提示，不越界；自动翻页或翻页动画进行中会忽略额外点按，避免连翻。无论是否放大，左右 40% 始终翻页；中心 20% 开关阅读栏。双指捏合缩放（1×–4×）或底部工具条按钮缩放，放大后拖动平移，Fit 按钮恢复适配大小；已移除双击缩放。

## 投射功能已移除

原版本的高斯/投射功能依赖 HUD 页面的“书页映场”（独立混合现实 Stage），只能显示内置高斯示例，无法把漫画页转换成高斯泼溅或 3D 模型；PICO 也没有公开的 2D 图片 → 高斯 / 3D 转换 API。为避免误导，本版本已删除：高斯 Stage、`GaussianGalleryStage.kt`、`PicoDepthBridge.kt`、`ProjectionRequest` / `ProjectionStore`、阅读页“自动投射 / 投射本页”按钮、阅读与偏好设置中的投射选项，以及导出 PNG 到系统查看器 / 相册的交接流程。独立的投射 Stage 窗口也不再出现。

关于名称与历史截图：`docs/screenshots/` 中较早的 `inkfolio-*`、`reader-*`、`comicsviewer-*`、`style-*`、`auto-final-*` 截图保留了各次迭代的历史命名与布局；最终安装包和界面品牌为 **ComicsViewer**。统一页面显示后的当前验收以 `unified-*.png`、`final-unified-launch.png` 及真机测试记录为准。

## 调试验证

Debug 变体有 `ReaderHarnessActivity`，仅用于离线回归，Release 不包含：

```powershell
adb shell am start -n com.killuazoldik.comicsviewer/com.killuazoldik.comicsviewer.debug.ReaderHarnessActivity --ez seed_samples true
adb logcat -d -s InkFolioHarness:I
```

样本位于 `F:\白饭肥鱼工作区\InkFolio\tools\reading-samples\`（文字/PDF/图片/CBZ 源文件），漫画文件夹样本在 `F:\白饭肥鱼工作区\InkFolio\tools\folder-sample\`；生成脚本在 `F:\白饭肥鱼工作区\InkFolio\tools\`。Harness 可把样本导入 UI 状态用于截图；测试用 `MANAGE_EXTERNAL_STORAGE` 通过 `adb shell appops set com.killuazoldik.comicsviewer MANAGE_EXTERNAL_STORAGE allow` 授权。普通安装无需运行 Harness。

## 真机移植测试包备份

已以只读方式备份头显上前三个移植测试应用及其 OBB，按应用名称放在三个独立目录：`F:\ArizonaSunshine2`、`F:\Little Nightmares VR · 移植测试`、`F:\Battlemarked`。每个目录包含自己的 `base.apk`、`Android\obb\<包名>\`、`base.apk.sha256` 与 `备份信息.txt`。完整清单、大小、SHA-256 和校验结果见 [头显移植包备份报告](docs/headset-backup-report.md)。

## 目录

- `app/src/main/java/com/killuazoldik/comicsviewer/data/`：书架状态、解析器、分页、漫画会话与设置。
- `app/src/main/java/com/killuazoldik/comicsviewer/ui/`：Spatial 主界面、书架、小说双页、阅读设置、漫画画布。
- `app/src/main/assets/`：内嵌字体与示范画集。
- `docs/`：设计、构建日志、最终回归日志、模拟器实拍与样本。
- `tools/`：示范素材与测试样本生成脚本。
