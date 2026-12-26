# 沿途探索的城市对照表

[离线城市表](../../app/src/main/assets/cities.tsv) 每行包含车站名称和所在城市，以制表符分隔。应用用它查找小红书关键词，同一城市下的站点按行程顺序合并。城市名称按铁路数据中的地区口径处理，自治州或县级市可能使用当地简称。

## 重新生成

使用 Python 3.10 或更新版本和 Shapely 2.x。下载 [12306 车站表](https://kyfw.12306.cn/otn/resources/js/framework/station_name.js) 和 [DataV 城市边界](https://geo.datav.aliyun.com/areas_v3/bound/100000_full_city.json)，在仓库根目录执行以下命令。原始输入文件留在仓库外。

```sh
python3 tools/cities/build.py /path/to/station_name.js /path/to/100000_full_city.json
./gradlew testDebugUnitTest --tests '*CityIndexTest'
```

脚本合并已有的选站表、沿线参考点及全部列车经停站。优先匹配 12306 车站表的第八个字段，其次使用已有选站表的城市。其余站点依据参考坐标和城市边界做空间匹配。距离最近边界超过 0.005 度且不在城市范围内的点需人工复核。边界附近和有坐标偏差的地点可能归错城市。

v0.0.5 共覆盖 3,345 个不同站名，其中 2,998 条来自 12306，4 条来自已有选站表，343 条通过坐标匹配。上游站表和区划会更新，重新生成后请复核差异。
