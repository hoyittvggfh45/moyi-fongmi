# STATUS

## 当前版本
- 主 App：com.moyi.tv / versionCode 10 / versionName 1.0.0
- 站点插件：com.moyi.sitepack / versionCode 1 / versionName 1.0.0
- 签名：tools/moyi.jks（alias moyi / moyi2026），两包同一把签名

## 本轮改了什么
- 弃用 FongMi 5.9.0 的 app 层（依赖 FongMi 私有 fork 的 media3/mpv 内核，公开渠道无 aar，无法独立构建）
- 保留 catvod 爬虫引擎（纯 Java，依赖全部公开）
- App 层重写：魔蚁配色（#0A0A0F / #FF3D71）、首页/搜索/详情/播放三段式
- 播放层换公开 media3 1.11.1（ExoPlayer + HLS + DASH + okhttp datasource）
- 站点插件化：插件 APK 的 assets/sites/*.jar 整体注册，宿主按 sites.json 映射 + jar 内类自动枚举
- 站点清单 149 条由旧站点表生成，不逐站转换

## 已验证
- 本地 assembleRelease 通过（JDK21 + SDK37）
- CI 全绿：https://github.com/hoyittvggfh45/moyi-fongmi/actions
- 插件包内 assets/sites.json + assets/sites/zakatv.jar 存在，jar 为 STORED 不压缩
- 静态校验：jar 除 catvod Spider/SpiderDebug 外不引用引擎内部类，无魔蚁私有类依赖

## 已排除过的方向（不要重走）
- FongMi 5.9.0 / 5.8.x / 5.7.x / 5.6.x / 5.5.x 的 app 模块：全部引用 androidx.media3.* 私有扩展（DiscMenuController / MediaEdition / MediaChapter / MpvPlayer / LibassPlayerViewController），源码树里没有对应依赖声明，aar 被 .gitignore 排除且无公开分发
- 直接补 media3 公开版到 FongMi app：私有扩展类不存在，编译不过

## 待办
- 演员库插件 APK（带数据库导入，GBK/UTF-8 自适应）
- 魔蚁 UI 细节复刻（卡片圆角、分区、顶部氛围背景）
- 播放页手势、倍速、选集浮层
- 站点插件支持多 jar、检测站点可用性
