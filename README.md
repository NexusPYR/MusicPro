# 🎵 Music Pro v2.1 — 离线无损 & 网易云直连播放器

![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Jetpack%20Media3-ExoPlayer%201.4-007ACC?style=flat-square)
![Room](https://img.shields.io/badge/Room-2.6.1-FF6F00?style=flat-square)

**Music Pro** 是一款轻量、注重 120Hz 滑动流畅度与架构清晰度的 Android 音乐播放器，基于 **Kotlin + Jetpack Compose + MVVM + Room + Media3 + 原生 AGSL + OkHttp** 构建，支持本地无损音频播放（FLAC / WAV / MP3 / M4A / OGG / AAC）以及**零后端网易云音乐官方直连登录与云端歌单播放**。

---

## 🏗️ 架构设计（MVVM + 单向数据流）

```text
┌──────────────────────────────────────────────────────────────────────────┐
│  UI Layer (Jetpack Compose + Material 3 + GPU 缓存 AGSL / RenderEffect)   │
│  MainActivity ─▶ LibraryScreen / CloudScreen / FullPlayerScreen / Sheets │
│        │  collectAsStateWithLifecycle()             ▲  UiEvents / Actions│
├────────▼────────────────────────────────────────────┼────────────────────┤
│  ViewModel Layer                                    │                    │
│  LibraryViewModel ── StateFlow<LibraryUiState>      │                    │
│                   ── StateFlow<CloudUiState>        │                    │
│                   ── StateFlow<PlaybackProgress> (隔离 250ms 进度流)      │
├────────▼──────────────────────────┬─────────────────▼────────────────────┤
│  Data & Cloud Layer               │  Playback Layer                      │
│  MusicRepository (Local)          │  PlaybackController                  │
│   ├─ Room (SongDao / SongEntity)  │   ├─ 稳定状态流 & 独立高频进度流      │
│   ├─ MusicSyncDiff (增量 Diff)    │   └─ 支持本地 Uri 与云端 HTTPS 流     │
│   ├─ MediaStoreScanner + LRU 封面 │         │ MediaController IPC        │
│   └─ DataStore (UserPreferences)  │         ▼                            │
│  NeteaseRepository (Cloud)        │  PlaybackService (Media3)            │
│   ├─ SecureSessionStore (Keystore)│   └─ ExoPlayer + AudioFocus / Noisy  │
│   └─ NeteaseClient (OkHttp)       │                                      │
└───────────────────────────────────┴──────────────────────────────────────┘
```

### 从 v1.0 到 v2.1 的核心工程演进

| 维度 | v1.0（初始版本） | v2.1（当前重构版本） |
| --- | --- | --- |
| **UI 与架构** | XML View + 1150 行单 Activity 承载全部业务 | **Jetpack Compose + 标准 MVVM**，单向 `StateFlow` 驱动，本地/云端/播放彻底解耦 |
| **高刷性能优化** | 裸 `Thread` + 列表滚动频繁触发 IO/重绘 | **独立 `PlaybackProgress` 流（消除 250ms 整页重组）** + **`loadThumbnail` 封面并发限流 & 负缓存** + **`drawWithCache` GPU 缓存 AGSL 背景** |
| **曲库持久化** | `SharedPreferences` 拼接全量 JSON 字符串 | **Room 数据库 + 增量 Diff 同步**（冷启动秒读缓存，重扫保留收藏与播放统计） |
| **云端能力** | 仅支持本地文件 | **网易云官方 WebView 直连登录**（无需自建后端）+ **Android Keystore (AES-256-GCM)** 加密会话 + 个人歌单、云端搜索、在线播放与同步歌词 |
| **包体与测试** | 21.9 MB，无有效单测 | **9 项 JUnit 核心单测全绿**，R8 混淆与资源压缩后 Release 包仅 **6.23 MB（瘦身 71%）** |

---

## ✨ 核心功能亮点

- **120Hz 滑动专项优化**：
  - 将 250ms 播放进度流从 `LibraryUiState` 中完全剥离，仅在 2dp 迷你进度条与全屏播放器内部订阅，消除播放时 `LazyColumn` 每秒 4 次的无效重组；
  - 封面解码升级为 Android 10+ `ContentResolver.loadThumbnail` 优先路径 + **20 MB `ImageBitmap` 直存 LRU 缓存**（首帧同步命中零闪烁）+ **无封面负缓存** + **`Semaphore(3)` 并发限流**；
  - Android 13+ 原生 AGSL 流体背景改为 `drawWithCache` + `CompositingStrategy.Offscreen` 缓存绘制，彻底释放 120Hz 滚动帧预算。
- **网易云音乐官方直连（无需自建服务器）**：
  - 通过内置 `NeteaseLoginActivity`（WebView）直接加载官方登录页，支持移动版/桌面版一键切换；
  - 登录态 Cookie 使用 **Android Keystore AES-256-GCM** 加密存储，退出登录即时清除凭证；
  - 支持同步个人歌单、云端歌曲搜索、授权音源在线流式播放、远程封面 LRU 缓存及云端同步歌词。
- **Media3 稳定后台播放**：基于 `ExoPlayer` 与 `MediaSessionService` 实现通知栏/锁屏联动、音频焦点管理、耳机拔出自动暂停及多循环模式切换。
- **Room 增量曲库同步**：冷启动秒读本地缓存；全盘 `MediaStore` 扫描与 SAF 目录导入经由纯函数 `MusicSyncDiff` 计算差量，保留用户收藏与播放记录。
- **全屏黑胶与同步歌词**：支持下拉跟手关闭、`playWhenReady` 驱动的平滑黑胶旋转，以及本地 `.lrc` / 云端同步滚动歌词（二分查找高亮 + 点击跳转）。

---

## 📂 目录结构

```text
app/src/main/java/com/nexuspyr/musicpro/
├── MusicProApplication.kt          # 应用级依赖容器（本地仓库、云端仓库、播放控制器）
├── MainActivity.kt                 # 单 Activity 入口、权限/SAF/网易云登录与预测性返回链
├── cloud/
│   ├── SecureSessionStore.kt       # Android Keystore AES-256-GCM 会话加密存储
│   ├── NeteaseCrypto.kt            # 纯 JVM WEAPI / EAPI 请求负载编码器
│   ├── NeteaseModels.kt            # @Immutable 云端账号/歌单/曲目模型
│   ├── NeteaseClient.kt            # OkHttp 官方直连客户端
│   └── NeteaseRepository.kt        # 云端会话管理、歌单/搜索/歌词与远程封面 LRU 缓存
├── data/
│   ├── model/Models.kt             # @Immutable 领域模型
│   ├── local/                      # Room (MusicDatabase, SongDao, SongEntity) + DataStore
│   └── repository/                 # MusicRepository, MediaStoreScanner (loadThumbnail+LRU), MusicSyncDiff
├── service/PlaybackService.kt      # Media3 MediaSessionService + ExoPlayer
├── player/PlaybackController.kt    # 双状态流封装（低频 PlaybackUiState + 高频 PlaybackProgress）
├── ui/
│   ├── theme/MusicProTheme.kt      # Material 3 + 自适应深浅色玻璃调色板 & 状态栏联动
│   ├── glass/AgslBackdrop.kt       # GPU 缓存原生 AGSL 背景 + 安全毛玻璃容器
│   ├── components/CoverArt.kt      # 首帧同步命中缓存的本地/远程封面组件
│   ├── viewmodel/LibraryViewModel.kt
│   └── screen/                     # LibraryScreen, CloudScreen, PlayerScreen, NeteaseLoginActivity, SheetsAndDialogs
└── util/
    ├── FormatUtils.kt              # 时长/体积格式化与录音过滤规则
    └── LyricsParser.kt             # LRC 多时间戳解析与二分查找
```

---

## 🧪 单元测试

核心纯逻辑均已解耦 Android Framework，位于 `app/src/test/java/com/nexuspyr/musicpro/`：

- `NeteaseCryptoTest`：验证 WEAPI（AES-CBC + RSA-1024）与 EAPI（MD5 + AES-ECB）编码确定性与结构往返。
- `MusicSyncDiffTest`：验证全盘增量同步保留收藏/播放统计、跳过未变更行与 SAF 目录增量导入策略。
- `LyricsParserTest`：验证 LRC 多时间标签拆分、排序、纯文本降级与二分查找定位。
- `FormatUtilsTest`：验证时长/文件体积格式化及录音目录与短音频过滤规则。

---

## 🚀 构建与运行

```bash
# 运行全部 JVM 单元测试
./gradlew testDebugUnitTest

# 打包 R8 混淆与资源压缩 Release APK（强烈推荐真机使用 Release 包体验 120Hz 满帧）
./gradlew assembleRelease
```
