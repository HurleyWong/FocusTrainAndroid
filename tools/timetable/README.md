# 离线列车时刻表

时刻表取自 Jeremy Gao (wensimehrp) 的 [Chinese Railway GTFS 20261222](https://github.com/wensimehrp/chinese-railway-gtfs/releases/tag/gtfs-20261222-084124)，按 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 提供。应用将其筛选、核对和转换为 services.tsv，并按同名站校正 stations.tsv 的电报码。地图数据另见主 README。

使用 [12306 车次查询示例](https://search.12306.cn/search/v1/train/search?keyword=G7541&date=20261223) 的公开结果，匹配始发日期、车次号、内部 train_no、始发站、终到站和总站数。中间停站与具体时刻来自 GTFS。仅保留当天开行且至少两站可选的车次。筛选可能遗漏车次。没有逐站核验售票限制、余票、临时停运或调图。跨夜列车以始发日为准。实际出行请查询 [12306](https://kyfw.12306.cn/otn/leftTicket/init)。

在解压 GTFS 的目录下准备 checked/*.json，内容是当日车次查询返回的 JSON，data 为匹配的车次列表。运行 python3 /工程绝对路径/tools/timetable/build.py 20261223。普通 Android 构建直接使用已附带的 assets，无需查询或下载。

services.tsv 首行是始发日期，其余每行依次是车次、列车标识、按顺序排列的各站。各站保存站名、到达分钟和发车分钟，跨日超过 1440。始发站和终点站无效的占位时间取本站有效时间。跨午夜停站若到时被归入发车日，且前站时间验证通过，则将到时归入前一天。构建器排除其余时序异常记录。
