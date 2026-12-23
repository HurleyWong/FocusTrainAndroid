# 专注列车 · FocusTrain Android

把一次专注变成一趟火车旅行。选好车次，戴上耳机，列车就会随着倒计时沿地图前进。到站后，你会得到一张记录这次专注的纪念车票。

**[下载 v0.0.3 预览版 APK](https://github.com/HurleyWong/FocusTrainAndroid/releases/download/v0.0.3/FocusTrain-0.0.3-preview.apk)** · [版本记录](https://github.com/HurleyWong/FocusTrainAndroid/releases) · [从源码构建](#从源码构建)

适用于 Android 10 及以上设备。安装包约 25 MiB，使用测试证书签名。核心计时、地图与车次查询可离线使用。

| 规划旅程 | 选择列车 | 专注中 |
|:---:|:---:|:---:|
| ![上海虹桥至杭州东的专注计划](screenshots/main.png) | ![直达车次及区间用时](screenshots/transport.png) | ![倒计时和列车当前位置](screenshots/journey.png) |

## 第一次出发

1. 保留默认的 **上海虹桥 → 杭州东**，在「列车班次」中选择 **G7541**。
2. 想试用，可以在「自定义」里选 **1 分钟**。想按列车时刻旅行，就选「按车次用时」。G7541 在这段区间的计划用时为 **59 分钟**，倒计时从点击「开始专注」时开始。
3. 选择铁轨、细雨、海浪或静音。途中可以暂停、切换环境音，或在全屏地图上双指缩放、拖动、跟随列车和查看全程。
4. 到站后把纪念票保存到相册，或在「旅行票夹」查看累计专注时长与里程。提前结束的旅程不会计入票夹。

## 车次与沿途探索

- **选站与选车**　支持按站名、城市、省份、拼音、简拼和电报码检索。列表只显示按顺序停靠两站的直达列车，可按车次号或类型筛选。没有匹配班次或铁路轨迹不连通时，请更换车站。
- **专注时长**　可选 5、25、45、60 分钟，自定义 1 到 720 分钟，或使用车次区间用时。选择固定时长后，换车不会改变倒计时。
- **经停站和附近车站**　地图下方单独列出时刻表中的经停站。沿线附近的车站可能只会经过。点击站名可调起小红书，无法启动时可打开网页、搜索周边或复制链接。
- **桌面与通知**　在启动器的小组件列表中添加「专注列车」，即可查看当前行程和剩余时间。允许通知后可以接收到站提醒。

<p align="center">
  <img src="screenshots/explore.png" width="32%" alt="沿途探索和经停站">
  <img src="screenshots/link.png" width="32%" alt="车站搜索与复制链接">
</p>

### 时刻表与地图精度

v0.0.3 内置 **682 个选站点**和 **7,746 趟列车**。时刻表按 2026-12-23 始发日期筛选，车次号、列车标识、始发站、终到站及站数已与 12306 公开查询结果核对。中间停站和时间来自 [Chinese Railway GTFS](https://github.com/wensimehrp/chinese-railway-gtfs/releases/tag/gtfs-20261222-084124)。收录范围有限，实际开行和余票请通过应用内「查 12306」或 [铁路 12306](https://kyfw.12306.cn/otn/leftTicket/init) 确认。

应用沿 OpenStreetMap 铁路网在可定位的经停站间分段寻路，无法分段时尝试在起终站间直接寻路。列车位置由专注进度和轨迹长度推算，可能与实际运营线路及里程有差异。应用不提供实时列车定位、出行导航或购票服务。

## 安装与校验

从上方下载 APK，在 Android 上打开并按系统提示安装。使用同一测试签名的 v0.0.2 可直接覆盖升级。自行编译的 APK 可能使用不同签名，卸载应用会清除本地记录。

可在 macOS 上运行以下命令核对下载文件，Linux 可使用 `sha256sum`。

```sh
shasum -a 256 FocusTrain-0.0.3-preview.apk
```

v0.0.3 的 SHA-256 校验值为 `d29927fc59a20285a39ae92c97f029749326479d5e86d78e56145c34f1d9f160`。

## 从源码构建

项目使用 Kotlin、Jetpack Compose 和 Gradle 9.3.1 Wrapper。建议使用 JDK 21、Android SDK Platform 37 和 Build Tools 36.0.0。最低 API 29，目标 API 36，应用 ID 为 `cn.focustrain.journey`。

```sh
git clone https://github.com/HurleyWong/FocusTrainAndroid.git
cd FocusTrainAndroid
./gradlew testDebugUnitTest lintDebug assemblePreview
adb install -r app/build/outputs/apk/preview/app-preview.apk
```

在 Android Studio 中也可以直接打开工程并运行。命令行构建前请配置 `ANDROID_HOME` 或 `local.properties`。Windows 使用 `gradlew.bat`。首次构建需要下载依赖，地图和时刻表已随仓库提供。

- **调试**　运行 `./gradlew assembleDebug`。预览版启用 R8 和资源压缩，使用构建机器上的调试证书。正式发布前请配置独立的发布签名。
- **版本**　[version.properties](version.properties) 是版本号的唯一来源。非重大更新先单独运行 `./gradlew bumpPatch`，再重新构建。日常构建不会改变版本号。
- **测试**　v0.0.3 通过 16 项 JVM 测试，覆盖车站筛选、跨夜时刻、全表时序、铁路轨迹、地图缩放和计时。Android 16 Pixel 7 模拟器上已验证覆盖升级、选车、按车次计时、地图手势和浏览器跳转。小红书客户端及实体机表现尚未验证。

## 隐私与运行限制

行程与偏好保存在本机。应用不申请定位、相机或网络权限。主动打开外部链接时，浏览器或目标应用会收到对应的站名、查询关键词或起终站信息。

计时依赖设备时间，修改系统时间可能影响倒计时。播放环境音时使用媒体前台服务。静音时使用非精确闹钟，后台省电策略可能延后提醒。设备重启或应用被强制停止后，请重新打开应用恢复计时调度。

## 工程导航

| 目录 | 内容 |
|---|---|
| [应用源码](app/src/main/java/cn/focustrain/journey) | Compose 界面、旅程状态、音频、地图和小组件 |
| [单元测试](app/src/test/java/cn/focustrain/journey) | 时刻表、计时、投影和路网测试 |
| [离线资源](app/src/main/assets) | 站表、时刻表、铁路图、地图背景和地形 |
| [路网工具](tools/network/README.md) | 生成和验证铁路网络及地图图层 |
| [时刻表工具](tools/timetable/README.md) | 车次核对规则、跨夜处理与资源生成 |

## 数据来源与资源

- 时刻表由 Jeremy Gao（wensimehrp）的 [Chinese Railway GTFS](https://github.com/wensimehrp/chinese-railway-gtfs) 筛选、校正和转换，按 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 提供。
- 铁路图 `graph0.bin` 与地图图层 `context.atlas` 来自 OSM France 的中国区数据提取，© [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，按 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。
- iOS FocusTrain 的原始站表留在 [data/TrainStations_Complete.json](data/TrainStations_Complete.json)。原表 687 条记录中有 5 条重复，Android 版按站名去重并修正部分城市归属，生成 326 个城市或地区、682 个选站点。原 iOS 文件没有修改。
- `app/src/main/assets/stations.tsv` 各列为站名、电报码、城市、省份、拼音、简拼、纬度、经度、估算标记。626 站按站名匹配 [Chinese Railway GTFS 的站点快照](https://github.com/wensimehrp/chinese-railway-gtfs/releases/tag/gtfs-20261221-054817)，另 54 站补充公开坐标。渭南南和庆阳山使用区域中心估算。详见[补充坐标来源](data/补充坐标来源.md)。
- `points.tsv` 为上述 GTFS 的 3,289 个沿途参考点。站点位置数据 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，相关数据库按 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。两份 TSV 均随源代码提供。
- 区域中心参考 [city-geo](https://github.com/88250/city-geo)，随附 [MulanPSL-2.0](data/MulanPSL-2.0.txt)。`terrain.tsv` 是从 [Natural Earth](https://www.naturalearthdata.com/) 公有领域陆地、湖泊、河流矢量数据裁剪和简化得到的离线几何数据。
- 首页列车插画为本项目生成。三段循环 WAV 以程序合成。图标使用 Material Icons 及工程内矢量资源。
