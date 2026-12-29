<a id="345"></a>

## YuefanBox 3.4.5 更新日志

**版本号**：3.4.5（3405000）  
**日期**：2026-12-30  
**包名**：`top.aryun.cloudmusic`（可覆盖升级，保留数据）

## 移除

- 移除 **卡拉 OK 人声 / 伴奏分离**的全部内容：播放页三点菜单入口、卡拉 OK 面板、模型下载与导入、性能与占用设置、模型载入诊断，以及相关字符串资源和偏好存储。
- 移除 ExecuTorch / fbjni / NativeLoader 依赖，以及随安装包携带的原生库；APK 中不再包含 `libexecutorch.so`、`libfbjni.so`、`libc++_shared.so`。
- APK 体积回到约 25 MB。

## 保留

- 哔哩哔哩 CC 字幕
- 外部悬浮歌词（Neri 原版文字视图 + 竖排侧边岛）
- 主题深浅色切换揭示动画
- Neri 沉浸歌词

## 说明

- 之前版本下载到应用私有目录的卡拉 OK 模型不会再被使用；卸载应用或清除应用数据即可回收空间。
- 本版本只做了编译、lint 和签名校验，未在真机逐项验证。

## 安装包

- 文件：`YuefanBox-v3.4.5-release.apk`
- 大小：26,174,286 字节
- SHA-256：`0514ea4349a5fae7fcd708ca0122cc053545add0363aa0d55a19b90e46fdec09`
- 已通过 `assembleRelease`、`lintVitalRelease` 和 v2 签名校验。
- 本地副本：`/sdcard/Download/DSH-Go/YuefanBox-v3.4.5-release.apk`

