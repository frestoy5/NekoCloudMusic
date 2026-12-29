## YuefanBox 3.5.1 更新日志

**版本号**：3.5.1（3501000）  
**日期**：2026-12-30  
**包名**：`top.aryun.cloudmusic`（可覆盖升级，保留数据）

## 修复

- 修复 **设置 → 主题 → 应用图标** 点击后闪退的问题：自适应图标（`mipmap-anydpi-v26`）不能直接交给 Compose 的 `painterResource` 解析，改为先用系统 `Drawable` 绘制成位图再显示。
- 修复 **设置 → 关于** 进入后闪退的问题：同一处自适应图标加载错误，关于页头部图标也改为位图加载。
- 应用内「本版本更新了什么」更新为 3.5.1，仍为手动打开。

## 保留

- 3.5.0 的一起听云端设置、各平台 Cookie 导入、网易云手机号/密码登录修复、酷狗听歌等级与累计时长、E-cells 音效档案、8 套应用图标和关于页改版。

## 说明

- 仍只在构建环境验证：`assembleRelease`、`lintVitalRelease`、v2 签名校验通过；没有真机做点击冒烟测试。

## 安装包

- 文件：`YuefanBox-v3.5.1-release.apk`
- 大小：26,337,926 字节
- SHA-256：`39ee97ce8938421c90f9a137584b699c778d68a35613f1f2029c2cdb4f70bcad`
- 已通过 `assembleRelease`、`lintVitalRelease` 和 v2 签名校验。
- 本地副本：`/sdcard/Download/DSH-Go/YuefanBox-v3.5.1-release.apk`
