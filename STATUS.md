# STATUS

## 当前版本
- 主 App：com.moyi.tv / versionCode 11 / versionName 1.1.0
- 站点插件：com.moyi.sitepack / versionCode 2 / versionName 1.1.0
- 签名：tools/moyi.jks（alias moyi / moyi2026），两包同一把签名，与 1.0.0 一致可覆盖安装

## 本轮（1.1.0）改了什么
- 站点插件扫描重做：Intent 探测 / meta-data 遍历 / 已知包名直查 三条通道，加 QUERY_ALL_PACKAGES 兜底
- 首屏不再"等 1.2 秒就放弃"：改成事件回调，扫描完成后自动刷新站点栏
- 插件包里换用完整站点 jar（131 dex / 1398 类 / 148 站），旧的只有 20 dex 缺一半类 —— 这是站点加载失败的直接原因
- 新增站点列表弹层（首页「站源」/「全部 N ▾」、我的页站源管理）：搜索、当前站标记、重新扫描
- 新增设置页：站源管理、重新扫描、清理站点缓存、软解优先、自动播放、默认倍速、每行卡片数
- 「我的」页重做：站点数、插件状态、设置入口、重新扫描
- 修底部导航：menu 资源未挂载导致只剩首页（设置/我的入口全没了），现补 menu + 图标 + 选中态
- 配色改为魔蚁紫青系（#07040E / #150C26 / #B14BFF / #33E1FF）
- 站点插件自身可点开：显示站点数与包数，一键打开魔蚁TV

## 已验证
- 本地 assembleRelease 通过（Gradle 9.7.1 + JDK21 + SDK37）
- 两包同一签名，SHA-256 证书指纹 9267f1d5…d77ac1
- 插件包内 assets/sites/zakatv.jar 为 131 dex 完整版，assets/sites.json 148 条，逐条类与父类均在包内
- 主包 versionCode 11 / versionName 1.1.0，launcher 正常

## 已知限制
- 站点能否真正出内容取决于站点自身可达性（过盾/域名），本轮只保证类加载与清单完整
- 真机未跑（沙箱无模拟器），插件扫描依赖 PackageManager，需实机确认

## 已排除过的方向
- FongMi 5.9 app 层：依赖私有 media3/mpv aar，公开渠道无，无法独立构建
