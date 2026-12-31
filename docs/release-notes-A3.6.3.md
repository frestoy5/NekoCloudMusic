# NekoMusicA A3.6.3 更新日志

**版本号**：A3.6.3（3603000）  
**日期**：2026-12-31  
**包名**：`top.aryun.cloudmusic`（可覆盖升级，保留数据）

本版本是一次纯代码清理：删除 A3.6.0 移除功能后遗留的后端代码、旧偏好、Miuix 分支和未使用资源。功能行为与 A3.6.2 保持一致。

## 本次清理

1. **删除零引用文件**
   - 直播弹幕 WebSocket 与解析：`BiliLiveDanmaku.kt`、`BiliLiveParser.kt`
   - 番剧规则与模型：`AnimeRule.kt`、`BangumiModels.kt`
   - 其余零引用：`ListenTogetherRestoredPlaybackPolicy.kt`、`WebLoginCompletionHeuristics.kt`、`YouTubeMusicPlaylistCacheRepository.kt`

2. **清理 B 站后端**
   - 删除 33 个无调用者的 `BiliApi` 包装函数（直播、动态、番剧、四连等）。
   - 删除 43 个死方法及 27 个直播/动态/番剧数据模型。
   - 删除 `runStep`、`BiliQuadStep`、`hasLiked` 等随功能删除后不再使用的代码。

3. **清理偏好与网络配置**
   - `SessionStore` 删除 16 个废弃偏好值及对应 key：直播弹幕、直播后台播放、直播批量屏蔽、隐藏底部导航入口等。
   - `NetworkSettings` 删除番剧加速、规则镜像、图片加速等已无界面的配置与 URL 重写逻辑。
   - `BangumiStore` 精简为视频播放手势/画面设置，并迁移重命名为 `VideoControlStore`。

4. **彻底移除 Miuix**
   - 删除 3 个 Miuix 依赖、所有 Miuix 条件分支、图标映射、页面动画/滚动封装与相关文件。
   - 删除 `AppTheme.miuix`、`MiuixPageScaffold`、`miuixPageMotion`、`PageLayer`、`MiuixDialog` 等死代码。
   - 控件封装统一为 Material 3。

5. **未使用资源与零散死代码**
   - 删除 600 个未使用的字符串（三语言合计 1,796 条）及未使用的 plurals、string-array、2 个颜色和 `ic_logo_small`。
   - 删除 `AccountCenterScreen` 中未使用的 `ProfileCard` / `GradeCard`、`LaunchSplash.launchColor`、YouTube 解析器中未使用的 `findRequired` / `findOptional`。
   - 自动清理约 170 条未使用 import。

## 说明

- 咪咕搜索/首页推荐/登录未删（仍在使用）。
- 旧版四个应用图标及 Manifest alias 按兼容策略保留，用于将老用户迁移到经典图标。
- `assets/licenses/` 下的许可文件与视频手势设置保留。
- 行为与 A3.6.2 一致；未在真机逐项点验，但编译、单元测试、`lintVitalRelease` 与签名校验均通过。

## 安装包

- 文件：`NekoMusicA-A3.6.3-release.apk`
- 大小：28,804,980 字节（比 A3.6.2 少约 1.64 MB）
- SHA-256：`86c2c0a53249722041c85a5e7ba319ffb39278785a9ced9356c87abdc4134682`
- 签名证书 SHA-256：`47c4861539e26440f97953396d9e299bc3227292344b5ed4e455872279889b5f`
- 本地副本：`/sdcard/Download/DSH-Go/NekoMusicA-A3.6.3-release.apk`
