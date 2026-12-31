# 离线路网制作

Android 构建直接读取 app/src/main/assets 下的 graph0.bin 和 context.atlas，不需要下载原始地图。所有图的终端数组按 stations.tsv 的行序索引。如果改变站序或坐标，请重新生成这两份文件。

数据为 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，来自 [OSM France 中国区提取](https://download.openstreetmap.fr/extracts/asia/)，派生数据库按 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。本次使用 2026-12-21 版本 china.osm.pbf，镜像提供的文件校验值为 0bf8f0f2c9351bfa651ef38f3bd95c4d。latest 链接会更新，不同时间下载的结果可能不同。

## 重新生成

在 macOS 或 Linux 上准备 Python 3、支持 C++17 的编译器、约 10 GB 临时空间及充足内存。下面的命令从工程根目录开始。Python 依赖仅用于制作或验证图数据。

```sh
mkdir -p build/network
cp tools/network/*.py tools/network/*.cpp app/src/main/assets/stations.tsv build/network/
cd build/network
python3 -m venv env
env/bin/pip install osmium==4.4.0 scipy numpy
curl -fL --retry 5 -C - -o china.osm.pbf https://download.openstreetmap.fr/extracts/asia/china-latest.osm.pbf
env/bin/python extract.py china.osm.pbf
c++ -O3 -std=c++17 build.cpp -o build
c++ -O3 -std=c++17 layer.cpp -o layer
for kind in 0 1 2; do ./build "$kind" >"graph$kind.bin" || exit 1; done
./layer >context.atlas.raw
env/bin/python pack_atlas.py context.atlas.raw context.atlas
env/bin/python validate.py
cp graph0.bin context.atlas ../../app/src/main/assets/
cd ../..
./gradlew testDebugUnitTest
```

## 数据与寻路约定

- 使用 WGS84。保留 OSM 节点编号，共用节点才允许转接，立交桥的平面相交不会被自动连接。站点吸附到可用网络的附近节点，标记为区域估算的站点不参与匹配。
- 图 0 只保留 railway=rail，优先高速线，降低货运设施与场站侧线优先级。铁路按双向地理连通计算。各车次共用铁路网，按可用经停站分段寻路，不模拟信号调度。
- 图 1 和图 2 仅用于历史数据验证，不随 0.0.3 打包。图 1 使用分级公路，优先快速干道。图 2 对摩托车和自行车共用，去除 motorway、motorroad=yes 以及明确禁止其中任一通行的道路。保留站点周边的三级道路、相应连接道和主要单行方向。未覆盖全部地方限行、转向限制或实时封路，不能用于出行导航。
- 制作时排除无效坐标和异常跳段。公路站点仅匹配到较大的强连通分量，避免选择不能进出的小段。三个网络都计算全部可达站对的加权最短路径，保留经过的边。合并仅能直通的节点后，对铁路和公路折线分别按约 12 米、28 米容差简化。图边带双向或单向标记、寻路代价和经纬度增量。context.atlas 是按半度分区的周边铁路和主干路背景层。
- 手机上用 Dijkstra 选出连续图边，按行驶方向还原每一段几何。按车次用时取自离线时刻表。展示里程来自轨迹折线上各段球面距离之和，区别于寻路权重。当前位置按累计里程二分定位并在所在的小段内插值。附近站以到折线的最短距离和在途里程筛选，仅展示部分沿线参考点。
- validate.py 对所有图边核对端点一致性，统计有向连通站对、未匹配站和独立分量。NetworkTest 直接读取 APK 使用的二进制资源验证主要线路。
