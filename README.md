# WeatherUnlock S25U (v2.2)

三星国行（CHC）**动态天气壁纸（照片环境壁纸）解锁与全气候 AGSL 实景联动模块**（LSPosed 插件，纯内存 Hook，**零系统分区写入**）。

> 在国行 **Galaxy S25 Ultra（SM-S9380 / One UI 8.5 / Android 16 / DressRoom 2.9.60.42）** + **KernelSU 临时 Root + LSPosed** 实机验证通过。

---

## 一、核心特性

### 1. 零分区写入解锁国行入口（无需挂载 1GB+ 海外 AI 模型）
* Hook `SemFloatingFeature.getString()` 为 `SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE` 动态补齐 `GENWEATHER`；
* Hook `DressRoom` 的 AICore 能力查询（`M8.a.a`，兼容回退 `K8.a.a`）与 `visionlvm` 插件标志位（`h4.L` / `b0`），无需海外 `aicore` / `vision.model` 即可直接进入天气壁纸编辑器并启用系统原生 `WeatherWallpaperService`；
* 可选一键隐藏左下角 **「AI 生成」水印**（Hook `a3.b.c`、`N2.a.a`、`L2.f.i`）。

### 2. 「天气类型 × 昼夜时段」二维全气候实景联动引擎
自动读取三星自带「天气」App 的实时天气代码（`WeatherIcon`）与当地精准**日出 / 日落时间戳**（`CurrentWeatherData`），自动组合渲染：

| 实时天气 | 白天 | 日出 / 日落黄昏 | 夜晚（电影级日转夜暗化滤镜） |
| :--- | :--- | :--- | :--- |
| **晴天** | 右上角实体太阳 + 丁达尔光束 | 低垂暖橙夕阳 + 柔美晚霞 | 实体圆月（月海纹理）+ 银蓝月晕 + 微闪繁星 |
| **晴间多云** | 轻盈白云半遮太阳 | 晚霞云半遮夕阳 | 深蓝夜云半遮月亮 + 隐约星光 |
| **多云** | 银白云层 + 轻微降亮 | 暖橙橘红火烧云 | 深蓝灰夜云遮月 + 微星 |
| **阴天** | 厚重灰黑乌云 + 整体压暗 | 厚重乌云压暗（不违和） | 厚重黑云翻涌 + 深邃暗化 |
| **下雨 / 玻璃雨滴** | 自动同步**小雨 / 中雨 / 大雨**强弱分档 + 大雨阴沉压暗 | 微雨淡淡暖橙黄昏氛围 | 自动叠加夜晚暗化滤镜 |
| **雷阵雨 / 雷电** | 暴雨分档 + 阴沉压暗 + **偶发天空闪电脉冲与闪电纹** | 同左 | 夜晚暗化 + 暴雨闪电 |
| **下雪** | 自动同步**小雪 / 中雪 / 大雪**强弱分档 | 轻微暖橙黄昏氛围 | 自动叠加夜晚冷蓝暗化 |
| **雾霾 / 大风** | 暖灰黄朦胧雾霾 / 斜向高速风带与尘粒（台风自动增强） | 淡淡暖橙黄昏氛围 | 自动叠加夜晚暗化滤镜 |

### 3. App 内可视化调参与满帧优化
* **全参数可调**：雨滴大小/速度/密度、室内玻璃雨滴样式与水珠大小/数量（支持 `>1.0` 超密网格）、雪花大小/速度/密度/风向倾角、云层浓度/速度/高度、雾霾浓度/暖度、风力/尘粒、夜晚暗度、日月光晕与繁星密度；
* **一键自由组合预览**：App 顶部提供「天气类型 × 昼夜时段」双下拉框，调完点 **「应用并刷新壁纸」** 即可同步落盘并秒刷新；
* **零 IO 满帧优化**：渲染热路径零磁盘 IO，全 32 位无 `sin` 多项式 FBM（彻底消除 Adreno GPU 网格断层）+ 下半屏 Early-Out + 亮屏 0 延迟瞬时生效。

---

## 二、前置环境与安装

1. 已 Root（Magisk / KernelSU / APatch，支持临时 Root）+ Zygisk + **LSPosed**；
2. 安装本模块 APK（请在 Releases 页面下载，或自行编译）；
3. 在 **LSPosed → 模块 → WeatherUnlock** 中启用，并勾选以下 **2 个作用域**：
   * `com.samsung.android.app.dressroom`（壁纸和风格）
   * `com.samsung.android.wallpaper.live`（动态壁纸引擎）
4. 重启「壁纸和风格」与「动态壁纸」服务（临时 Root 用户请用软重启 `ksud soft-reboot`，**切勿全量重启**）；
5. 打开 **设置 → 壁纸和风格 → 更改壁纸 → 天气** 应用一张照片；
6. 打开桌面上的 **WeatherUnlock** App 调整参数（日常使用将两个下拉框保持在「跟随真实天气」+「跟随真实日出/日落」即可）。

---

## 三、从源码构建

本仓库不包含任何私有签名密钥；构建脚本与 Gradle 配置均使用本机 Android 默认 `debug.keystore`（若不存在会自动在 `~/.android/debug.keystore` 生成）。

```bash
bash tools/build.sh
# 产物：dist/WeatherUnlock-S25U-v2.2.apk
```

依赖：JDK 11+、Android SDK（`build-tools` 与 `platforms/android-35` 或 `android-36`）。

---

## 四、致谢与免责声明

* 本项目基于酷安社区@墨忆翱 原适配 S26 Ultra / DressRoom 2.9.50.90）进行二次开发与深度重构，新增 S25 Ultra（One UI 8.5 / DressRoom 2.9.60.42）适配、自定义 AGSL 全气候昼夜联动引擎、雨雪强弱分档与玻璃雨滴调优、去 AI 水印及可视化参数界面。
* 仅供学习与技术研究，与三星电子无任何隶属关系。Root 与 Xposed Hook 存在固有风险，请自行备份数据。
