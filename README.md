# 🎵 Music Pro v2.4.0 — 液态玻璃离线无损 & 网易云直连音乐播放器

![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Mochi%20%2B%20Liquid%20Glass-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Jetpack%20Media3-ExoPlayer%201.4-007ACC?style=flat-square)
![Room](https://img.shields.io/badge/Room-2.7.1-FF6F00?style=flat-square)

**Music Pro** 是一款轻量、注重 120Hz 高刷手感与光学液态玻璃视觉体验的 Android 音乐播放器，基于 **Kotlin 2.3 + Jetpack Compose + MVVM + Room + Media3 + Kyant Backdrop (`drawBackdrop`) + Mochi Compose + 原生 AGSL + OkHttp** 构建，支持本地无损音频播放（FLAC / WAV / MP3 / M4A / OGG / AAC）以及**零后端网易云音乐官方直连登录、全曲库发现/搜索/评论/同步歌词与 8 档音质切换**。

---

## 🏗️ 架构设计（MVVM + 单向数据流）

```text
┌─────────────────────────────────────────────────────────────────────────────┐
│  UI Layer (Jetpack Compose + Kyant Backdrop 光学液态玻璃 + Mochi 弹簧动效)    │
│  MainActivity ─▶ LibraryScreen / CloudScreen / FullPlayerScreen / Sheets    │
│        │  collectAsStateWithLifecycle()                ▲  UiEvents / Actions│
├────────▼───────────────────────────────────────────────┼────────────────────┤
│  ViewModel Layer                                       │                    │
│  LibraryViewModel ── StateFlow<LibraryUiState>         │                    │
│                   ── StateFlow<CloudUiState>           │                    │
│                   ── StateFlow<CommentsUiState>        │                    │
│                   ── StateFlow<PlaybackProgress> (隔离 120ms 高频进度流)     │
├────────▼─────────────────────────────┬─────────────────▼────────────────────┤
│  Data & Cloud Layer                  │  Playback & Overlay Layer            │
│  MusicRepository (Local)             │  PlaybackController                  │
│   ├─ Room (SongDao / SongEntity)     │   ├─ 低频播放态 & 独立高频进度流      │
│   ├─ MusicSyncDiff (增量 Diff)       │   └─ 本地 Uri + 云端 HTTPS 流式队列  │
│   ├─ MediaStoreScanner + LRU 封面    │         │ MediaController IPC        │
│   └─ DataStore (主题/玻璃/悬浮歌词)  │         ▼                            │
│  NeteaseRepository (Cloud)           │  PlaybackService (Media3 ExoPlayer)  │
│   ├─ SecureSessionStore (Keystore)   │  FloatingLyricsOverlayManager        │
│   └─ NeteaseClient (OkHttp 直连)     │   └─ 状态栏悬浮歌词（暂停 5s 自动隐藏）│
└──────────────────────────────────────┴──────────────────────────────────────┘
```

### 从 v1.0 到 v2.4 的核心工程演进

| 维度 | v1.0（初始版本） | v2.4（当前版本） |
| --- | --- | --- |
| **UI 与动效** | XML View + 1150 行单 Activity | **Jetpack Compose + 标准 MVVM**，全局统一 **Kyant `drawBackdrop` 实时光学液态玻璃**（独立调节 `0dp–24dp` 背景模糊与折射强度、光学水滴玻璃播放键）+ **Mochi Compose** 液态融球菜单、逐笔图标绘制与 **Android 全面屏预测性返回手势（`PredictiveBackHandler`）** |
| **播放界面** | 固定布局播放器 | **类 Apple Music 液态玻璃播放页**：从底栏胶囊纯 GPU 展开、专辑封面流光弥散背景、点击封面 GPU 平滑缩至左上角切大字号歌词、系统音量滑块、2 步歌词跳转确认与完整 Mochi 融球 `···` 菜单 |
| **高刷与监控** | 裸 `Thread` 导致列表卡顿 | **隔离高频进度流** + **`loadThumbnail` & 20MB `ImageBitmap` LRU 封面缓存** + **纯 `graphicsLayer` 零重组卡片展开** + **设置三级「性能调度」页**（实时 `Choreographer` FPS/帧耗时柱图、GPU 玻璃通道状态与内存/线程监控） |
| **曲库持久化** | `SharedPreferences` 拼接 JSON | **Room 2.7 + 纯函数 `MusicSyncDiff` 增量同步**（冷启动秒读，重扫保留收藏与播放统计） |
| **云端与歌词** | 仅支持本地文件 | **网易云官方 WebView 直连** + **Keystore AES-256-GCM 加密会话**，支持每日推荐、两行等高推荐歌单、热搜与全库搜索、8 档官方音质、**评论点赞/发表/回复与热度/时间正逆向三档排序**、双语同步歌词与**可定制状态栏悬浮歌词** |
| **包体与测试** | 21.9 MB，无单测 | **13 项 JUnit 核心单测 100% 通过**，开启 R8 混淆与资源压缩后 Release 包约 **6.97 MB（瘦身 68%）** |

---

## ✨ 核心功能亮点

- **全局可调光学液态玻璃（Crystal Liquid Glass）**：
  - 基于单层 `LayerBackdrop` + `drawBackdrop(vibrancy + blur + lens + Highlight)`，在偏好设置中提供**「液态玻璃折射强度（0%–100%）」**与**「背景板模糊强度（0 dp–24 dp）」**双独立滑块，支持一键拉至 `0 dp` 零模糊纯净水晶玻璃或切换 `省电` 档关闭实时着色器；
  - 全局统一顶栏、本地/云端分段胶囊、底部迷你播放条（配备凸面光学水滴玻璃播放/暂停键 `GlassDropletButton`）、播放队列、设置/音质/评论/悬浮歌词/性能调度弹窗与提示胶囊，配合 `ThemeRevealHost` 离屏 `DstOut` 圆形波纹深浅色切换；
  - 集成 `mochi-compose` 弹簧物理（`MochiSprings`）、本地/云端切换 0.5× 逐笔图标擦画（`MochiDrawIcon`）、按钮融球长出菜单（`MochiIconDropdown`）、云端歌单纯 GPU 卡片展开及 **Android 全面屏预测性返回手势（`PredictiveBackHandler`）**；
  - 内置设置三级菜单**「性能调度」**（`PerformanceSchedulerSheet`），实时采样 `Choreographer` FPS/帧时间柱图、监控液态玻璃着色器/模糊 Pass 与 JVM/Native/系统内存及线程调度，并支持一键切换渲染调度预设。
- **类 Apple Music 播放与同步歌词体验**：
  - 点击底栏胶囊以纯 GPU `graphicsLayer` 弹性展开成全屏播放页（支持下拉跟手缩回）；
  - 点击居中专辑大封面平滑缩飞至左上角缩略图位置，无缝切入左对齐大字号同步歌词（支持 `freeTrialInfo` 试听偏移对齐、LRC `[offset]` 校准、`±0.5s` 手动微调及防误触 2 步确认跳转）；
  - 内置系统媒体音量条、居中音质快捷切换与深色高对比度 `···` 快捷菜单。
- **自定义状态栏 / 悬浮歌词**：
  - 自动读取系统状态栏高度（适配前置挖孔），支持自由开关、宽高/偏移/字号/背景透明度微调、锁定触摸穿透或解锁手拖定位；
  - **暂停即静止**：暂停瞬间立刻冻结歌词滚动，连续暂停超过 5 秒自动平滑淡出隐藏，恢复播放自动重现。
- **网易云音乐官方直连（零自建后端）**：
  - 内置 `NeteaseLoginActivity`（WebView）直连登录，凭证经 **Android Keystore AES-256-GCM** 加密存储；
  - 涵盖每日推荐 30 首、两行等高发现推荐歌单、个人全部歌单、热搜与单曲/歌单联网搜索、**评论点赞/取消点赞、发表/回复评论及「按热度 / 时间 ↓ 最新 / 时间 ↑ 最早」三档排序**、红心同步与 8 档官方音质（标准 / 较高 / 极高 / 无损 / Hi-Res / 高清臻音 / 沉浸环绕声 / 超清母带）。

---

## 📂 目录结构

```text
app/src/main/java/com/nexuspyr/musicpro/
├── MusicProApplication.kt          # 应用级依赖容器（曲库、云端、播放控制、状态栏悬浮歌词）
├── MainActivity.kt                 # 单 Activity 入口、Mini->FullPlayer GPU 展开、统一玻璃浮层与返回链
├── cloud/
│   ├── SecureSessionStore.kt       # Android Keystore AES-256-GCM 会话加密存储
│   ├── NeteaseCrypto.kt            # 纯 JVM WEAPI / EAPI 请求负载编码器
│   ├── NeteaseModels.kt            # @Immutable 云端账号/歌单/曲目/评论/8 档音质模型
│   ├── NeteaseClient.kt            # OkHttp 官方直连客户端
│   └── NeteaseRepository.kt        # 云端会话、发现/搜索/评论/歌词与远程封面 LRU 缓存
├── data/
│   ├── model/Models.kt             # @Immutable 领域模型与玻璃/悬浮歌词配置
│   ├── local/                      # Room (MusicDatabase, SongDao, SongEntity) + DataStore (UserPreferences)
│   └── repository/                 # MusicRepository, MediaStoreScanner (loadThumbnail+LRU), MusicSyncDiff
├── service/PlaybackService.kt      # Media3 MediaSessionService + ExoPlayer + AudioFocus/Noisy
├── player/PlaybackController.kt    # 双状态流封装（低频 PlaybackUiState + 120ms 高频 PlaybackProgress）
├── ui/
│   ├── theme/                      # MusicProTheme (玻璃强度/模糊度联动) + ThemeRevealHost (圆形波纹切主题)
│   ├── glass/AgslBackdrop.kt       # Kyant drawBackdrop 光学水晶玻璃容器、水滴玻璃按钮 + liquidGlassCard + AGSL 背景
│   ├── lyrics/FloatingLyricsOverlayManager.kt # 状态栏悬浮歌词控制器（暂停即停 + 5s 自动淡出）
│   ├── components/CoverArt.kt      # 首帧同步命中缓存的本地/远程封面组件
│   ├── viewmodel/LibraryViewModel.kt
│   └── screen/                     # LibraryScreen, CloudScreen, PlayerScreen, NeteaseLoginActivity, SheetsAndDialogs, PerformanceSchedulerSheet
└── util/
    ├── FormatUtils.kt              # 时长/体积格式化与录音过滤规则
    └── LyricsParser.kt             # LRC 多时间戳/[offset]/双语译文解析与二分查找
```

---

## 🧪 单元测试（13/13 通过）

核心纯逻辑均已解耦 Android Framework，位于 `app/src/test/java/com/nexuspyr/musicpro/`：

- `NeteaseCryptoTest`（3 项）：验证 WEAPI（AES-CBC + RSA-1024）与 EAPI（MD5 + AES-ECB）编码确定性与结构往返。
- `MusicSyncDiffTest`（2 项）：验证全盘增量同步保留收藏/播放统计、跳过未变更行与 SAF 目录增量导入策略。
- `LyricsParserTest`（4 项）：验证 LRC 多时间标签拆分、`[offset]` 时间偏移、双语译文合并与二分查找定位。
- `FormatUtilsTest`（4 项）：验证时长/文件体积格式化及录音目录与短音频过滤规则。

---

## 🚀 构建与运行

```bash
# 运行全部 JVM 单元测试
./gradlew testDebugUnitTest

# 打包 R8 混淆与资源压缩 Release APK（推荐真机使用 Release 包体验 120Hz 满帧）
./gradlew assembleRelease
```
