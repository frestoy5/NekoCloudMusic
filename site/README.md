# NekoMusicA 官方宣传页

纯静态单页，宣传 NekoMusicA 开源多音源音乐播放器。无需构建工具，全部资源相对路径，直接上传到虚拟主机根目录即可。

```
site/
├── index.html              主页（中 / EN / 日本語）
├── 404.html                错误页
├── .htaccess               可选 Apache 规则
├── assets/
│   ├── style.css           Material 3 设计系统 + 响应式 + 深色模式
│   ├── app.js              加载动画、滚动进场、语言切换
│   ├── i18n.js             中 / EN / 日本語 三语字典
│   ├── logo.svg            品牌图标
│   └── favicon.svg         站点图标
└── download/
    └── NekoMusicA-A3.7.2-release.apk   安装包
```

## 部署

把 `site/` 目录里的所有内容上传到站点根目录，使 `index.html` 与 `public_html` / `wwwroot` 同级，保持 `assets/` 和 `download/` 子目录。

不依赖任何外部 CDN 或字体，国内外访问一致。若主机为 Nginx，`.htaccess` 会被忽略；如出现 500 错误可删掉它。

## 友情链接

页脚底部包含：

- https://deobf.top/
- https://guodanpi.top/
