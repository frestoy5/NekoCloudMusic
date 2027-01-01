# NekoMusicA 官方宣传页

纯静态站点，宣传 NekoMusicA 开源多音源音乐播放器。**无需构建工具、无外部 CDN、无外部字体**，全部使用相对路径，直接上传到虚拟主机即可。

## 上传步骤

1. 把 **`site/` 目录里面的所有内容**（不是 `site/` 文件夹本身）上传到站点根目录，
   使 `index.html` 与 `public_html` / `wwwroot` / `htdocs` 同级。
2. 保持目录结构：`assets/` 与 `download/` 必须与 `index.html` 同级。
3. 打开域名即可访问。默认简体中文，按浏览器语言自动切换 中文 / English / 日本語，也可手动切换并记忆（localStorage）。

## 目录说明

```
index.html                         主页
404.html                           错误页
.htaccess                          Apache 可选规则（默认首页 / gzip / 缓存）
nginx.conf.example                 Nginx 可选伪静态与 APK MIME 配置
assets/style.css                   Material 3 样式 + 响应式 + 明暗主题
assets/app.js                      加载动画、滚动进场、语言与主题切换
assets/i18n.js                     中 / EN / 日本語 三语字典
assets/logo.svg / favicon.svg      品牌图标
download/NekoMusicA-A3.7.2-release.apk  下载包
```

## 常见问题

- **Apache 上传后 500**：删除 `.htaccess`，不影响页面。
- **Nginx 下 APK 下载被当成文本**：把 `nginx.conf.example` 里的 `.apk` MIME 规则加入站点配置。
- **下载按钮 404**：确认 `download/NekoMusicA-A3.7.2-release.apk` 已上传，且目录大小写一致。
- **子目录部署**：全部相对路径，挂在 `https://域名/neko/` 也能正常工作。

## 页脚友情链接

- https://deobf.top/
- https://guodanpi.top/
