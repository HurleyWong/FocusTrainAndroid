# 专注列车 · FocusTrain Android

把一次专注变成一趟火车旅行。选好车次，戴上耳机，列车就会随着倒计时沿地图前进。到站后，你会得到一张记录这次专注的纪念车票。

**[下载 v0.0.10 预览版 APK](https://github.com/HurleyWong/FocusTrainAndroid/releases/download/v0.0.10/FocusTrain-0.0.10-preview.apk)** · [版本记录](https://github.com/HurleyWong/FocusTrainAndroid/releases) · [从源码构建](#从源码构建)

适用于 Android 10 及以上设备。安装包约 7.7 MiB，使用测试证书签名。核心计时、地图、白噪音合成与车次查询均可离线使用。

| 规划旅程 | 按时长找站 | 旅行足迹 |
|:---:|:---:|:---:|
| ![出发页](screenshots/main.png) | ![从上海虹桥出发，25 分钟能到哪里](screenshots/suggest.png) | ![今日目标、近七天和城市印章](screenshots/footprints.png) |

## 第一次出发

1. **只有 25 分钟？** 在「出发」页选择上海虹桥和 25 分钟，点「按时长找站」。选择苏州和 G7350，计划用时正好 25 分钟。也可以点到达站手动选站，在车票左下角切换车次。
2. **选择专注类型**，例如阅读、学习或工作，选好环境音后点「开始专注」。想先试用，可以点「自定义」设为 1 分钟。想体验整段行程，可以选择「按车次用时」。
3. **双击倒计时**进入纯净模式，保留时间、进度、起终站与暂停键。再次双击空白处或点退出即可返回。暂停期间不计时，到站时间顺延。
4. **到站后**，在「票夹」保存纪念票、写一段随记或再走一次。在「足迹」查看抵达的城市和最近七天的专注时间。

| 途中地图 | 纯净模式 | 深色首页 |
|:---:|:---:|:---:|
| ![列车位置与进度](screenshots/journey.png) | ![纯净计时](screenshots/minimal.png) | ![深色主题](screenshots/dark.png) |

## v0.0.10 48 kHz 立体声白噪音重构与 9 种旅途声景

- **全新 48 kHz 立体声实时合成引擎**　由旧版 24 kHz 单声道全面升级为 Android 原生 **48 kHz 真立体声**（零重采样、低底噪）；引入 Paul Kellet 七阶粉红噪声、二阶谐振 Biquad 滤波器、6 声部复音 Minnaert 水滴/气泡池、18 Hz 隔直器、温和耳机自然串馈与平滑软限幅，所有 9 套声景均按 `-19.3 ± 0.3 dBFS` 统一响度校准，切换平滑无爆音，暂停/停止自动淡出无咔哒声。
- **扩展至 9 种旅途与自然白噪音（+静音）**　新增 **夜雨列车**（卧铺柔和铁轨+窗畔雨滴）、**壁炉炭火**（暖木火焰与火星噼啪）、**山林微风**（松涛立体声掠过林冠与树叶沙沙）、**山间溪流**（潺潺流水与石间气泡）、**夏夜虫鸣**（晚风与远野微鸣）、**深海棕噪**（低频包裹抗疲劳专注），并对原有 **铁轨声**（升级真实四拍双转向架节奏）、**细雨声**、**海浪声** 全面音质重构；全程纯数学实时合成，仅增 ~48 KiB 体积。
- **点选即时试听与独立音量控制**　升级「旅途环境音」分组面板，未发车时点选任意声音即可即时立体声试听并实时对比切换；新增 10%–100% 独立音量调节滑块（平滑无拉链噪声），支持试听与旅途播放实时联动。

## v0.0.9 应用深度瘦身与全链路性能优化

- **安装包大幅瘦身（23.56 MiB → 7.68 MiB，-67.4%）**　重构离线路网背景层 `context.atlas` 为 `FTA2` 格式（全分辨率端点折线拼接将 126 万条零碎片段合并为 18.6 万条连续轮廓，结合轻量 RDP 简化、Delta ZigZag-Varint 编码与按 Tile 独立 Raw Deflate 压缩，体积由 `16.80 MiB` 降至 `3.48 MiB`）；湖畔列车插画转为高质量 WebP（`2.57 MiB → 293 KiB`）；中国地形数据转为无损二进制 `terrain.bin`（`233 KiB → 122 KiB`）；移除冗余 `Gson` 依赖并裁剪 82 项未使用外语资源与打包元数据。
- **算法索引与查询提速**　`Timetable` 建立车站倒排索引与零分配解析，高频查询（直达车次、按时长找站、连通站）加速至毫秒级；`Network` 替换 `PriorityQueue` 装箱堆为原始 `IntArray` 二叉最小堆，新增有向连通缓存 `canReach()`（免几何解码），将「按时长找站」可达性筛选提速百倍，并将寻路缓存扩大至 64 条。
- **地图渲染、内存与流畅度优化**　`RouteMap` 与 `TravelAtlasCanvas` 底图改用 `RGB_565`（原生位图内存减半，全屏缩放地图 Native Heap 由 `60.0 MiB` 降至 `36.7 MiB`，降幅 38.9%）；地图标注布局与碰撞检测从 400ms 计时高频绘制移出至相机变化缓存；城市印章 `CityStampView` 引入 `Picture` 矢量录制缓存，滑动零对象分配；纪念票导出及时 `recycle()` 大位图；冷启动更新文件检查移出主线程，音频合成热循环跳过稳态 `sqrt`。

## v0.0.8 全部旅程火车旅行路线图与分享导出

- **全旅程铁路路线图**　自动聚合全部已完成的火车旅程，通过离线铁路网还原真实 OSM 轨迹并汇总成一张全国铁路旅行路线图；高频往返线路自动加粗发光，起终点城市按印章印泥色标注且自动避让防重叠。
- **全屏交互与三种海报风格**　在「旅行足迹」新增实时路线图预览卡，并支持从足迹或票夹进入全屏路线图：支持双指缩放拖拽、「足迹聚焦 / 全国全图」视角切换，以及 **极简纸墨**、**星夜轨迹**、**复古舆图** 三套 OpenUI 风格海报主题。
- **高清海报下载与一键分享**　支持导出 `1440×1920`（3:4 竖版）高清旅行路线图海报到系统相册（`Pictures/FocusTrain`），海报自动排版地图比例尺、指北针、累计里程/趟数/城市/时长统计以及 5 枚目的地专属城市矢量印章；支持直接调用系统分享面板一键分享至微信、小红书等应用。

| 足迹路线图预览 | 星夜轨迹全屏路线图 |
|:---:|:---:|
| ![足迹与路线图](screenshots/footprints.png) | ![星夜轨迹全屏路线图](screenshots/atlas.png) |

## v0.0.7 OpenUI 界面重构、专属城市印章与检查更新升级

- **OpenUI 设计体系**　参考 [thesysdev/openui](https://github.com/thesysdev/openui) 重构浅色与深色两套主题：采用中性无彩墨纸层次、1dp 极细发丝边框、胶囊主按钮、软底语义徽章、等宽数字排版（`tnum`）与悬浮玻璃胶囊导航。
- **特色城市印章**　彻底告别千城一面。内置 6 种印章轮廓（圆印、八角印、拱门章、邮票齿孔章、六角山岳章、朱文方印）、10 种传统印泥色系、36 套手绘矢量城市地标线稿，为 115+ 重点城市定制专属雅号与地标，并按 11 大地域文化池覆盖全国 326 座车站城市。到站结算页、足迹画廊、印章鉴赏抽屉、旅行票夹与导出的高清纪念票 PNG 全链路展示对应城市印章。
- **应用内检查更新体验增强**　新增启动时静默节流检查（支持直连失败自动回退镜像探测）、底部设置红点与首页可忽略的新版本提醒条、检查或下载失败时一键切换直连/镜像重试，并优化国内系统安装器的匹配兼容性。

## v0.0.6 检查更新与后台下载

首次使用或升级到最新版可在应用内完成以下步骤：

1. 打开「设置 → 检查更新」，查看 [GitHub Release](https://github.com/HurleyWong/FocusTrainAndroid/releases/latest) 的最新版本、安装包大小和更新内容。检查失败时可以重试或切换线路。
2. 默认通过 GitHub 直连。连接较慢时可选择「镜像加速」，通过第三方 [gh-proxy.com](https://gh-proxy.com/) 检查或下载。应用会记住选择。镜像可能有缓存，版本信息以 GitHub 为准。
3. 点「后台下载」后可返回专注页面或切换应用。允许通知可查看进度和接收完成提醒，拒绝通知也能在设置中查看。下载可能使用移动数据。
4. 下载中可以暂停、继续或切换线路。服务器支持分段请求时尽量续传，否则重新下载。网络中断时会自动重试，系统省电策略或强制停止应用可能延后任务。
5. 下载后会校验文件大小、SHA-256、包名、版本和签名。点「安装更新」后，按 Android 系统提示授权并确认安装。也可以清除下载的文件。

| 检查更新 | 断点续传 | 安装确认前 |
|:---:|:---:|:---:|
| ![版本检查](screenshots/updates.png) | ![暂停后继续下载](screenshots/resume.png) | ![完成校验](screenshots/ready.png) |

后两图来自模拟器低版本测试构建。用它验证了从公开 Release 下载、重启后续传和系统安装流程。

## v0.0.5 界面、环境音与沿途探索

- **界面**　参考 [Telegram Android 的新版导航](https://telegram.org/blog/crafting-android-design-and-more)，将出发、足迹、票夹和设置放在底部。首页右上角可搜索到达站和切换日夜模式，点今日进度可直接查看足迹。
- **连续环境音**　铁轨声、细雨声、海浪声由设备实时合成。三种声音共用一条音轨，切换时用约 650 毫秒交叉淡化。暂停、静音、结束和到站时停止播放。
- **城市探索**　打开「沿途探索」后，点城市列表或地图标注，按所在城市搜索小红书旅行笔记。例如，点桐乡站会搜索「嘉兴 旅行」，点临平南站会搜索「杭州 旅行」。

| 切换环境音 | 沿途城市 | 城市链接 |
|:---:|:---:|:---:|
| ![环境音选择](screenshots/sound.png) | ![沿途城市](screenshots/explore.png) | ![小红书网页和复制链接](screenshots/link.png) |

## 专注与旅行记录

- **按时长找站**　在离线时刻表中查找铁路图可连通的直达站。每站优先推荐不超时、最接近专注时长的车次。如果都超时，会单独提示较短的备选车次。选站后仍按设定时长专注。
- **每日目标**　在「足迹」点今日专注卡，或点「设置」中的「每日目标」。默认目标为 30 分钟，可改为 1 至 720 分钟，从当日起生效。完成的行程按本地到站日计入。今天尚未达标时保留截至昨天的连续天数，整天未达标才中断。
- **旅行足迹**　查看近七天趋势，点柱形图查看对应日期的进度。收集首次抵达各城市的印章，点印章回看相关车次。另有 7 个里程成就、各类专注用时及最长和最短行程。
- **旅行票夹**　按准时到站、晚点抵达和退票记录行程。暂停会记录晚点时间。提前结束只保留在「退票」中，不累计专注时间、里程与印章。每张票可写 200 字以内的本地随记。
- **外观与操作**　支持浅色、深色和跟随系统，地图配色同步切换。小屏幕上也可直接操作底部的开始、暂停与结束按钮。

旅程推荐、打卡、票夹和纯净计时的交互设计参考了 [RailFocus](https://github.com/EricFL1998/RailFocus) 及其 [2.1 版本说明](https://github.com/EricFL1998/RailFocus/blob/main/docs/RELEASE_NOTES_2.1.md)，由本项目基于现有铁路图、时刻表和计时状态独立实现。

## 车次与沿途探索

- **选站与选车**　支持按站名、城市、省份、拼音、简拼和电报码检索。列表只显示按顺序停靠两站的直达列车，可按车次号或类型筛选。没有匹配班次或铁路轨迹不连通时，请更换车站。
- **专注时长**　可选 5、25、45、60 分钟，自定义 1 到 720 分钟，或使用车次区间用时。选择固定时长后，换车不会改变倒计时。
- **城市与车站**　先按行程顺序列出出发、经停和到达城市，同城车站合并显示。线路附近的城市另列，列车未必停靠。无法启动小红书时，可打开网页版、搜索城市攻略或复制链接。网页版可能要求登录。
- **桌面与通知**　在启动器的小组件列表中添加「专注列车」，即可查看当前行程和剩余时间。允许通知后可以接收到站提醒。

| 车次选择 | 夜间探索 | 旅行票夹 |
|:---:|:---:|:---:|
| ![车次与经停](screenshots/transport.png) | ![夜间铁路地图](screenshots/nightmap.png) | ![车票和随记入口](screenshots/tickets.png) |

[偏好设置](screenshots/settings.png) · [选择车站](screenshots/search.png)

### 时刻表与地图精度

v0.0.10 内置 **682 个选站点**和 **7,746 趟列车**。时刻表按 2026-12-23 始发日期筛选，车次号、列车标识、始发站、终到站及站数已与 12306 公开查询结果核对。中间停站和时间来自 [Chinese Railway GTFS](https://github.com/wensimehrp/chinese-railway-gtfs/releases/tag/gtfs-20261222-084124)。收录范围有限，实际开行和余票请通过应用内「查 12306」或 [铁路 12306](https://kyfw.12306.cn/otn/leftTicket/init) 确认。

应用沿 OpenStreetMap 铁路网在可定位的经停站间分段寻路，无法分段时尝试在起终站间直接寻路。列车位置由专注进度和轨迹长度推算，可能与实际运营线路及里程有差异。应用不提供实时列车定位、出行导航或购票服务。

## 安装与校验

从上方下载 APK，在 Android 上打开并按系统提示安装。使用同一测试签名的 v0.0.5 可直接覆盖升级。自行编译的 APK 可能使用不同签名，卸载应用会清除本地记录。

可在 macOS 上运行以下命令核对下载文件，Linux 可使用 `sha256sum`。

```sh
shasum -a 256 FocusTrain-0.0.10-preview.apk
```

v0.0.10 的 SHA-256 校验值为 `10b90e1c516fe6de5e36023df15f3722b727ebb20ba03d4cad278bcdcc45f695`。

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
- **测试**　v0.0.6 通过 34 项 JVM 测试，新增版本排序、Release 附件筛选、分段响应、断点续传和损坏文件检测。Android 16 Pixel 7 模拟器已验证从 v0.0.5 覆盖安装、GitHub 与镜像检查、下载暂停恢复和断网提示。尚未在实体机上验证。
- **更新发布**　应用使用 [GitHub 最新 Release 接口](https://docs.github.com/en/rest/releases/releases#get-the-latest-release)，读取公开的正式 Release 和已上传的 APK。后续沿用三段版本号、同一签名及命名格式，例如 `v0.0.7` 与 `FocusTrain-0.0.7-preview.apk`。APK 必须含有 GitHub 提供的 SHA-256 摘要。后台任务使用 [WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running)。

## 隐私与运行限制

行程、随记、目标与偏好保存在本机。应用不申请定位或相机权限。版本检查和下载需要联网。点击检查后会请求公开版本信息，选择镜像时第三方会收到相应请求。更新过程不向服务器发送旅程或随记。安装包保存在应用私有目录中。主动打开外部链接时，浏览器或目标应用会收到城市搜索关键词或 12306 起终站信息。

计时依赖设备时间，修改系统时间可能影响倒计时。播放环境音时使用媒体前台服务和限定时长的唤醒锁，锁屏仍可播放。系统或耳机切换音频输出时可能打断声音。静音时使用非精确闹钟，后台省电策略可能延后提醒。设备重启或应用被强制停止后，请重新打开应用恢复计时调度。

## 工程导航

| 目录 | 内容 |
|---|---|
| [应用源码](app/src/main/java/cn/focustrain/journey) | Compose 界面、旅程状态、音频、地图和小组件 |
| [单元测试](app/src/test/java/cn/focustrain/journey) | 时刻表、计时、投影、路网、城市、音频和更新测试 |
| [离线资源](app/src/main/assets) | 站表、时刻表、铁路图、地图背景和地形 |
| [路网工具](tools/network/README.md) | 生成和验证铁路网络及地图图层 |
| [时刻表工具](tools/timetable/README.md) | 车次核对规则、跨夜处理与资源生成 |
| [城市映射工具](tools/cities/README.md) | 生成小红书搜索使用的车站到城市对照表 |

## 数据来源与资源

- 时刻表由 Jeremy Gao（wensimehrp）的 [Chinese Railway GTFS](https://github.com/wensimehrp/chinese-railway-gtfs) 筛选、校正和转换，按 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 提供。
- 铁路图 `graph0.bin` 与地图图层 `context.atlas` 来自 OSM France 的中国区数据提取，© [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，按 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。
- iOS FocusTrain 的原始站表留在 [data/TrainStations_Complete.json](data/TrainStations_Complete.json)。原表 687 条记录中有 5 条重复，Android 版按站名去重并修正部分城市归属，生成 326 个城市或地区、682 个选站点。原 iOS 文件没有修改。
- `app/src/main/assets/stations.tsv` 各列为站名、电报码、城市、省份、拼音、简拼、纬度、经度、估算标记。626 站按站名匹配 [Chinese Railway GTFS 的站点快照](https://github.com/wensimehrp/chinese-railway-gtfs/releases/tag/gtfs-20261221-054817)，另 54 站补充公开坐标。渭南南和庆阳山使用区域中心估算。详见[补充坐标来源](data/补充坐标来源.md)。
- `points.tsv` 为上述 GTFS 的 3,289 个沿途参考点。站点位置数据 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，相关数据库按 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。两份 TSV 均随源代码提供。
- 区域中心参考 [city-geo](https://github.com/88250/city-geo)，随附 [MulanPSL-2.0](data/MulanPSL-2.0.txt)。`terrain.bin` 是从 [Natural Earth](https://www.naturalearthdata.com/) 公有领域陆地、湖泊、河流矢量数据裁剪并按二进制增量编码得到的离线几何数据。
- [离线城市表](app/src/main/assets/cities.tsv) 覆盖 3,345 个不同站名，优先采用 [12306 车站表](https://kyfw.12306.cn/otn/resources/js/framework/station_name.js) 的城市字段。其余使用已有站表和 [DataV 城市边界](https://geo.datav.aliyun.com/areas_v3/bound/100000_full_city.json) 估算，边界附近可能有偏差。
- 首页列车插画为本项目生成。环境音由 [Soundscape](app/src/main/java/cn/focustrain/journey/Soundscape.kt) 实时生成 48 kHz 立体声 PCM，通过 [AudioTrack](https://developer.android.com/reference/android/media/AudioTrack) 流式播放。图标使用 Material Icons 及工程内矢量资源。
