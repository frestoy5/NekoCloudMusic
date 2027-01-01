# NekoMusicA A3.7.2 更新日志

**版本号**：A3.7.2（3702000）  
**日期**：2027-01-01  
**包名**：`top.aryun.cloudmusic`（可覆盖升级，保留数据）

## 本次更新

1. 设置 → 账号新增汽水音乐与 Spotify 登录与账号卡片，支持 Cookie 导入、Spotify OAuth PKCE 登录；两者可在搜索页与首页看到。
2. 设置 → 自定义音源更名为「猫音进化」，并移植 NeriPlayer 模组清单/包解析、模组安装、权限授予与设置项管理（支持 `@neri` 模组与 LX 脚本、ZIP 包）。
3. 设置 → 关于新增彩蛋。

## 说明

- Spotify 仅播放官方公开的 30 秒预览，歌词取自 LRCLIB；汽水音乐加密音频不解密，网关可能拒绝非客户端签名请求。
- 猫音进化模组运行在独立沙箱，请自行确认来源可信与音频版权。

## 安装包

- 文件：`NekoMusicA-A3.7.2-release.apk`
- 大小：28,840,082 字节
- SHA-256：`5bad3de50d2833c97716c7dc90480f135739edd96dfd41f6d64df1c4ed53216e`
- 签名证书 SHA-256：`47c4861539e26440f97953396d9e299bc3227292344b5ed4e455872279889b5f`
- 已通过 `testReleaseUnitTest`、`assembleRelease`、`lintVitalRelease` 和 v2 签名校验。
- 本地副本：`/sdcard/Download/DSH-Go/NekoMusicA-A3.7.2-release.apk`
