# 🎵 Music Pro v2.0 — 本地无损音乐播放器

![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Jetpack%20Media3-ExoPlayer%201.4-007ACC?style=flat-square)
![Room](https://img.shields.io/badge/Room-2.6.1-FF6F00?style=flat-square)

**Music Pro** 是一款轻量、离线、注重架构清晰度与视觉体验的 Android 本地音乐播放器，基于 **Kotlin + Jetpack Compose + MVVM + Room + Media3 + 原生 AGSL** 构建，支持 FLAC / WAV / MP3 / M4A / OGG / AAC 等常见本地音频格式。

---

## 🏗️ 架构设计（MVVM + 单向数据流）

```text
┌──────────────────────────────────────────────────────────────────────────┐
│  UI Layer (Jetpack Compose + Material 3 + 原生 AGSL / RenderEffect)        │
│  MainActivity ─▶ LibraryScreen / FullPlayerScreen / SheetsAndDialogs     │
│        │  collectAsStateWithLifecycle()             ▲  UiEvents / Actions│
├────────▼────────────────────────────────────────────┼────────────────────┤
│  ViewModel Layer                                    │                    │
│  LibraryViewModel  ── StateFlow<LibraryUiState> ────┘                    │
│        │                                    │                            │
├────────▼──────────────────────────┐  ┌──────▼────────────────────────────┤
│  Data Layer                       │  │  Playback Layer                   │
│  MusicRepository (Single Source)  │  │  PlaybackController (StateFlow)   │
│   ├─ Room (SongDao / SongEntity)  │  │         │ MediaController IPC     │
│   ├─ MusicSyncDiff (增量 Diff)    │  │         ▼                         │
│   ├─ MediaStoreScanner + LRU 封面  │  │  PlaybackService (Media3)         │
│   └─ DataStore (UserPreferences)  │  │   └─ ExoPlayer + AudioFocus/Noisy │
└───────────────────────────────────┘  └───────────────────────────────────┘
```

### 从 v1.0 到 v2.0 的核心工程演进

| 维度 | v1.0（初始版本） | v2.0（当前重构版本） |
| --- | --- | --- |
| **UI 与架构** | XML View + 1150 行单 Activity 承载全部业务 | **Jetpack Compose + 标准 MVVM**，单向 `StateFlow` 驱动，UI/数据/播放彻底解耦 |
| **曲库持久化** | `SharedPreferences` 拼接全量 JSON 字符串 | **Room 数据库 + 增量 Diff 同步**（冷启动秒读缓存，重扫保留收藏与播放统计） |
| **异步与封面** | 裸 `Thread` 扫描 + 主线程偶发 IO | 全链路 **Kotlin Coroutines (`Dispatchers.IO`)** + **16 MB `LruCache`** 采样解码封面 |
| **毛玻璃与动效** | 第三方复杂离屏折射易触发 RenderThread 栈溢出 | **Android 13+ 原生 AGSL `RuntimeShader`**（绘制阶段驱动、零重组）+ 安全单遍 `BlurEffect` |
| **主题与手势** | 切换主题触发 Activity `recreate()` 闪屏 | **纯状态驱动即时切换**（浅色/深色/跟随系统无闪烁）+ **预测性返回手势**支持 |
| **质量保障** | 仅模板占位测试，根目录混入大体积 APK/ZIP | 补齐 **4 套 JUnit 核心单测**（增量 Diff、LRC 歌词、NCM 解密、过滤规则）与规范 `.gitignore` |

---

## ✨ 核心功能亮点

- **Media3 稳定后台播放**：基于 `ExoPlayer` 与 `MediaSessionService` 实现通知栏/锁屏联动、音频焦点管理、耳机拔出（`ACTION_AUDIO_BECOMING_NOISY`）自动暂停、可配置焦点恢复自动续播，以及列表循环 / 单曲循环 / 随机播放切换。
- **Room 增量曲库同步**：冷启动直接响应 Room 本地缓存；全盘 `MediaStore` 扫描与 SAF 指定目录导入均经由纯函数 `MusicSyncDiff` 计算增删改差量，自动过滤短音频与 `Recordings` 录音目录，且不丢失用户收藏与播放次数。
- **沉浸式全屏播放器**：支持下拉跟手关闭、由 `playWhenReady` 驱动的平滑黑胶旋转（拖动进度条不卡顿/不重置角度），一键切换同目录 `.lrc` **同步滚动歌词**（二分查找高亮当前行，支持点击歌词跳转进度）。
- **原生 AGSL 动态背景与毛玻璃**：Android 13+ 使用原生 `RuntimeShader` 绘制低开销流体氛围背景，时间轴仅在 Draw 阶段读取（零 Compose 重组开销）；Android 10–12 自动降级为平滑渐变，全版本稳定 60fps。
- **本地 NCM 加密音频解析**：内置纯 JVM 实现的 `NcmUtils`（AES-128-ECB + RC4 S-Box 流式解密与严格边界读取），可在设置中直接解析标准 `.ncm` 文件。
- **完整的曲库管理**：实时搜索（歌名/歌手/专辑）、收藏筛选、多选批量收藏/加入队列/移出曲库、播放队列实时管理、歌曲详情查看与路径一键复制。

---

## 📂 目录结构

```text
app/src/main/java/com/nexuspyr/musicpro/
├── MusicProApplication.kt          # 应用级轻量依赖容器
├── MainActivity.kt                 # 单 Activity 入口、权限/SAF/广播与预测性返回链
├── data/
│   ├── model/Models.kt             # Song / ThemeMode / RepeatMode / AppSettings / ScanSummary
│   ├── local/                      # Room (MusicDatabase, SongDao, SongEntity) + DataStore (UserPreferences)
│   └── repository/                 # MusicRepository, MediaStoreScanner (LRU 封面), MusicSyncDiff
├── service/
│   └── PlaybackService.kt          # Media3 MediaSessionService + ExoPlayer
├── player/
│   └── PlaybackController.kt       # MediaController 响应式封装 (StateFlow + 250ms 进度流)
├── ui/
│   ├── theme/MusicProTheme.kt      # Material 3 + 自适应深浅色玻璃调色板
│   ├── glass/AgslBackdrop.kt       # 原生 AGSL RuntimeShader 流体背景 + 安全毛玻璃容器
│   ├── components/CoverArt.kt      # 异步 LRU 封面组件
│   ├── viewmodel/LibraryViewModel.kt
│   └── screen/                     # LibraryScreen, PlayerScreen, SheetsAndDialogs
└── util/
    ├── FormatUtils.kt              # 时长/体积格式化与录音过滤规则
    ├── LyricsParser.kt             # LRC 多时间戳解析与二分查找
    └── NcmUtils.kt                 # NCM 格式校验与 AES/RC4 流式解密
```

---

## 🧪 单元测试

核心纯逻辑已全部与 Android Framework 解耦，位于 `app/src/test/java/com/nexuspyr/musicpro/`：

- `MusicSyncDiffTest`：验证全盘增量同步保留收藏/播放统计、跳过未变更行、清理已删曲目，以及 SAF 目录增量导入不误删设备曲库。
- `LyricsParserTest`：验证 LRC 多时间标签拆分、乱序排序、纯文本降级与二分查找定位当前行。
- `NcmUtilsTest`：验证非法文件头拒绝及合成标准 NCM 加密流的端到端 AES + RC4 解密往返一致性。
- `FormatUtilsTest`：验证时长、文件大小格式化及录音目录/短音频过滤规则。

---

## 🚀 构建与运行

### 环境要求
- **JDK 17+**（推荐 Android Studio 内置 JBR 17/21）
- **Android SDK**：`compileSdk 35` / `build-tools 35.0.0`
- **运行设备**：Android 10（API 29）及以上，Android 13+ 完整启用 AGSL 动态背景与预测性返回手势

### 命令行构建与测试

```bash
# 运行全部 JVM 单元测试
./gradlew testDebugUnitTest

# 打包 Debug APK
./gradlew assembleDebug

# 打包启用 R8 混淆与资源压缩的 Release APK
./gradlew assembleRelease
```
