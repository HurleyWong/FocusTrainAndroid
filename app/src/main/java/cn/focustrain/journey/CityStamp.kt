package cn.focustrain.journey

import android.graphics.Canvas as NativeCanvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path as NativePath
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val STAMP_MONO_BOLD: Typeface by lazy { Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
private val STAMP_SANS_BOLD: Typeface by lazy { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

enum class StampShape {
    CIRCLE_DOUBLE,
    OCTAGON,
    SHIELD_ARCH,
    POSTAGE_TICKET,
    HEXAGON,
    SEAL_SQUARE,
}

enum class StampRim {
    DOUBLE_LINE,
    DOTTED_RING,
    NOTCHED_CORNER,
    STAR_DIVIDERS,
    WAVE_CREST,
}

enum class StampEmblem {
    TEMPLE_OF_HEAVEN,
    ORIENTAL_PEARL,
    THREE_POOLS_MOON,
    GARDEN_MOON_GATE,
    PANDA_BAMBOO,
    MOUNTAIN_BRIDGE,
    WILD_GOOSE_PAGODA,
    CITY_WALL_GATE,
    CANTON_TOWER,
    MODERN_SPIRE,
    YELLOW_CRANE_TOWER,
    PAVILION_MAPLE,
    FERRIS_WHEEL,
    ZHANQIAO_PIER,
    PIANO_ISLAND_WAVE,
    SOPHIA_SNOWFLAKE,
    PALM_SUNSET,
    KARST_PEAKS_BOAT,
    POTALA_PALACE,
    THREE_PAGODAS,
    BRONZE_DING,
    LOTUS_SPRING,
    LIGHTHOUSE_SAIL,
    IRON_BRIDGE_RIVER,
    SILK_ROAD_CRESCENT,
    JIAXIU_PAVILION,
    HORSE_HEAD_WALL,
    WOODEN_PAGODA,
    GREAT_WALL_PASS,
    JIANGNAN_ARCH_BRIDGE,
    PORCELAIN_VASE,
    PRAIRIE_YURT,
    SNOW_PINE_LAKE,
    MISTY_PEAKS,
    HIBISCUS_BLOSSOM,
    HIGH_SPEED_VIADUCT,
}

/** Curated traditional Chinese stamp ink-pad colors, tuned for crisp legibility in day and night. */
enum class StampInk(val dayArgb: Int, val nightArgb: Int, val label: String) {
    CINNABAR(0xFFC0392B.toInt(), 0xFFF27366.toInt(), "朱砂红"),
    INDIGO(0xFF1D568A.toInt(), 0xFF6BB0EE.toInt(), "靛青蓝"),
    CELADON(0xFF1A756A.toInt(), 0xFF56C9BA.toInt(), "石青黛"),
    PINE_INK(0xFF2B313B.toInt(), 0xFFD0D8E4.toInt(), "松烟墨"),
    OCHRE(0xFFB36020.toInt(), 0xFFEC9E58.toInt(), "赭石金"),
    PLUM(0xFF6A3D9A.toInt(), 0xFFB892EE.toInt(), "绛紫霞"),
    BAMBOO(0xFF276E46.toInt(), 0xFF65C78C.toInt(), "松柏翠"),
    CORAL(0xFFC74658.toInt(), 0xFFF47E8E.toInt(), "珊瑚红"),
    TIBETAN(0xFFA63A2A.toInt(), 0xFFEA7A68.toInt(), "藏红赭"),
    GLACIER(0xFF33578A.toInt(), 0xFF82ABE6.toInt(), "霁蓝霜"),
    ;

    fun argb(night: Boolean): Int = if (night) nightArgb else dayArgb

    fun color(night: Boolean): Color = Color(argb(night))
}

data class CityStampSpec(
    val displayName: String,
    val epithet: String,
    val landmarkTitle: String,
    val shape: StampShape,
    val rim: StampRim,
    val emblem: StampEmblem,
    val ink: StampInk,
    val tiltDegrees: Float,
)

private data class CuratedCity(
    val epithet: String,
    val landmarkTitle: String,
    val shape: StampShape,
    val rim: StampRim,
    val emblem: StampEmblem,
    val ink: StampInk,
)

private val CURATED_CITIES: Map<String, CuratedCity> =
    mapOf(
        // 直辖市
        "北京" to CuratedCity("京华", "天坛 · 祈年殿", StampShape.OCTAGON, StampRim.STAR_DIVIDERS, StampEmblem.TEMPLE_OF_HEAVEN, StampInk.CINNABAR),
        "上海" to CuratedCity("申城", "陆家嘴 · 东方明珠", StampShape.SHIELD_ARCH, StampRim.DOUBLE_LINE, StampEmblem.ORIENTAL_PEARL, StampInk.INDIGO),
        "天津" to CuratedCity("津门", "海河 · 天津之眼", StampShape.CIRCLE_DOUBLE, StampRim.DOTTED_RING, StampEmblem.FERRIS_WHEEL, StampInk.INDIGO),
        "重庆" to CuratedCity("山城", "嘉陵 · 吊脚楼与江桥", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.MOUNTAIN_BRIDGE, StampInk.CINNABAR),
        // 浙江
        "杭州" to CuratedCity("钱塘", "西湖 · 三潭印月", StampShape.SHIELD_ARCH, StampRim.WAVE_CREST, StampEmblem.THREE_POOLS_MOON, StampInk.CELADON),
        "宁波" to CuratedCity("甬城", "东海 · 港城灯塔", StampShape.POSTAGE_TICKET, StampRim.DOUBLE_LINE, StampEmblem.LIGHTHOUSE_SAIL, StampInk.INDIGO),
        "嘉兴" to CuratedCity("禾城", "江南 · 水乡石桥", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.JIANGNAN_ARCH_BRIDGE, StampInk.CELADON),
        "绍兴" to CuratedCity("越州", "水乡 · 拱桥乌篷", StampShape.SEAL_SQUARE, StampRim.DOUBLE_LINE, StampEmblem.JIANGNAN_ARCH_BRIDGE, StampInk.PINE_INK),
        "湖州" to CuratedCity("苕溪", "太湖 · 江南月门", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.GARDEN_MOON_GATE, StampInk.CELADON),
        "温州" to CuratedCity("瓯越", "雁荡 · 沧海孤帆", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.LIGHTHOUSE_SAIL, StampInk.GLACIER),
        "舟山" to CuratedCity("千岛", "东海 · 普陀灯塔", StampShape.POSTAGE_TICKET, StampRim.DOTTED_RING, StampEmblem.LIGHTHOUSE_SAIL, StampInk.INDIGO),
        "金华" to CuratedCity("婺州", "双龙 · 江南徽韵", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.HORSE_HEAD_WALL, StampInk.BAMBOO),
        "台州" to CuratedCity("台岳", "天台 · 山海奇峰", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.MISTY_PEAKS, StampInk.CELADON),
        "丽水" to CuratedCity("处州", "仙都 · 烟雨孤峰", StampShape.HEXAGON, StampRim.DOUBLE_LINE, StampEmblem.MISTY_PEAKS, StampInk.BAMBOO),
        // 江苏
        "南京" to CuratedCity("金陵", "秦淮 · 中华古城门", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.CITY_WALL_GATE, StampInk.PLUM),
        "苏州" to CuratedCity("姑苏", "园林 · 漏窗月洞门", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.GARDEN_MOON_GATE, StampInk.CELADON),
        "无锡" to CuratedCity("梁溪", "太湖 · 清名石拱桥", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.JIANGNAN_ARCH_BRIDGE, StampInk.CELADON),
        "扬州" to CuratedCity("广陵", "瘦西湖 · 五亭水桥", StampShape.SEAL_SQUARE, StampRim.WAVE_CREST, StampEmblem.JIANGNAN_ARCH_BRIDGE, StampInk.INDIGO),
        "常州" to CuratedCity("龙城", "运河 · 天宁宝塔", StampShape.OCTAGON, StampRim.DOUBLE_LINE, StampEmblem.WOODEN_PAGODA, StampInk.PLUM),
        "徐州" to CuratedCity("彭城", "两汉 · 楚风城阙", StampShape.OCTAGON, StampRim.STAR_DIVIDERS, StampEmblem.CITY_WALL_GATE, StampInk.OCHRE),
        "南通" to CuratedCity("江海", "狼山 · 江海扬帆", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.LIGHTHOUSE_SAIL, StampInk.INDIGO),
        "连云港" to CuratedCity("港城", "花果山 · 东海灯塔", StampShape.POSTAGE_TICKET, StampRim.DOTTED_RING, StampEmblem.LIGHTHOUSE_SAIL, StampInk.GLACIER),
        "镇江" to CuratedCity("京口", "金山 · 临江古塔", StampShape.SHIELD_ARCH, StampRim.WAVE_CREST, StampEmblem.WILD_GOOSE_PAGODA, StampInk.CELADON),
        // 广东
        "广州" to CuratedCity("羊城", "珠江 · 小蛮腰塔", StampShape.SHIELD_ARCH, StampRim.STAR_DIVIDERS, StampEmblem.CANTON_TOWER, StampInk.PLUM),
        "深圳" to CuratedCity("鹏城", "湾区 · 摩天塔尖", StampShape.POSTAGE_TICKET, StampRim.DOUBLE_LINE, StampEmblem.MODERN_SPIRE, StampInk.INDIGO),
        "珠海" to CuratedCity("百岛", "情侣路 · 海岸灯塔", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.LIGHTHOUSE_SAIL, StampInk.CELADON),
        "佛山" to CuratedCity("禅城", "岭南 · 祖庙飞檐", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.PAVILION_MAPLE, StampInk.CINNABAR),
        "东莞" to CuratedCity("莞邑", "松山湖 · 现代枢纽", StampShape.POSTAGE_TICKET, StampRim.DOTTED_RING, StampEmblem.HIGH_SPEED_VIADUCT, StampInk.INDIGO),
        "汕头" to CuratedCity("鮀城", "南澳 · 碧海落日", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.PALM_SUNSET, StampInk.CORAL),
        "潮州" to CuratedCity("凤城", "广济 · 工夫青瓷", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.PORCELAIN_VASE, StampInk.CELADON),
        "湛江" to CuratedCity("港城", "雷州 · 椰风海韵", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.PALM_SUNSET, StampInk.INDIGO),
        "惠州" to CuratedCity("鹅城", "西湖 · 岭南亭影", StampShape.SHIELD_ARCH, StampRim.WAVE_CREST, StampEmblem.THREE_POOLS_MOON, StampInk.BAMBOO),
        "中山" to CuratedCity("香山", "岐江 · 岭南花韵", StampShape.CIRCLE_DOUBLE, StampRim.DOTTED_RING, StampEmblem.HIBISCUS_BLOSSOM, StampInk.CORAL),
        // 四川
        "成都" to CuratedCity("蓉城", "天府 · 翠竹大熊猫", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.PANDA_BAMBOO, StampInk.CINNABAR),
        "乐山" to CuratedCity("嘉州", "峨眉 · 灵山云峰", StampShape.HEXAGON, StampRim.DOUBLE_LINE, StampEmblem.MISTY_PEAKS, StampInk.BAMBOO),
        "宜宾" to CuratedCity("戎州", "蜀南 · 翠竹江汇", StampShape.SEAL_SQUARE, StampRim.WAVE_CREST, StampEmblem.PANDA_BAMBOO, StampInk.BAMBOO),
        "绵阳" to CuratedCity("涪城", "越王楼 · 剑门青峰", StampShape.SHIELD_ARCH, StampRim.DOUBLE_LINE, StampEmblem.YELLOW_CRANE_TOWER, StampInk.GLACIER),
        "德阳" to CuratedCity("旌城", "三星堆 · 古蜀青铜", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.BRONZE_DING, StampInk.OCHRE),
        "眉山" to CuratedCity("眉州", "三苏祠 · 翠竹亭台", StampShape.SEAL_SQUARE, StampRim.DOUBLE_LINE, StampEmblem.PAVILION_MAPLE, StampInk.BAMBOO),
        // 陕西
        "西安" to CuratedCity("长安", "古都 · 大雁塔影", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.WILD_GOOSE_PAGODA, StampInk.OCHRE),
        "咸阳" to CuratedCity("秦都", "渭水 · 秦汉城阙", StampShape.OCTAGON, StampRim.DOUBLE_LINE, StampEmblem.CITY_WALL_GATE, StampInk.CINNABAR),
        "延安" to CuratedCity("圣地", "宝塔山 · 岭上古塔", StampShape.SHIELD_ARCH, StampRim.STAR_DIVIDERS, StampEmblem.WILD_GOOSE_PAGODA, StampInk.CINNABAR),
        "宝鸡" to CuratedCity("陈仓", "周原 · 青铜重鼎", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.BRONZE_DING, StampInk.OCHRE),
        // 湖北 & 湖南
        "武汉" to CuratedCity("江城", "蛇山 · 黄鹤飞檐", StampShape.SHIELD_ARCH, StampRim.WAVE_CREST, StampEmblem.YELLOW_CRANE_TOWER, StampInk.PLUM),
        "宜昌" to CuratedCity("峡江", "三峡 · 高峡奇峰", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.MISTY_PEAKS, StampInk.BAMBOO),
        "襄阳" to CuratedCity("襄樊", "汉水 · 古城箭楼", StampShape.OCTAGON, StampRim.DOUBLE_LINE, StampEmblem.CITY_WALL_GATE, StampInk.PINE_INK),
        "荆州" to CuratedCity("江陵", "楚都 · 宾阳城楼", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.CITY_WALL_GATE, StampInk.CINNABAR),
        "长沙" to CuratedCity("星城", "岳麓 · 爱晚秋亭", StampShape.SEAL_SQUARE, StampRim.STAR_DIVIDERS, StampEmblem.PAVILION_MAPLE, StampInk.CINNABAR),
        "张家界" to CuratedCity("奇峰", "武陵源 · 仙柱云海", StampShape.HEXAGON, StampRim.DOUBLE_LINE, StampEmblem.MISTY_PEAKS, StampInk.BAMBOO),
        "岳阳" to CuratedCity("巴陵", "洞庭 · 岳阳名楼", StampShape.SHIELD_ARCH, StampRim.WAVE_CREST, StampEmblem.YELLOW_CRANE_TOWER, StampInk.INDIGO),
        "衡阳" to CuratedCity("雁城", "南岳 · 衡山云岳", StampShape.HEXAGON, StampRim.DOUBLE_LINE, StampEmblem.MISTY_PEAKS, StampInk.CINNABAR),
        // 福建
        "厦门" to CuratedCity("鹭岛", "鼓浪屿 · 琴键海浪", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.PIANO_ISLAND_WAVE, StampInk.CORAL),
        "福州" to CuratedCity("榕城", "三坊七巷 · 闽韵花窗", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.HIBISCUS_BLOSSOM, StampInk.CORAL),
        "泉州" to CuratedCity("刺桐", "海丝 · 德化青瓷", StampShape.OCTAGON, StampRim.WAVE_CREST, StampEmblem.PORCELAIN_VASE, StampInk.CINNABAR),
        "南平" to CuratedCity("武夷", "九曲溪 · 丹霞碧峰", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.KARST_PEAKS_BOAT, StampInk.BAMBOO),
        // 山东
        "青岛" to CuratedCity("琴岛", "前海 · 栈桥回澜阁", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.ZHANQIAO_PIER, StampInk.INDIGO),
        "济南" to CuratedCity("泉城", "天下第一 · 趵突涌泉", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.LOTUS_SPRING, StampInk.CELADON),
        "烟台" to CuratedCity("港城", "蓬莱 · 碧海灯塔", StampShape.POSTAGE_TICKET, StampRim.DOTTED_RING, StampEmblem.LIGHTHOUSE_SAIL, StampInk.INDIGO),
        "威海" to CuratedCity("威海卫", "刘公岛 · 海岸白帆", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.LIGHTHOUSE_SAIL, StampInk.GLACIER),
        "泰安" to CuratedCity("岱宗", "五岳独尊 · 泰山云峰", StampShape.HEXAGON, StampRim.STAR_DIVIDERS, StampEmblem.MISTY_PEAKS, StampInk.PINE_INK),
        "济宁" to CuratedCity("孔孟", "曲阜 · 礼乐古阙", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.CITY_WALL_GATE, StampInk.OCHRE),
        "淄博" to CuratedCity("齐都", "海岱 · 琉璃青瓷", StampShape.SEAL_SQUARE, StampRim.DOUBLE_LINE, StampEmblem.PORCELAIN_VASE, StampInk.OCHRE),
        // 河南
        "郑州" to CuratedCity("绿城", "商都 · 中原重鼎", StampShape.OCTAGON, StampRim.STAR_DIVIDERS, StampEmblem.BRONZE_DING, StampInk.OCHRE),
        "洛阳" to CuratedCity("神都", "伊阙 · 牡丹花韵", StampShape.OCTAGON, StampRim.DOTTED_RING, StampEmblem.HIBISCUS_BLOSSOM, StampInk.CINNABAR),
        "开封" to CuratedCity("汴京", "宋韵 · 铁塔古城", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.WILD_GOOSE_PAGODA, StampInk.OCHRE),
        "安阳" to CuratedCity("殷都", "殷墟 · 司母戊鼎", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.BRONZE_DING, StampInk.PINE_INK),
        // 安徽 & 江西
        "合肥" to CuratedCity("庐州", "徽韵 · 粉墙马头", StampShape.SEAL_SQUARE, StampRim.DOUBLE_LINE, StampEmblem.HORSE_HEAD_WALL, StampInk.PINE_INK),
        "黄山" to CuratedCity("徽州", "奇松云海 · 徽派马头墙", StampShape.HEXAGON, StampRim.NOTCHED_CORNER, StampEmblem.HORSE_HEAD_WALL, StampInk.BAMBOO),
        "芜湖" to CuratedCity("江城", "鸠兹 · 徽墙江帆", StampShape.SEAL_SQUARE, StampRim.WAVE_CREST, StampEmblem.HORSE_HEAD_WALL, StampInk.CELADON),
        "南昌" to CuratedCity("洪都", "赣江 · 滕王飞阁", StampShape.SHIELD_ARCH, StampRim.STAR_DIVIDERS, StampEmblem.YELLOW_CRANE_TOWER, StampInk.CINNABAR),
        "景德镇" to CuratedCity("瓷都", "昌南 · 青花梅瓶", StampShape.SEAL_SQUARE, StampRim.DOTTED_RING, StampEmblem.PORCELAIN_VASE, StampInk.INDIGO),
        "九江" to CuratedCity("浔阳", "庐山 · 云海双峰", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.MISTY_PEAKS, StampInk.CELADON),
        "上饶" to CuratedCity("饶州", "婺源 · 徽墙三清", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.HORSE_HEAD_WALL, StampInk.BAMBOO),
        // 云南 & 广西 & 贵州 & 海南
        "昆明" to CuratedCity("春城", "滇池 · 山茶花韵", StampShape.CIRCLE_DOUBLE, StampRim.DOTTED_RING, StampEmblem.HIBISCUS_BLOSSOM, StampInk.CELADON),
        "大理" to CuratedCity("苍洱", "苍山 · 崇圣三塔", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.THREE_PAGODAS, StampInk.INDIGO),
        "丽江" to CuratedCity("玉龙", "雪山 · 古城三塔", StampShape.HEXAGON, StampRim.STAR_DIVIDERS, StampEmblem.THREE_PAGODAS, StampInk.GLACIER),
        "西双版纳" to CuratedCity("雨林", "澜沧 · 椰风暖阳", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.PALM_SUNSET, StampInk.BAMBOO),
        "桂林" to CuratedCity("漓江", "山水甲天下 · 喀斯特竹筏", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.KARST_PEAKS_BOAT, StampInk.CELADON),
        "南宁" to CuratedCity("邕城", "绿城 · 朱槿花开", StampShape.CIRCLE_DOUBLE, StampRim.DOTTED_RING, StampEmblem.HIBISCUS_BLOSSOM, StampInk.BAMBOO),
        "北海" to CuratedCity("珠城", "银滩 · 椰影落日", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.PALM_SUNSET, StampInk.CORAL),
        "柳州" to CuratedCity("龙城", "柳江 · 峰林烟水", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.KARST_PEAKS_BOAT, StampInk.BAMBOO),
        "贵阳" to CuratedCity("筑城", "南明河 · 甲秀飞楼", StampShape.SHIELD_ARCH, StampRim.WAVE_CREST, StampEmblem.JIAXIU_PAVILION, StampInk.BAMBOO),
        "遵义" to CuratedCity("黔北", "赤水 · 苍山翠阁", StampShape.SHIELD_ARCH, StampRim.STAR_DIVIDERS, StampEmblem.JIAXIU_PAVILION, StampInk.CINNABAR),
        "安顺" to CuratedCity("瀑乡", "黄果树 · 喀斯特峰", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.KARST_PEAKS_BOAT, StampInk.CELADON),
        "三亚" to CuratedCity("鹿城", "天涯海角 · 椰林落日", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.PALM_SUNSET, StampInk.CORAL),
        "海口" to CuratedCity("椰城", "琼州 · 椰海帆影", StampShape.POSTAGE_TICKET, StampRim.DOTTED_RING, StampEmblem.PALM_SUNSET, StampInk.CELADON),
        // 东北
        "哈尔滨" to CuratedCity("冰城", "索菲亚穹顶 · 六瓣冰晶", StampShape.HEXAGON, StampRim.STAR_DIVIDERS, StampEmblem.SOPHIA_SNOWFLAKE, StampInk.GLACIER),
        "长春" to CuratedCity("北国", "净月 · 林海雪松", StampShape.HEXAGON, StampRim.DOUBLE_LINE, StampEmblem.SNOW_PINE_LAKE, StampInk.PINE_INK),
        "吉林" to CuratedCity("江城", "松花江 · 雾凇雪湖", StampShape.HEXAGON, StampRim.DOTTED_RING, StampEmblem.SNOW_PINE_LAKE, StampInk.GLACIER),
        "延边" to CuratedCity("长白", "天池 · 雪峰松林", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.SNOW_PINE_LAKE, StampInk.GLACIER),
        "沈阳" to CuratedCity("盛京", "故宫 · 大政八角阙", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.TEMPLE_OF_HEAVEN, StampInk.PINE_INK),
        "大连" to CuratedCity("滨城", "星海 · 港湾灯塔", StampShape.POSTAGE_TICKET, StampRim.WAVE_CREST, StampEmblem.LIGHTHOUSE_SAIL, StampInk.INDIGO),
        "丹东" to CuratedCity("鸭绿", "江城 · 跨江铁桥", StampShape.POSTAGE_TICKET, StampRim.DOUBLE_LINE, StampEmblem.IRON_BRIDGE_RIVER, StampInk.GLACIER),
        // 华北 & 山西
        "石家庄" to CuratedCity("燕赵", "正定 · 燕赵关楼", StampShape.OCTAGON, StampRim.DOUBLE_LINE, StampEmblem.GREAT_WALL_PASS, StampInk.PINE_INK),
        "秦皇岛" to CuratedCity("山海", "山海关 · 天下第一关", StampShape.OCTAGON, StampRim.STAR_DIVIDERS, StampEmblem.GREAT_WALL_PASS, StampInk.INDIGO),
        "承德" to CuratedCity("紫塞", "避暑山庄 · 塞外长城", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.GREAT_WALL_PASS, StampInk.OCHRE),
        "张家口" to CuratedCity("雪都", "大境门 · 塞外冰峰", StampShape.HEXAGON, StampRim.STAR_DIVIDERS, StampEmblem.SOPHIA_SNOWFLAKE, StampInk.GLACIER),
        "保定" to CuratedCity("古城", "直隶 · 古城楼台", StampShape.OCTAGON, StampRim.DOUBLE_LINE, StampEmblem.CITY_WALL_GATE, StampInk.PINE_INK),
        "太原" to CuratedCity("并州", "晋祠 · 双塔古韵", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.WOODEN_PAGODA, StampInk.PINE_INK),
        "大同" to CuratedCity("云中", "云冈 · 古塔恒岳", StampShape.OCTAGON, StampRim.STAR_DIVIDERS, StampEmblem.WOODEN_PAGODA, StampInk.OCHRE),
        "晋中" to CuratedCity("平遥", "古城 · 市楼飞檐", StampShape.SEAL_SQUARE, StampRim.NOTCHED_CORNER, StampEmblem.CITY_WALL_GATE, StampInk.OCHRE),
        // 西北 & 雪域 & 草原
        "兰州" to CuratedCity("金城", "黄河 · 中山铁桥", StampShape.CIRCLE_DOUBLE, StampRim.WAVE_CREST, StampEmblem.IRON_BRIDGE_RIVER, StampInk.OCHRE),
        "酒泉" to CuratedCity("敦煌", "河西 · 丝路新月", StampShape.HEXAGON, StampRim.STAR_DIVIDERS, StampEmblem.SILK_ROAD_CRESCENT, StampInk.OCHRE),
        "嘉峪关" to CuratedCity("雄关", "河西 · 长城西极", StampShape.OCTAGON, StampRim.NOTCHED_CORNER, StampEmblem.GREAT_WALL_PASS, StampInk.OCHRE),
        "张掖" to CuratedCity("甘州", "祁连 · 丹霞新月", StampShape.HEXAGON, StampRim.DOUBLE_LINE, StampEmblem.SILK_ROAD_CRESCENT, StampInk.TIBETAN),
        "天水" to CuratedCity("羲皇", "麦积 · 陇上烟峰", StampShape.SHIELD_ARCH, StampRim.DOUBLE_LINE, StampEmblem.MISTY_PEAKS, StampInk.OCHRE),
        "乌鲁木齐" to CuratedCity("天山", "西域 · 雪峰新月", StampShape.HEXAGON, StampRim.STAR_DIVIDERS, StampEmblem.SILK_ROAD_CRESCENT, StampInk.OCHRE),
        "吐鲁番" to CuratedCity("火洲", "火焰山 · 丝路绿洲", StampShape.HEXAGON, StampRim.DOTTED_RING, StampEmblem.SILK_ROAD_CRESCENT, StampInk.TIBETAN),
        "喀什" to CuratedCity("疏勒", "丝路 · 昆仑新月", StampShape.OCTAGON, StampRim.STAR_DIVIDERS, StampEmblem.SILK_ROAD_CRESCENT, StampInk.OCHRE),
        "拉萨" to CuratedCity("雪域", "日光城 · 布达拉宫", StampShape.SHIELD_ARCH, StampRim.STAR_DIVIDERS, StampEmblem.POTALA_PALACE, StampInk.TIBETAN),
        "林芝" to CuratedCity("藏东", "南迦巴瓦 · 雪域圣殿", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.POTALA_PALACE, StampInk.BAMBOO),
        "日喀则" to CuratedCity("后藏", "珠峰 · 扎什伦布", StampShape.SHIELD_ARCH, StampRim.DOUBLE_LINE, StampEmblem.POTALA_PALACE, StampInk.TIBETAN),
        "西宁" to CuratedCity("夏都", "青海湖 · 雪山碧波", StampShape.HEXAGON, StampRim.WAVE_CREST, StampEmblem.SNOW_PINE_LAKE, StampInk.TIBETAN),
        "银川" to CuratedCity("塞上", "贺兰山 · 塞上江南", StampShape.CIRCLE_DOUBLE, StampRim.STAR_DIVIDERS, StampEmblem.PRAIRIE_YURT, StampInk.OCHRE),
        "中卫" to CuratedCity("沙坡", "黄河 · 大漠星月", StampShape.HEXAGON, StampRim.DOTTED_RING, StampEmblem.SILK_ROAD_CRESCENT, StampInk.OCHRE),
        "呼和浩特" to CuratedCity("青城", "敕勒川 · 草原穹庐", StampShape.CIRCLE_DOUBLE, StampRim.STAR_DIVIDERS, StampEmblem.PRAIRIE_YURT, StampInk.OCHRE),
        "呼伦贝尔" to CuratedCity("北疆", "草原 · 穹庐流云", StampShape.HEXAGON, StampRim.DOTTED_RING, StampEmblem.PRAIRIE_YURT, StampInk.GLACIER),
        "包头" to CuratedCity("鹿城", "阴山 · 塞北穹庐", StampShape.CIRCLE_DOUBLE, StampRim.DOUBLE_LINE, StampEmblem.PRAIRIE_YURT, StampInk.PINE_INK),
        // 港澳及跨境
        "香港" to CuratedCity("香江", "维港 · 天际塔尖", StampShape.POSTAGE_TICKET, StampRim.STAR_DIVIDERS, StampEmblem.MODERN_SPIRE, StampInk.PLUM),
        "澳门" to CuratedCity("濠江", "大三巴 · 港湾灯塔", StampShape.SHIELD_ARCH, StampRim.DOTTED_RING, StampEmblem.LIGHTHOUSE_SAIL, StampInk.CORAL),
        "万象" to CuratedCity("澜沧", "中老铁路 · 塔銮金殿", StampShape.SHIELD_ARCH, StampRim.STAR_DIVIDERS, StampEmblem.THREE_PAGODAS, StampInk.OCHRE),
    )

private data class RegionPool(
    val shortCode: String,
    val tag: String,
    val shapes: List<StampShape>,
    val emblems: List<StampEmblem>,
    val inks: List<StampInk>,
)

private fun regionPool(province: String): RegionPool =
    when {
        province.startsWith("浙江") || province.startsWith("江苏") || province.startsWith("上海") ->
            RegionPool(
                provinceShort(province),
                "江南水韵",
                listOf(StampShape.SEAL_SQUARE, StampShape.SHIELD_ARCH, StampShape.CIRCLE_DOUBLE),
                listOf(StampEmblem.JIANGNAN_ARCH_BRIDGE, StampEmblem.GARDEN_MOON_GATE, StampEmblem.THREE_POOLS_MOON, StampEmblem.PORCELAIN_VASE),
                listOf(StampInk.CELADON, StampInk.INDIGO, StampInk.PINE_INK),
            )
        province.startsWith("广东") || province.startsWith("福建") || province.startsWith("海南") ->
            RegionPool(
                provinceShort(province),
                "山海岭南",
                listOf(StampShape.POSTAGE_TICKET, StampShape.CIRCLE_DOUBLE, StampShape.SHIELD_ARCH),
                listOf(StampEmblem.LIGHTHOUSE_SAIL, StampEmblem.PALM_SUNSET, StampEmblem.HIBISCUS_BLOSSOM, StampEmblem.PIANO_ISLAND_WAVE),
                listOf(StampInk.CORAL, StampInk.INDIGO, StampInk.PLUM, StampInk.CELADON),
            )
        province.startsWith("广西") || province.startsWith("云南") || province.startsWith("贵州") ->
            RegionPool(
                provinceShort(province),
                "云岭山水",
                listOf(StampShape.HEXAGON, StampShape.CIRCLE_DOUBLE, StampShape.SHIELD_ARCH),
                listOf(StampEmblem.KARST_PEAKS_BOAT, StampEmblem.THREE_PAGODAS, StampEmblem.JIAXIU_PAVILION, StampEmblem.HIBISCUS_BLOSSOM),
                listOf(StampInk.BAMBOO, StampInk.CELADON, StampInk.INDIGO, StampInk.CORAL),
            )
        province.startsWith("四川") || province.startsWith("重庆") ->
            RegionPool(
                provinceShort(province),
                "巴蜀山川",
                listOf(StampShape.SEAL_SQUARE, StampShape.HEXAGON, StampShape.SHIELD_ARCH),
                listOf(StampEmblem.PANDA_BAMBOO, StampEmblem.MOUNTAIN_BRIDGE, StampEmblem.MISTY_PEAKS, StampEmblem.PAVILION_MAPLE),
                listOf(StampInk.CINNABAR, StampInk.BAMBOO, StampInk.OCHRE),
            )
        province.startsWith("湖北") || province.startsWith("湖南") || province.startsWith("安徽") || province.startsWith("江西") ->
            RegionPool(
                provinceShort(province),
                "楚湘徽赣",
                listOf(StampShape.SHIELD_ARCH, StampShape.SEAL_SQUARE, StampShape.HEXAGON),
                listOf(StampEmblem.YELLOW_CRANE_TOWER, StampEmblem.HORSE_HEAD_WALL, StampEmblem.PAVILION_MAPLE, StampEmblem.MISTY_PEAKS, StampEmblem.PORCELAIN_VASE),
                listOf(StampInk.PLUM, StampInk.BAMBOO, StampInk.CINNABAR, StampInk.CELADON),
            )
        province.startsWith("黑龙江") || province.startsWith("吉林") || province.startsWith("辽宁") ->
            RegionPool(
                provinceShort(province),
                "白山黑水",
                listOf(StampShape.HEXAGON, StampShape.POSTAGE_TICKET, StampShape.OCTAGON),
                listOf(StampEmblem.SNOW_PINE_LAKE, StampEmblem.SOPHIA_SNOWFLAKE, StampEmblem.LIGHTHOUSE_SAIL, StampEmblem.IRON_BRIDGE_RIVER),
                listOf(StampInk.GLACIER, StampInk.PINE_INK, StampInk.INDIGO),
            )
        province.startsWith("新疆") || province.startsWith("甘肃") || province.startsWith("宁夏") ->
            RegionPool(
                provinceShort(province),
                "丝路河西",
                listOf(StampShape.HEXAGON, StampShape.OCTAGON, StampShape.CIRCLE_DOUBLE),
                listOf(StampEmblem.SILK_ROAD_CRESCENT, StampEmblem.IRON_BRIDGE_RIVER, StampEmblem.GREAT_WALL_PASS, StampEmblem.PRAIRIE_YURT),
                listOf(StampInk.OCHRE, StampInk.TIBETAN, StampInk.PINE_INK),
            )
        province.startsWith("西藏") || province.startsWith("青海") ->
            RegionPool(
                provinceShort(province),
                "雪域高原",
                listOf(StampShape.SHIELD_ARCH, StampShape.HEXAGON),
                listOf(StampEmblem.POTALA_PALACE, StampEmblem.SNOW_PINE_LAKE, StampEmblem.MISTY_PEAKS),
                listOf(StampInk.TIBETAN, StampInk.GLACIER, StampInk.OCHRE),
            )
        province.startsWith("内蒙古") ->
            RegionPool(
                provinceShort(province),
                "北疆草原",
                listOf(StampShape.CIRCLE_DOUBLE, StampShape.HEXAGON),
                listOf(StampEmblem.PRAIRIE_YURT, StampEmblem.SNOW_PINE_LAKE, StampEmblem.SILK_ROAD_CRESCENT),
                listOf(StampInk.OCHRE, StampInk.GLACIER, StampInk.BAMBOO),
            )
        province.startsWith("山东") ->
            RegionPool(
                provinceShort(province),
                "齐鲁山海",
                listOf(StampShape.POSTAGE_TICKET, StampShape.OCTAGON, StampShape.CIRCLE_DOUBLE),
                listOf(StampEmblem.ZHANQIAO_PIER, StampEmblem.LOTUS_SPRING, StampEmblem.MISTY_PEAKS, StampEmblem.LIGHTHOUSE_SAIL),
                listOf(StampInk.INDIGO, StampInk.CELADON, StampInk.OCHRE),
            )
        else -> // 河南、陕西、山西、河北、北京、天津及默认高铁枢纽
            RegionPool(
                provinceShort(province),
                "神州古韵",
                listOf(StampShape.OCTAGON, StampShape.CIRCLE_DOUBLE, StampShape.POSTAGE_TICKET),
                listOf(StampEmblem.CITY_WALL_GATE, StampEmblem.WILD_GOOSE_PAGODA, StampEmblem.WOODEN_PAGODA, StampEmblem.GREAT_WALL_PASS, StampEmblem.BRONZE_DING, StampEmblem.HIGH_SPEED_VIADUCT),
                listOf(StampInk.OCHRE, StampInk.CINNABAR, StampInk.PINE_INK, StampInk.INDIGO),
            )
    }

private fun provinceShort(province: String): String =
    when {
        province.startsWith("北京") -> "京"
        province.startsWith("天津") -> "津"
        province.startsWith("上海") -> "沪"
        province.startsWith("重庆") -> "渝"
        province.startsWith("河北") -> "冀"
        province.startsWith("山西") -> "晋"
        province.startsWith("辽宁") -> "辽"
        province.startsWith("吉林") -> "吉"
        province.startsWith("黑龙江") -> "黑"
        province.startsWith("江苏") -> "苏"
        province.startsWith("浙江") -> "浙"
        province.startsWith("安徽") -> "皖"
        province.startsWith("福建") -> "闽"
        province.startsWith("江西") -> "赣"
        province.startsWith("山东") -> "鲁"
        province.startsWith("河南") -> "豫"
        province.startsWith("湖北") -> "鄂"
        province.startsWith("湖南") -> "湘"
        province.startsWith("广东") -> "粤"
        province.startsWith("海南") -> "琼"
        province.startsWith("四川") -> "川"
        province.startsWith("贵州") -> "黔"
        province.startsWith("云南") -> "滇"
        province.startsWith("陕西") -> "陕"
        province.startsWith("甘肃") -> "甘"
        province.startsWith("青海") -> "青"
        province.startsWith("内蒙古") -> "蒙"
        province.startsWith("广西") -> "桂"
        province.startsWith("西藏") -> "藏"
        province.startsWith("宁夏") -> "宁"
        province.startsWith("新疆") -> "新"
        else -> "旅"
    }

private val SUFFIXES =
    listOf(
        "维吾尔自治区",
        "回族自治区",
        "壮族自治区",
        "蒙古族藏族自治州",
        "布依族苗族自治州",
        "苗族侗族自治州",
        "土家族苗族自治州",
        "哈尼族彝族自治州",
        "傣族景颇族自治州",
        "壮族苗族自治州",
        "白族自治州",
        "傣族自治州",
        "彝族自治州",
        "藏族自治州",
        "羌族自治州",
        "朝鲜族自治州",
        "黎族自治县",
        "自治州",
        "地区",
        "林区",
        "市",
        "盟",
        "州",
    )

fun cleanCityName(raw: String): String {
    var s = raw.trim()
    for (suffix in SUFFIXES) {
        if (s.length > suffix.length + 1 && s.endsWith(suffix)) {
            s = s.removeSuffix(suffix)
            break
        }
    }
    return s
}

/** Deterministic FNV-1a 32-bit hash for stable per-city visual variation. */
private fun stableHash(text: String): Int {
    var h = 0x811c9dc5.toInt()
    for (ch in text) {
        h = h xor ch.code
        h *= 0x01000193
    }
    return abs(h)
}

fun cityStampSpec(rawCity: String, province: String = ""): CityStampSpec {
    val clean = cleanCityName(rawCity)
    val h = stableHash(clean)
    val tilt = ((h % 13) - 6) * 0.95f
    CURATED_CITIES[clean]?.let { c ->
        return CityStampSpec(
            displayName = clean,
            epithet = c.epithet,
            landmarkTitle = c.landmarkTitle,
            shape = c.shape,
            rim = c.rim,
            emblem = c.emblem,
            ink = c.ink,
            tiltDegrees = tilt,
        )
    }
    val pool = regionPool(province)
    val rims = StampRim.entries
    val shape = pool.shapes[h % pool.shapes.size]
    val emblem = pool.emblems[(h / 7) % pool.emblems.size]
    val ink = pool.inks[(h / 19) % pool.inks.size]
    val rim = rims[(h / 31) % rims.size]
    val epithet = "${pool.shortCode}印"
    val landmarkTitle =
        if (province.isNotBlank()) "${province.removeSuffix("省").removeSuffix("自治区")} · ${pool.tag}"
        else pool.tag
    return CityStampSpec(
        displayName = clean,
        epithet = epithet,
        landmarkTitle = landmarkTitle,
        shape = shape,
        rim = rim,
        emblem = emblem,
        ink = ink,
        tiltDegrees = tilt,
    )
}

@Composable
fun CityStampView(
    city: String,
    province: String,
    stationCode: String,
    dateLabel: String,
    size: Dp = 108.dp,
    tilted: Boolean = true,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val night = LocalNight.current
    val spec = remember(city, province) { cityStampSpec(city, province) }
    Spacer(
        modifier.size(size).drawWithCache {
            val w = this.size.width.roundToInt().coerceAtLeast(1)
            val h = this.size.height.roundToInt().coerceAtLeast(1)
            val picture = Picture()
            val rec = picture.beginRecording(w, h)
            drawCityStampCanvas(
                canvas = rec,
                cx = this.size.width / 2f,
                cy = this.size.height / 2f,
                diameter = minOf(this.size.width, this.size.height),
                spec = spec,
                stationCode = stationCode,
                dateLabel = dateLabel,
                night = night,
                tilted = tilted,
                compact = compact,
            )
            picture.endRecording()
            onDrawBehind {
                drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPicture(picture) }
            }
        }
    )
}

/**
 * Shared vector stamp renderer on native [android.graphics.Canvas].
 * Used in Compose Footprints gallery, Stamp inspection sheet, Wallet tickets, and exported PNG souvenirs.
 */
fun drawCityStampCanvas(
    canvas: NativeCanvas,
    cx: Float,
    cy: Float,
    diameter: Float,
    spec: CityStampSpec,
    stationCode: String,
    dateLabel: String,
    night: Boolean = false,
    tilted: Boolean = true,
    compact: Boolean = false,
) {
    val inkArgb = spec.ink.argb(night)
    val s = diameter / 216f // normalized coordinate space: -100..+100

    canvas.save()
    canvas.translate(cx, cy)
    if (tilted) canvas.rotate(spec.tiltDegrees)
    canvas.scale(s, s)

    val strokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    val fillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            style = Paint.Style.FILL
        }
    val washPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            alpha = if (night) 28 else 18
            style = Paint.Style.FILL
        }

    // 1. Subtle ink-pad background wash inside the frame
    val outerPath = buildStampFramePath(spec.shape, 93f)
    val innerPath = buildStampFramePath(spec.shape, 83.5f)
    canvas.drawPath(innerPath, washPaint)

    // 2. Outer & inner silhouette frame
    strokePaint.strokeWidth = if (compact) 4.4f else 3.4f
    canvas.drawPath(outerPath, strokePaint)
    strokePaint.strokeWidth = if (compact) 1.8f else 1.35f
    strokePaint.alpha = 215
    canvas.drawPath(innerPath, strokePaint)
    strokePaint.alpha = 255

    // 3. Rim ornamentation
    if (!compact) drawRimAccent(canvas, spec.shape, spec.rim, strokePaint, fillPaint)

    // 4. Top code + epithet strip
    if (!compact) {
        val topText =
            buildString {
                if (stationCode.isNotBlank()) {
                    append(stationCode.uppercase())
                    append(" · ")
                }
                append(spec.epithet)
            }
        val topPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkArgb
                alpha = 225
                typeface = STAMP_MONO_BOLD
                textAlign = Paint.Align.CENTER
                textSize = 11.2f
                letterSpacing = 0.08f
            }
        val topY =
            when (spec.shape) {
                StampShape.HEXAGON -> -46.5f
                StampShape.SHIELD_ARCH -> -47.5f
                else -> -53f
            }
        canvas.drawText(topText, 0f, topY, topPaint)
    }

    // 5. Center distinctive landmark vector emblem
    canvas.save()
    if (compact) {
        canvas.translate(0f, -18f)
        canvas.scale(1.06f, 1.06f)
    } else {
        canvas.translate(0f, -13f)
        canvas.scale(0.95f, 0.95f)
    }
    drawLandmarkEmblem(canvas, spec.emblem, inkArgb, night)
    canvas.restore()

    // 6. Delicate divider lines flanking city name
    val nameY = if (compact) 44f else 44f
    if (!compact) {
        val ruleY = 18.5f
        strokePaint.strokeWidth = 1.15f
        strokePaint.alpha = 150
        canvas.drawLine(-54f, ruleY, -14f, ruleY, strokePaint)
        canvas.drawLine(14f, ruleY, 54f, ruleY, strokePaint)
        // tiny center diamond
        fillPaint.alpha = 200
        val diamond =
            NativePath().apply {
                moveTo(0f, ruleY - 3.2f)
                lineTo(3.2f, ruleY)
                lineTo(0f, ruleY + 3.2f)
                lineTo(-3.2f, ruleY)
                close()
            }
        canvas.drawPath(diamond, fillPaint)
        fillPaint.alpha = 255
        strokePaint.alpha = 255
    }

    // 7. Bold City Name
    val cityText = spec.displayName
    val namePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            typeface = STAMP_SANS_BOLD
            textAlign = Paint.Align.CENTER
            textSize =
                when {
                    compact && cityText.length >= 4 -> 22f
                    compact -> 27f
                    cityText.length >= 5 -> 16.5f
                    cityText.length == 4 -> 19.5f
                    cityText.length == 3 -> 22.5f
                    else -> 25.5f
                }
            letterSpacing = if (cityText.length <= 2) 0.14f else 0.04f
        }
    val maxTextWidth = if (spec.shape == StampShape.HEXAGON) 104f else 124f
    val measured = namePaint.measureText(cityText)
    if (measured > maxTextWidth && measured > 0f) {
        namePaint.textSize = namePaint.textSize * (maxTextWidth / measured)
    }
    canvas.drawText(cityText, 0f, nameY, namePaint)

    // 8. Bottom arrival date (monospace)
    if (!compact && dateLabel.isNotBlank()) {
        val datePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkArgb
                alpha = 210
                typeface = STAMP_MONO_BOLD
                textAlign = Paint.Align.CENTER
                textSize = 10.6f
                letterSpacing = 0.12f
            }
        val dateY =
            when (spec.shape) {
                StampShape.HEXAGON -> 64f
                else -> 67f
            }
        canvas.drawText(dateLabel, 0f, dateY, datePaint)
    }

    canvas.restore()
}

private fun buildStampFramePath(shape: StampShape, r: Float): NativePath {
    val p = NativePath()
    when (shape) {
        StampShape.CIRCLE_DOUBLE -> {
            p.addCircle(0f, 0f, r, NativePath.Direction.CW)
        }
        StampShape.OCTAGON -> {
            val c = r * 0.414f
            p.moveTo(-c, -r)
            p.lineTo(c, -r)
            p.lineTo(r, -c)
            p.lineTo(r, c)
            p.lineTo(c, r)
            p.lineTo(-c, r)
            p.lineTo(-r, c)
            p.lineTo(-r, -c)
            p.close()
        }
        StampShape.HEXAGON -> {
            for (i in 0 until 6) {
                val angle = Math.toRadians(-90.0 + i * 60.0)
                val x = (r * 1.02f * cos(angle)).toFloat()
                val y = (r * 1.02f * sin(angle)).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }
        StampShape.SHIELD_ARCH -> {
            val w = r * 0.88f
            val archTop = -r * 0.96f
            val archRect = RectF(-w, archTop, w, archTop + 2f * w)
            p.arcTo(archRect, 180f, 180f, true)
            p.lineTo(w, r * 0.72f)
            p.quadTo(w, r * 0.90f, w * 0.74f, r * 0.90f)
            p.lineTo(-w * 0.74f, r * 0.90f)
            p.quadTo(-w, r * 0.90f, -w, r * 0.72f)
            p.close()
        }
        StampShape.SEAL_SQUARE -> {
            val b = r * 0.88f
            val corner = r * 0.19f
            p.addRoundRect(RectF(-b, -b, b, b), corner, corner, NativePath.Direction.CW)
        }
        StampShape.POSTAGE_TICKET -> {
            val b = r * 0.90f
            if (r > 88f) {
                // Scalloped postage stamp perforation edge
                val teeth = 7
                val step = (2f * b) / teeth
                val notch = step * 0.28f
                p.moveTo(-b, -b)
                // Top edge
                for (i in 0 until teeth) {
                    val x0 = -b + i * step
                    p.lineTo(x0 + step * 0.25f, -b)
                    p.arcTo(RectF(x0 + step * 0.5f - notch, -b - notch, x0 + step * 0.5f + notch, -b + notch), 180f, -180f)
                    p.lineTo(x0 + step, -b)
                }
                // Right edge
                for (i in 0 until teeth) {
                    val y0 = -b + i * step
                    p.lineTo(b, y0 + step * 0.25f)
                    p.arcTo(RectF(b - notch, y0 + step * 0.5f - notch, b + notch, y0 + step * 0.5f + notch), 270f, -180f)
                    p.lineTo(b, y0 + step)
                }
                // Bottom edge
                for (i in 0 until teeth) {
                    val x0 = b - i * step
                    p.lineTo(x0 - step * 0.25f, b)
                    p.arcTo(RectF(x0 - step * 0.5f - notch, b - notch, x0 - step * 0.5f + notch, b + notch), 0f, -180f)
                    p.lineTo(x0 - step, b)
                }
                // Left edge
                for (i in 0 until teeth) {
                    val y0 = b - i * step
                    p.lineTo(-b, y0 - step * 0.25f)
                    p.arcTo(RectF(-b - notch, y0 - step * 0.5f - notch, -b + notch, y0 - step * 0.5f + notch), 90f, -180f)
                    p.lineTo(-b, y0 - step)
                }
                p.close()
            } else {
                val inner = r * 0.88f
                p.addRoundRect(RectF(-inner, -inner, inner, inner), 6f, 6f, NativePath.Direction.CW)
            }
        }
    }
    return p
}

private fun drawRimAccent(
    canvas: NativeCanvas,
    shape: StampShape,
    rim: StampRim,
    strokePaint: Paint,
    fillPaint: Paint,
) {
    when (rim) {
        StampRim.DOTTED_RING -> {
            if (shape == StampShape.CIRCLE_DOUBLE) {
                val p =
                    Paint(strokePaint).apply {
                        strokeWidth = 1.6f
                        pathEffect = DashPathEffect(floatArrayOf(2.2f, 5.2f), 0f)
                    }
                canvas.drawCircle(0f, 0f, 88.2f, p)
            } else {
                fillPaint.alpha = 185
                for (dx in listOf(-66f, 66f)) {
                    canvas.drawCircle(dx, 0f, 2.3f, fillPaint)
                }
                fillPaint.alpha = 255
            }
        }
        StampRim.STAR_DIVIDERS -> {
            drawMiniStar(canvas, -66f, 18f, 4.4f, fillPaint)
            drawMiniStar(canvas, 66f, 18f, 4.4f, fillPaint)
            if (shape == StampShape.CIRCLE_DOUBLE || shape == StampShape.OCTAGON) {
                drawMiniStar(canvas, 0f, -72.5f, 3.8f, fillPaint)
            }
        }
        StampRim.WAVE_CREST -> {
            val w = NativePath()
            w.moveTo(-22f, 73.5f)
            w.quadTo(-14.5f, 69.5f, -7.2f, 73.5f)
            w.quadTo(0f, 77.5f, 7.2f, 73.5f)
            w.quadTo(14.5f, 69.5f, 22f, 73.5f)
            strokePaint.strokeWidth = 1.4f
            strokePaint.alpha = 175
            canvas.drawPath(w, strokePaint)
            strokePaint.alpha = 255
        }
        StampRim.NOTCHED_CORNER -> {
            fillPaint.alpha = 190
            val pts =
                when (shape) {
                    StampShape.SEAL_SQUARE, StampShape.POSTAGE_TICKET ->
                        listOf(-67f to -67f, 67f to -67f, 67f to 67f, -67f to 67f)
                    else -> listOf(-66f to -14f, 66f to -14f, -66f to 14f, 66f to 14f)
                }
            for ((x, y) in pts) canvas.drawCircle(x, y, 2.1f, fillPaint)
            fillPaint.alpha = 255
        }
        StampRim.DOUBLE_LINE -> {
            fillPaint.alpha = 180
            canvas.drawCircle(-67f, 17.5f, 2.1f, fillPaint)
            canvas.drawCircle(67f, 17.5f, 2.1f, fillPaint)
            fillPaint.alpha = 255
        }
    }
}

private fun drawMiniStar(canvas: NativeCanvas, cx: Float, cy: Float, r: Float, paint: Paint) {
    val path = NativePath()
    for (i in 0 until 10) {
        val rad = if (i % 2 == 0) r else r * 0.44f
        val angle = -PI / 2.0 + i * PI / 5.0
        val x = cx + (rad * cos(angle)).toFloat()
        val y = cy + (rad * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    canvas.drawPath(path, paint)
}

/**
 * Draws each city's bespoke vector landmark emblem inside a normalized bounding box (~ -48..+48 x -28..+26).
 */
private fun drawLandmarkEmblem(
    canvas: NativeCanvas,
    emblem: StampEmblem,
    inkArgb: Int,
    night: Boolean,
) {
    val stroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            style = Paint.Style.STROKE
            strokeWidth = 2.65f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    val thin =
        Paint(stroke).apply {
            strokeWidth = 1.75f
        }
    val fill =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            style = Paint.Style.FILL
        }
    val tint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            alpha = if (night) 72 else 46
            style = Paint.Style.FILL
        }

    fun wave(y: Float, halfW: Float, amp: Float = 2.8f, cycles: Int = 3) {
        val p = NativePath()
        val step = (halfW * 2f) / cycles
        p.moveTo(-halfW, y)
        for (i in 0 until cycles) {
            val x0 = -halfW + i * step
            p.quadTo(x0 + step * 0.25f, y - amp, x0 + step * 0.5f, y)
            p.quadTo(x0 + step * 0.75f, y + amp, x0 + step, y)
        }
        canvas.drawPath(p, thin)
    }

    when (emblem) {
        StampEmblem.TEMPLE_OF_HEAVEN -> {
            // 祈年殿三重檐攒尖顶 + 三层汉白玉台基
            canvas.drawCircle(0f, -25.5f, 2.3f, fill)
            canvas.drawLine(0f, -23.5f, 0f, -19.5f, stroke)
            // 3 tiers of upturned roofs
            val tiers = listOf(Triple(-19.5f, -11.5f, 17f), Triple(-10.5f, -3f, 25f), Triple(-1.5f, 6.5f, 34f))
            tiers.forEachIndexed { idx, (topY, botY, hw) ->
                val topHw = if (idx == 0) 1.5f else hw * 0.54f
                val roof =
                    NativePath().apply {
                        moveTo(-topHw, topY)
                        quadTo(-hw * 0.58f, botY - 1f, -hw, botY - 1.5f)
                        lineTo(hw, botY - 1.5f)
                        quadTo(hw * 0.58f, botY - 1f, topHw, topY)
                        close()
                    }
                canvas.drawPath(roof, tint)
                canvas.drawPath(roof, stroke)
            }
            // Pillars & circular marble terrace base
            for (x in listOf(-17f, -6f, 6f, 17f)) canvas.drawLine(x, 6.5f, x, 14f, thin)
            canvas.drawLine(-28f, 14.5f, 28f, 14.5f, stroke)
            canvas.drawLine(-36f, 19.5f, 36f, 19.5f, stroke)
            canvas.drawLine(-42f, 24f, 42f, 24f, thin)
        }

        StampEmblem.ORIENTAL_PEARL -> {
            // 东方明珠三球塔 + 外滩天际线 + 黄浦江波
            canvas.drawLine(0f, -27.5f, 0f, -16f, stroke)
            canvas.drawCircle(0f, -15f, 3.2f, fill)
            canvas.drawLine(-2.2f, -11.5f, -2.2f, 10f, thin)
            canvas.drawLine(2.2f, -11.5f, 2.2f, 10f, thin)
            // Upper & lower iconic spheres
            canvas.drawCircle(0f, -6.5f, 5.8f, tint)
            canvas.drawCircle(0f, -6.5f, 5.8f, stroke)
            canvas.drawCircle(0f, 9f, 8.2f, tint)
            canvas.drawCircle(0f, 9f, 8.2f, stroke)
            // Splayed tripod base legs
            canvas.drawLine(-6f, 14.5f, -16f, 23f, stroke)
            canvas.drawLine(6f, 14.5f, 16f, 23f, stroke)
            canvas.drawLine(0f, 17.2f, 0f, 23f, thin)
            // Flanking skyline silhouettes
            canvas.drawRect(-34f, 6f, -22f, 22f, tint)
            canvas.drawRect(-34f, 6f, -22f, 22f, thin)
            canvas.drawRect(22f, 2f, 33f, 22f, tint)
            canvas.drawRect(22f, 2f, 33f, 22f, thin)
            canvas.drawLine(27.5f, -5f, 27.5f, 2f, thin)
            wave(24.5f, 40f, 2.2f, 4)
        }

        StampEmblem.THREE_POOLS_MOON -> {
            // 西湖三潭印月石塔 + 明月 + 涟漪
            canvas.drawCircle(24f, -15f, 7.2f, tint)
            canvas.drawCircle(24f, -15f, 7.2f, thin)
            // Center gourd-shaped stone lantern pagoda
            canvas.drawCircle(0f, -21.5f, 2.2f, fill)
            // Conical roof cap
            val cap =
                NativePath().apply {
                    moveTo(0f, -19f)
                    lineTo(-15f, -10f)
                    lineTo(15f, -10f)
                    close()
                }
            canvas.drawPath(cap, tint)
            canvas.drawPath(cap, stroke)
            // Spherical lantern body with moon windows
            canvas.drawCircle(0f, -1f, 9.5f, tint)
            canvas.drawCircle(0f, -1f, 9.5f, stroke)
            canvas.drawCircle(0f, -1f, 2.6f, fill)
            canvas.drawCircle(-5.5f, -1f, 1.5f, fill)
            canvas.drawCircle(5.5f, -1f, 1.5f, fill)
            // Pedestal lotus base
            val base =
                NativePath().apply {
                    moveTo(-12f, 8.5f)
                    lineTo(12f, 8.5f)
                    lineTo(8.5f, 15.5f)
                    lineTo(-8.5f, 15.5f)
                    close()
                }
            canvas.drawPath(base, stroke)
            // Distant mini pagodas left & right
            for (dx in listOf(-28f, 28f)) {
                canvas.drawLine(dx, 9f, dx, 16f, thin)
                canvas.drawCircle(dx, 8f, 3.2f, thin)
            }
            wave(19f, 40f, 2.4f, 4)
            wave(24.5f, 28f, 1.8f, 3)
        }

        StampEmblem.GARDEN_MOON_GATE -> {
            // 苏州园林飞檐花窗 + 月洞门 + 竹枝
            val roof =
                NativePath().apply {
                    moveTo(-38f, -12f)
                    quadTo(-20f, -16f, 0f, -24f)
                    quadTo(20f, -16f, 38f, -12f)
                    lineTo(31f, -8f)
                    lineTo(-31f, -8f)
                    close()
                }
            canvas.drawPath(roof, tint)
            canvas.drawPath(roof, stroke)
            // Wall frame
            canvas.drawRect(-31f, -8f, 31f, 23f, thin)
            // Moon gate circular opening
            canvas.drawCircle(0f, 8f, 13.5f, tint)
            canvas.drawCircle(0f, 8f, 13.5f, stroke)
            // Bamboo inside moon gate
            canvas.drawLine(-3f, 20f, 3f, -2f, thin)
            val leaf =
                NativePath().apply {
                    moveTo(2f, 3f)
                    quadTo(8f, 0f, 10f, 4f)
                    quadTo(5f, 5.5f, 2f, 3f)
                    close()
                }
            canvas.drawPath(leaf, fill)
            // Side lattice windows
            for (sx in listOf(-23f, 23f)) {
                canvas.drawRect(sx - 4f, 2f, sx + 4f, 12f, thin)
                canvas.drawLine(sx, 2f, sx, 12f, thin)
            }
        }

        StampEmblem.PANDA_BAMBOO -> {
            // 成都熊猫 + 翠竹叶
            // Bamboo stalks on sides
            for (bx in listOf(-33f, 33f)) {
                canvas.drawLine(bx, -21f, bx, 23f, thin)
                canvas.drawLine(bx - 2.5f, -7f, bx + 2.5f, -7f, thin)
                canvas.drawLine(bx - 2.5f, 8f, bx + 2.5f, 8f, thin)
            }
            val lLeaf = NativePath().apply { moveTo(-33f, -11f); quadTo(-24f, -19f, -21f, -11f); quadTo(-27f, -9f, -33f, -11f); close() }
            val rLeaf = NativePath().apply { moveTo(33f, -6f); quadTo(24f, -14f, 21f, -6f); quadTo(27f, -4f, 33f, -6f); close() }
            canvas.drawPath(lLeaf, fill)
            canvas.drawPath(rLeaf, fill)
            // Panda ears (solid)
            canvas.drawCircle(-14.5f, -14.5f, 6.2f, fill)
            canvas.drawCircle(14.5f, -14.5f, 6.2f, fill)
            // Panda head
            canvas.drawOval(RectF(-20.5f, -15f, 20.5f, 20.5f), tint)
            canvas.drawOval(RectF(-20.5f, -15f, 20.5f, 20.5f), stroke)
            // Iconic tilted eye patches
            canvas.save()
            canvas.rotate(-18f, -8f, 1f)
            canvas.drawOval(RectF(-13.5f, -3.5f, -2.5f, 5.5f), fill)
            canvas.restore()
            canvas.save()
            canvas.rotate(18f, 8f, 1f)
            canvas.drawOval(RectF(2.5f, -3.5f, 13.5f, 5.5f), fill)
            canvas.restore()
            // Nose & smile
            canvas.drawOval(RectF(-3.4f, 7.5f, 3.4f, 11.2f), fill)
            val mouth = NativePath().apply {
                moveTo(-5f, 13.5f)
                quadTo(0f, 17f, 5f, 13.5f)
            }
            canvas.drawPath(mouth, thin)
        }

        StampEmblem.MOUNTAIN_BRIDGE -> {
            // 重庆山城叠檐吊脚楼 + 跨江索道拱桥
            // Mountain crest behind
            val mt = NativePath().apply {
                moveTo(-40f, 8f)
                lineTo(-22f, -18f)
                lineTo(-4f, -4f)
                lineTo(14f, -22f)
                lineTo(38f, 6f)
            }
            canvas.drawPath(mt, thin)
            // Stepped stilt roofs on left hillside
            for ((rx, ry, rw) in listOf(Triple(-22f, -4f, 11f), Triple(-16f, 4f, 14f))) {
                val r = NativePath().apply {
                    moveTo(rx - rw, ry)
                    lineTo(rx, ry - 6f)
                    lineTo(rx + rw, ry)
                    close()
                }
                canvas.drawPath(r, tint)
                canvas.drawPath(r, stroke)
            }
            // Cross-river arch bridge & cable tower on right
            canvas.drawLine(14f, -14f, 14f, 18f, stroke)
            canvas.drawLine(14f, -12f, -6f, 11f, thin)
            canvas.drawLine(14f, -12f, 35f, 11f, thin)
            canvas.drawLine(-38f, 12f, 38f, 12f, stroke)
            val arch = NativePath().apply { moveTo(-12f, 20f); quadTo(12f, 8f, 36f, 20f) }
            canvas.drawPath(arch, stroke)
            wave(23.5f, 38f, 2.2f, 4)
        }

        StampEmblem.WILD_GOOSE_PAGODA -> {
            // 西安大雁塔五层方塔 + 古城垛口
            val levels = listOf(
                Triple(-22f, -15.5f, 9f),
                Triple(-15.5f, -8.5f, 12.5f),
                Triple(-8.5f, -0.5f, 16f),
                Triple(-0.5f, 8.5f, 19.5f),
                Triple(8.5f, 19.5f, 23f),
            )
            // Finial
            canvas.drawLine(0f, -26.5f, 0f, -22f, stroke)
            levels.forEach { (y0, y1, hw) ->
                canvas.drawRect(-hw * 0.78f, y0, hw * 0.78f, y1, tint)
                canvas.drawRect(-hw * 0.78f, y0, hw * 0.78f, y1, thin)
                canvas.drawLine(-hw, y0, hw, y0, stroke)
            }
            // Central Tang arched doorway
            val door = NativePath().apply {
                moveTo(-4.5f, 19.5f)
                lineTo(-4.5f, 13f)
                arcTo(RectF(-4.5f, 9f, 4.5f, 17f), 180f, 180f)
                lineTo(4.5f, 19.5f)
                close()
            }
            canvas.drawPath(door, fill)
            // Crenellated wall base
            canvas.drawLine(-38f, 20.5f, 38f, 20.5f, stroke)
            for (x in listOf(-34f, -26f, 26f, 34f)) {
                canvas.drawRect(x - 2.5f, 16f, x + 2.5f, 20.5f, fill)
            }
        }

        StampEmblem.CITY_WALL_GATE -> {
            // 南京/古都城楼 + 拱门垛口
            // Double-eave gatehouse roof
            val topRoof = NativePath().apply {
                moveTo(-22f, -12f)
                lineTo(-11f, -22f)
                lineTo(11f, -22f)
                lineTo(22f, -12f)
                close()
            }
            val lowRoof = NativePath().apply {
                moveTo(-28f, -3f)
                lineTo(-19f, -10f)
                lineTo(19f, -10f)
                lineTo(28f, -3f)
                close()
            }
            canvas.drawPath(topRoof, tint)
            canvas.drawPath(topRoof, stroke)
            canvas.drawPath(lowRoof, tint)
            canvas.drawPath(lowRoof, stroke)
            // Fortress base with battlements
            val wall = NativePath().apply {
                moveTo(-36f, 22f)
                lineTo(-32f, 3f)
                lineTo(32f, 3f)
                lineTo(36f, 22f)
                close()
            }
            canvas.drawPath(wall, tint)
            canvas.drawPath(wall, stroke)
            for (x in listOf(-26f, -16f, -6f, 6f, 16f, 26f)) {
                canvas.drawRect(x - 2.5f, -1f, x + 2.5f, 3f, fill)
            }
            // Central arched gate tunnel
            val arch = NativePath().apply {
                moveTo(-8f, 22f)
                lineTo(-8f, 13f)
                arcTo(RectF(-8f, 6f, 8f, 20f), 180f, 180f)
                lineTo(8f, 22f)
                close()
            }
            canvas.drawPath(arch, fill)
        }

        StampEmblem.CANTON_TOWER -> {
            // 广州小蛮腰双曲塔 + 珠江波
            canvas.drawLine(0f, -28f, 0f, -15f, stroke)
            canvas.drawLine(-5.5f, -15f, 5.5f, -15f, stroke)
            val body = NativePath().apply {
                moveTo(-9.5f, -15f)
                quadTo(-2.5f, 2f, -13.5f, 21f)
                lineTo(13.5f, 21f)
                quadTo(2.5f, 2f, 9.5f, -15f)
                close()
            }
            canvas.drawPath(body, tint)
            canvas.drawPath(body, stroke)
            // Signature lattice cross bracing
            canvas.drawLine(-8f, -10f, 6.5f, 6f, thin)
            canvas.drawLine(8f, -10f, -6.5f, 6f, thin)
            canvas.drawLine(-6f, 4f, 11f, 20f, thin)
            canvas.drawLine(6f, 4f, -11f, 20f, thin)
            // Observation ring
            canvas.drawLine(-10f, -11f, 10f, -11f, thin)
            wave(24f, 38f, 2.3f, 4)
        }

        StampEmblem.MODERN_SPIRE -> {
            // 深圳平安金融中心锋锐摩天塔 + 海湾浪
            val spire = NativePath().apply {
                moveTo(0f, -27f)
                lineTo(-10.5f, -11f)
                lineTo(-13f, 21f)
                lineTo(13f, 21f)
                lineTo(10.5f, -11f)
                close()
            }
            canvas.drawPath(spire, tint)
            canvas.drawPath(spire, stroke)
            canvas.drawLine(0f, -26f, 0f, 21f, thin)
            canvas.drawLine(-6f, -14f, -7.5f, 21f, thin)
            canvas.drawLine(6f, -14f, 7.5f, 21f, thin)
            // Flanking bay towers
            val leftB = NativePath().apply { moveTo(-31f, 21f); lineTo(-31f, 2f); lineTo(-18f, -4f); lineTo(-18f, 21f); close() }
            val rightB = NativePath().apply { moveTo(18f, 21f); lineTo(18f, -1f); lineTo(31f, 5f); lineTo(31f, 21f); close() }
            canvas.drawPath(leftB, thin)
            canvas.drawPath(rightB, thin)
            wave(24f, 40f, 2.1f, 4)
        }

        StampEmblem.YELLOW_CRANE_TOWER -> {
            // 黄鹤楼 / 滕王阁 三重翘角飞檐名楼 + 飞鹤弧线
            val tiers = listOf(Triple(-22f, -12f, 18f), Triple(-10f, 0f, 27f), Triple(2f, 12f, 36f))
            tiers.forEachIndexed { i, (y0, y1, hw) ->
                val roof = NativePath().apply {
                    moveTo(0f, y0)
                    quadTo(-hw * 0.5f, y1 - 1f, -hw, y1 - 3.5f)
                    quadTo(-hw * 0.6f, y1 + 1.5f, -hw * 0.65f, y1 + 1f)
                    lineTo(hw * 0.65f, y1 + 1f)
                    quadTo(hw * 0.6f, y1 + 1.5f, hw, y1 - 3.5f)
                    quadTo(hw * 0.5f, y1 - 1f, 0f, y0)
                    close()
                }
                canvas.drawPath(roof, tint)
                canvas.drawPath(roof, stroke)
                if (i < 2) {
                    val col = hw * 0.45f
                    canvas.drawLine(-col, y1 + 1f, -col, y1 + 4f, thin)
                    canvas.drawLine(col, y1 + 1f, col, y1 + 4f, thin)
                }
            }
            // Terrace base & Yangtze wave
            canvas.drawRect(-22f, 13f, 22f, 20f, stroke)
            wave(24f, 38f, 2.2f, 4)
            // Stylized soaring crane wing top right
            val crane = NativePath().apply {
                moveTo(20f, -19f)
                quadTo(25f, -24f, 29f, -18f)
                quadTo(33f, -23f, 38f, -19f)
            }
            canvas.drawPath(crane, thin)
        }

        StampEmblem.PAVILION_MAPLE -> {
            // 长沙爱晚亭翘角亭阁
            canvas.drawCircle(0f, -24f, 2.1f, fill)
            val roof1 = NativePath().apply {
                moveTo(0f, -22f)
                quadTo(-11f, -13f, -24f, -12f)
                lineTo(24f, -12f)
                quadTo(11f, -13f, 0f, -22f)
                close()
            }
            val roof2 = NativePath().apply {
                moveTo(-16f, -10f)
                quadTo(-24f, -4f, -34f, -3f)
                lineTo(34f, -3f)
                quadTo(24f, -4f, 16f, -10f)
                close()
            }
            canvas.drawPath(roof1, tint)
            canvas.drawPath(roof1, stroke)
            canvas.drawPath(roof2, tint)
            canvas.drawPath(roof2, stroke)
            // Four pavilion columns
            for (x in listOf(-21f, -8f, 8f, 21f)) canvas.drawLine(x, -3f, x, 16f, stroke)
            // Decorative railing
            canvas.drawLine(-21f, 10f, -8f, 10f, thin)
            canvas.drawLine(8f, 10f, 21f, 10f, thin)
            canvas.drawLine(-30f, 17f, 30f, 17f, stroke)
            wave(23f, 36f, 2.1f, 3)
        }

        StampEmblem.FERRIS_WHEEL -> {
            // 天津之眼摩天轮 + 永乐桥拱
            val r = 18.5f
            val cy = -4.5f
            canvas.drawCircle(0f, cy, r, tint)
            canvas.drawCircle(0f, cy, r, stroke)
            canvas.drawCircle(0f, cy, 4.2f, stroke)
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0)
                val x1 = (4.2f * cos(a)).toFloat()
                val y1 = cy + (4.2f * sin(a)).toFloat()
                val x2 = (r * cos(a)).toFloat()
                val y2 = cy + (r * sin(a)).toFloat()
                canvas.drawLine(x1, y1, x2, y2, thin)
                canvas.drawCircle((r + 2.3f) * cos(a).toFloat(), cy + (r + 2.3f) * sin(a).toFloat(), 1.5f, fill)
            }
            // Bridge arch supporting the wheel
            val bridge = NativePath().apply { moveTo(-36f, 20f); quadTo(0f, 6f, 36f, 20f) }
            canvas.drawPath(bridge, stroke)
            canvas.drawLine(-10f, 13f, -18f, 20f, stroke)
            canvas.drawLine(10f, 13f, 18f, 20f, stroke)
            wave(24f, 38f, 2f, 4)
        }

        StampEmblem.ZHANQIAO_PIER -> {
            // 青岛栈桥回澜阁八角亭 + 海浪 + 海鸥
            val topR = NativePath().apply { moveTo(0f, -23f); lineTo(-14f, -13f); lineTo(14f, -13f); close() }
            val lowR = NativePath().apply { moveTo(-12f, -11f); lineTo(-22f, -3f); lineTo(22f, -3f); lineTo(12f, -11f); close() }
            canvas.drawPath(topR, tint)
            canvas.drawPath(topR, stroke)
            canvas.drawPath(lowR, tint)
            canvas.drawPath(lowR, stroke)
            for (x in listOf(-13f, -4f, 4f, 13f)) canvas.drawLine(x, -3f, x, 10f, thin)
            // Pier deck stretching out
            canvas.drawLine(-38f, 11f, 38f, 11f, stroke)
            for (x in listOf(-28f, -14f, 0f, 14f, 28f)) canvas.drawLine(x, 11f, x, 17.5f, thin)
            wave(20f, 40f, 2.6f, 4)
            wave(25f, 26f, 1.8f, 3)
            // Seagulls
            val gull = NativePath().apply { moveTo(-32f, -16f); quadTo(-28f, -20f, -24f, -15f); quadTo(-21f, -20f, -17f, -16f) }
            canvas.drawPath(gull, thin)
        }

        StampEmblem.PIANO_ISLAND_WAVE -> {
            // 厦门鼓浪屿琴键 + 海涛 + 白鹭
            // Egret flying top
            val egret = NativePath().apply {
                moveTo(-26f, -18f)
                quadTo(-16f, -25f, -6f, -16f)
                quadTo(3f, -24f, 14f, -17f)
            }
            canvas.drawPath(egret, stroke)
            // Piano keyboard strip
            val keys = RectF(-32f, -7f, 32f, 12f)
            canvas.drawRoundRect(keys, 3f, 3f, tint)
            canvas.drawRoundRect(keys, 3f, 3f, stroke)
            val keyW = 64f / 7f
            for (i in 1 until 7) {
                val x = -32f + i * keyW
                canvas.drawLine(x, -7f, x, 12f, thin)
            }
            for (idx in listOf(1, 2, 4, 5, 6)) {
                val x = -32f + idx * keyW
                canvas.drawRect(x - 2.6f, -7f, x + 2.6f, 4f, fill)
            }
            wave(18.5f, 38f, 2.8f, 4)
            wave(24.5f, 30f, 2.1f, 3)
        }

        StampEmblem.SOPHIA_SNOWFLAKE -> {
            // 哈尔滨圣索菲亚洋葱穹顶 + 雪花晶纹
            // Onion dome silhouette center
            canvas.drawLine(0f, -27f, 0f, -20f, stroke)
            canvas.drawLine(-3f, -24f, 3f, -24f, thin)
            val dome = NativePath().apply {
                moveTo(0f, -20f)
                cubicTo(14f, -14f, 16f, -2f, 10f, 5f)
                lineTo(-10f, 5f)
                cubicTo(-16f, -2f, -14f, -14f, 0f, -20f)
                close()
            }
            canvas.drawPath(dome, tint)
            canvas.drawPath(dome, stroke)
            canvas.drawRect(-15f, 5f, 15f, 21f, stroke)
            canvas.drawLine(-6f, 5f, -6f, 21f, thin)
            canvas.drawLine(6f, 5f, 6f, 21f, thin)
            // Twin crisp 6-branch snowflakes flanking dome
            for (sx in listOf(-29f, 29f)) {
                val sy = -4f
                for (i in 0 until 3) {
                    val a = Math.toRadians(i * 60.0)
                    val dx = (9.5f * cos(a)).toFloat()
                    val dy = (9.5f * sin(a)).toFloat()
                    canvas.drawLine(sx - dx, sy - dy, sx + dx, sy + dy, thin)
                }
                canvas.drawCircle(sx, sy, 2.2f, fill)
            }
        }

        StampEmblem.PALM_SUNSET -> {
            // 三亚/海口 椰林树影 + 海面落日
            val sun = NativePath().apply {
                addArc(RectF(-16f, -14f, 16f, 18f), 180f, 180f)
                close()
            }
            canvas.drawPath(sun, tint)
            canvas.drawPath(sun, stroke)
            // Sun rays
            for (deg in listOf(-150, -120, -90, -60, -30)) {
                val a = Math.toRadians(deg.toDouble())
                canvas.drawLine(
                    (19.5f * cos(a)).toFloat(),
                    2f + (19.5f * sin(a)).toFloat(),
                    (23.5f * cos(a)).toFloat(),
                    2f + (23.5f * sin(a)).toFloat(),
                    thin,
                )
            }
            // Curving palm tree on left
            val trunk = NativePath().apply { moveTo(-28f, 17f); quadTo(-23f, 2f, -26f, -13f) }
            canvas.drawPath(trunk, stroke)
            for ((ex, ey) in listOf(-39f to -11f, -35f to -21f, -22f to -22f, -14f to -15f, -18f to -7f)) {
                val frond = NativePath().apply { moveTo(-26f, -13f); quadTo((-26f + ex) / 2f, minOf(-13f, ey) - 4f, ex, ey) }
                canvas.drawPath(frond, thin)
            }
            // Smaller palm on right
            val trunkR = NativePath().apply { moveTo(31f, 17f); quadTo(27f, 6f, 29f, -5f) }
            canvas.drawPath(trunkR, stroke)
            for ((ex, ey) in listOf(20f to -8f, 27f to -14f, 38f to -11f, 39f to -3f)) {
                val frond = NativePath().apply { moveTo(29f, -5f); quadTo((29f + ex) / 2f, minOf(-5f, ey) - 3f, ex, ey) }
                canvas.drawPath(frond, thin)
            }
            // Horizon & water shimmer
            canvas.drawLine(-39f, 17f, 39f, 17f, stroke)
            wave(22.5f, 34f, 2.1f, 4)
        }

        StampEmblem.KARST_PEAKS_BOAT -> {
            // 桂林漓江 喀斯特陡峰 + 扁舟竹筏
            val peaks = NativePath().apply {
                moveTo(-40f, 14f)
                quadTo(-30f, -18f, -20f, -10f)
                quadTo(-10f, -30f, 0f, -24f)
                quadTo(10f, -16f, 17f, -2f)
                quadTo(26f, -21f, 34f, -6f)
                lineTo(40f, 14f)
                close()
            }
            canvas.drawPath(peaks, tint)
            canvas.drawPath(peaks, stroke)
            // Bamboo raft & punter silhouette
            val boat = NativePath().apply {
                moveTo(-14f, 17.5f)
                quadTo(0f, 21.5f, 15f, 17.5f)
            }
            canvas.drawPath(boat, stroke)
            canvas.drawLine(-5f, 18.5f, -5f, 11.5f, thin)
            canvas.drawCircle(-5f, 10f, 1.9f, fill)
            canvas.drawLine(-5f, 13f, 3f, 20f, thin)
            wave(23.5f, 38f, 2f, 4)
        }

        StampEmblem.POTALA_PALACE -> {
            // 拉萨布达拉宫阶梯红白宫墙 + 雪峰
            val snow = NativePath().apply {
                moveTo(-40f, 4f)
                lineTo(-27f, -18f)
                lineTo(-14f, -6f)
                moveTo(14f, -6f)
                lineTo(27f, -20f)
                lineTo(40f, 4f)
            }
            canvas.drawPath(snow, thin)
            // Red Palace crown
            val redP = NativePath().apply {
                moveTo(-13f, -15f)
                lineTo(13f, -15f)
                lineTo(15f, -2f)
                lineTo(-15f, -2f)
                close()
            }
            canvas.drawPath(redP, fill)
            // Golden top eaves line
            canvas.drawLine(-16f, -18f, 16f, -18f, stroke)
            // White Palace stepped terraced walls
            val whiteP = NativePath().apply {
                moveTo(-25f, -2f)
                lineTo(25f, -2f)
                lineTo(31f, 10f)
                lineTo(-31f, 10f)
                close()
            }
            canvas.drawPath(whiteP, tint)
            canvas.drawPath(whiteP, stroke)
            val hillBase = NativePath().apply {
                moveTo(-38f, 22f)
                lineTo(-29f, 10f)
                lineTo(29f, 10f)
                lineTo(38f, 22f)
                close()
            }
            canvas.drawPath(hillBase, stroke)
            // Tiny Tibetan windows
            for (x in listOf(-18f, -10f, 0f, 10f, 18f)) canvas.drawRect(x - 1.5f, 2f, x + 1.5f, 5.5f, fill)
            // Zigzag ceremonial staircase
            canvas.drawLine(-12f, 11f, 10f, 16f, thin)
            canvas.drawLine(10f, 16f, -6f, 21f, thin)
        }

        StampEmblem.THREE_PAGODAS -> {
            // 大理崇圣寺三塔 + 苍山山脊
            val ridge = NativePath().apply {
                moveTo(-40f, 18f)
                lineTo(-26f, -4f)
                lineTo(-12f, 8f)
                lineTo(12f, 8f)
                lineTo(26f, -6f)
                lineTo(40f, 18f)
            }
            canvas.drawPath(ridge, thin)
            fun pagoda(cx: Float, topY: Float, botY: Float, baseHw: Float, tiers: Int) {
                val p = NativePath().apply {
                    moveTo(cx, topY - 4f)
                    lineTo(cx, topY)
                    lineTo(cx - baseHw * 0.45f, topY + 2f)
                    lineTo(cx - baseHw, botY)
                    lineTo(cx + baseHw, botY)
                    lineTo(cx + baseHw * 0.45f, topY + 2f)
                    close()
                }
                canvas.drawPath(p, tint)
                canvas.drawPath(p, stroke)
                for (i in 1 until tiers) {
                    val f = i.toFloat() / tiers
                    val y = topY + (botY - topY) * f
                    val hw = baseHw * (0.45f + 0.6f * f)
                    canvas.drawLine(cx - hw, y, cx + hw, y, thin)
                }
            }
            pagoda(0f, -21f, 20f, 9f, 6)
            pagoda(-20f, -6f, 20f, 6.2f, 4)
            pagoda(20f, -6f, 20f, 6.2f, 4)
            canvas.drawLine(-36f, 21f, 36f, 21f, stroke)
        }

        StampEmblem.BRONZE_DING -> {
            // 郑州/安阳 中原青铜重鼎
            // Twin upright loop handles
            canvas.drawRoundRect(RectF(-20f, -23f, -11f, -9f), 4f, 4f, stroke)
            canvas.drawRoundRect(RectF(11f, -23f, 20f, -9f), 4f, 4f, stroke)
            // Rim & cauldron belly
            canvas.drawLine(-26f, -9f, 26f, -9f, stroke)
            val belly = NativePath().apply {
                moveTo(-23f, -9f)
                lineTo(-21f, 4f)
                quadTo(0f, 15f, 21f, 4f)
                lineTo(23f, -9f)
                close()
            }
            canvas.drawPath(belly, tint)
            canvas.drawPath(belly, stroke)
            // Geometric Shang fret band
            canvas.drawLine(-21.5f, -2f, 21.5f, -2f, thin)
            for (x in listOf(-13f, -4f, 5f, 14f)) canvas.drawRect(x - 2f, -6.5f, x + 2f, -3.5f, fill)
            // Three sturdy tripod legs
            canvas.drawLine(-15f, 8f, -19f, 22f, stroke)
            canvas.drawLine(0f, 10f, 0f, 22f, stroke)
            canvas.drawLine(15f, 8f, 19f, 22f, stroke)
            canvas.drawLine(-28f, 22.5f, 28f, 22.5f, thin)
        }

        StampEmblem.LOTUS_SPRING -> {
            // 济南趵突泉三股涌泉 + 荷瓣
            // Three leaping spring jets
            for ((dx, h) in listOf(-12f to -12f, 0f to -23f, 12f to -12f)) {
                val jet = NativePath().apply {
                    moveTo(dx, 8f)
                    quadTo(dx * 1.1f, h, dx - 7f, h + 7f)
                    moveTo(dx, 8f)
                    quadTo(dx * 1.1f, h, dx + 7f, h + 7f)
                }
                canvas.drawPath(jet, stroke)
                canvas.drawCircle(dx, h - 2.5f, 2f, fill)
            }
            // Blooming lotus petals at base
            for (angle in listOf(-35f, 0f, 35f)) {
                canvas.save()
                canvas.rotate(angle, 0f, 15f)
                val petal = NativePath().apply {
                    moveTo(0f, 17f)
                    quadTo(-9f, 9f, 0f, 1f)
                    quadTo(9f, 9f, 0f, 17f)
                    close()
                }
                canvas.drawPath(petal, tint)
                canvas.drawPath(petal, thin)
                canvas.restore()
            }
            wave(21f, 38f, 2.5f, 4)
        }

        StampEmblem.LIGHTHOUSE_SAIL -> {
            // 大连/烟台/珠海/宁波 海岸灯塔 + 扬帆
            // Lighthouse on left-center
            val tower = NativePath().apply {
                moveTo(-21f, 18f)
                lineTo(-17f, -11f)
                lineTo(-9f, -11f)
                lineTo(-5f, 18f)
                close()
            }
            canvas.drawPath(tower, tint)
            canvas.drawPath(tower, stroke)
            canvas.drawLine(-20f, -11f, -6f, -11f, stroke)
            canvas.drawRect(-16f, -17f, -10f, -11f, stroke)
            val cap = NativePath().apply { moveTo(-17f, -17f); lineTo(-13f, -22f); lineTo(-9f, -17f); close() }
            canvas.drawPath(cap, fill)
            // Light beams radiating right
            canvas.drawLine(-7f, -15f, 6f, -20f, thin)
            canvas.drawLine(-7f, -13f, 8f, -13f, thin)
            // Sailboat on right
            val sail1 = NativePath().apply { moveTo(16f, -9f); lineTo(5f, 11f); lineTo(16f, 11f); close() }
            val sail2 = NativePath().apply { moveTo(18f, -4f); lineTo(18f, 11f); lineTo(29f, 11f); close() }
            canvas.drawPath(sail1, tint)
            canvas.drawPath(sail1, stroke)
            canvas.drawPath(sail2, stroke)
            val hull = NativePath().apply { moveTo(3f, 14f); lineTo(31f, 14f); lineTo(26f, 19f); lineTo(8f, 19f); close() }
            canvas.drawPath(hull, fill)
            wave(22.5f, 40f, 2.5f, 4)
        }

        StampEmblem.IRON_BRIDGE_RIVER -> {
            // 兰州中山铁桥钢桁架 + 黄河浪
            canvas.drawLine(-39f, 11f, 39f, 11f, stroke)
            // Two steel truss arch spans
            for (cx in listOf(-19f, 19f)) {
                val arch = NativePath().apply {
                    moveTo(cx - 18f, 11f)
                    quadTo(cx, -16f, cx + 18f, 11f)
                }
                canvas.drawPath(arch, stroke)
                // Vertical & diagonal truss bars
                canvas.drawLine(cx, -2.5f, cx, 11f, thin)
                canvas.drawLine(cx - 9f, 1f, cx - 9f, 11f, thin)
                canvas.drawLine(cx + 9f, 1f, cx + 9f, 11f, thin)
                canvas.drawLine(cx - 9f, 1f, cx, 11f, thin)
                canvas.drawLine(cx + 9f, 1f, cx, 11f, thin)
            }
            // Stone bridge piers
            for (px in listOf(-36f, 0f, 36f)) canvas.drawRect(px - 2.6f, 11f, px + 2.6f, 18.5f, fill)
            wave(21f, 40f, 2.6f, 4)
            wave(26f, 28f, 1.8f, 3)
        }

        StampEmblem.SILK_ROAD_CRESCENT -> {
            // 丝路新月 + 天山/大漠沙丘 + 驼峰剪影
            // Crescent moon top-left
            val moon = NativePath().apply {
                addArc(RectF(-27f, -25f, -9f, -7f), 50f, 260f)
                quadTo(-20f, -16f, -12.5f, -9f)
            }
            canvas.drawPath(moon, stroke)
            drawMiniStar(canvas, -6f, -19f, 3.8f, fill)
            // Tianshan / desert sweeping dunes
            val backPeak = NativePath().apply {
                moveTo(-38f, 14f)
                lineTo(-10f, -6f)
                lineTo(12f, -18f)
                lineTo(38f, 10f)
            }
            canvas.drawPath(backPeak, thin)
            val dune = NativePath().apply {
                moveTo(-40f, 21f)
                quadTo(-16f, -2f, 6f, 12f)
                quadTo(22f, 2f, 40f, 18f)
                lineTo(40f, 22f)
                lineTo(-40f, 22f)
                close()
            }
            canvas.drawPath(dune, tint)
            canvas.drawPath(dune, stroke)
            // Silk road dome silhouette nestled at horizon
            val dome = NativePath().apply {
                moveTo(-8f, 8f)
                quadTo(0f, -5f, 8f, 8f)
            }
            canvas.drawPath(dome, stroke)
        }

        StampEmblem.JIAXIU_PAVILION -> {
            // 贵阳甲秀楼临水飞檐 + 浮玉拱桥
            val r1 = NativePath().apply { moveTo(0f, -24f); lineTo(-13f, -15f); lineTo(13f, -15f); close() }
            val r2 = NativePath().apply { moveTo(-12f, -13f); lineTo(-20f, -5f); lineTo(20f, -5f); lineTo(12f, -13f); close() }
            val r3 = NativePath().apply { moveTo(-16f, -3f); lineTo(-26f, 5f); lineTo(26f, 5f); lineTo(16f, -3f); close() }
            for (r in listOf(r1, r2, r3)) {
                canvas.drawPath(r, tint)
                canvas.drawPath(r, stroke)
            }
            canvas.drawRect(-15f, 5f, 15f, 12f, thin)
            // Multi-arch stone bridge
            canvas.drawLine(-38f, 12.5f, 38f, 12.5f, stroke)
            for (ax in listOf(-24f, 0f, 24f)) {
                val a = NativePath().apply { moveTo(ax - 9f, 20f); quadTo(ax, 12f, ax + 9f, 20f) }
                canvas.drawPath(a, stroke)
            }
            wave(23.5f, 38f, 2f, 4)
        }

        StampEmblem.HORSE_HEAD_WALL -> {
            // 徽派马头墙 + 迎客松
            val wall = NativePath().apply {
                moveTo(-34f, 22f)
                lineTo(-34f, 4f)
                lineTo(-22f, 4f)
                lineTo(-22f, -6f)
                lineTo(-10f, -6f)
                lineTo(-10f, -17f)
                lineTo(4f, -17f)
                lineTo(4f, 22f)
                close()
            }
            canvas.drawPath(wall, tint)
            canvas.drawPath(wall, stroke)
            // Dark upturned tile caps on each step
            canvas.drawLine(-37f, 4f, -20f, 4f, stroke)
            canvas.drawLine(-25f, -6f, -8f, -6f, stroke)
            canvas.drawLine(-13f, -17f, 7f, -17f, stroke)
            // Small arched Huizhou doorway & lattice window
            canvas.drawRect(-18f, 10f, -8f, 22f, fill)
            canvas.drawRect(-6f, -9f, -1f, -3f, thin)
            // Welcome pine reaching from right cliff
            val pine = NativePath().apply { moveTo(24f, 22f); quadTo(22f, 6f, 29f, -10f) }
            canvas.drawPath(pine, stroke)
            canvas.drawLine(25f, -2f, 12f, -4f, stroke)
            canvas.drawOval(RectF(6f, -9f, 23f, -2f), tint)
            canvas.drawOval(RectF(6f, -9f, 23f, -2f), thin)
            canvas.drawOval(RectF(19f, -16f, 37f, -9f), tint)
            canvas.drawOval(RectF(19f, -16f, 37f, -9f), thin)
            canvas.drawLine(-38f, 22f, 38f, 22f, stroke)
        }

        StampEmblem.WOODEN_PAGODA -> {
            // 山西应县木塔五层八角木塔
            canvas.drawLine(0f, -26.5f, 0f, -20f, stroke)
            for (i in 0 until 5) {
                val y = -19f + i * 8.2f
                val hw = 10f + i * 4.4f
                val eave = NativePath().apply {
                    moveTo(-hw, y + 3.5f)
                    lineTo(-hw * 0.65f, y)
                    lineTo(hw * 0.65f, y)
                    lineTo(hw, y + 3.5f)
                    close()
                }
                canvas.drawPath(eave, tint)
                canvas.drawPath(eave, stroke)
                if (i < 4) {
                    val bw = hw * 0.62f
                    canvas.drawRect(-bw, y + 3.5f, bw, y + 8.2f, thin)
                }
            }
            canvas.drawLine(-34f, 21.5f, 34f, 21.5f, stroke)
        }

        StampEmblem.GREAT_WALL_PASS -> {
            // 长城关隘 + 烽火台 + 垛口连山
            // Beacon tower center
            val tower = NativePath().apply {
                moveTo(-14f, 16f)
                lineTo(-11f, -11f)
                lineTo(11f, -11f)
                lineTo(14f, 16f)
                close()
            }
            canvas.drawPath(tower, tint)
            canvas.drawPath(tower, stroke)
            for (x in listOf(-9f, -3f, 3f, 9f)) canvas.drawRect(x - 2f, -15f, x + 2f, -11f, fill)
            // Arched portal
            val portal = NativePath().apply {
                moveTo(-4.5f, 16f)
                lineTo(-4.5f, 8f)
                arcTo(RectF(-4.5f, 3f, 4.5f, 12f), 180f, 180f)
                lineTo(4.5f, 16f)
                close()
            }
            canvas.drawPath(portal, fill)
            // Winding wall wings descending over ridges
            val leftWall = NativePath().apply { moveTo(-12f, -2f); quadTo(-26f, 2f, -39f, 16f) }
            val rightWall = NativePath().apply { moveTo(12f, -2f); quadTo(26f, 4f, 39f, 16f) }
            canvas.drawPath(leftWall, stroke)
            canvas.drawPath(rightWall, stroke)
            val leftLow = NativePath().apply { moveTo(-13f, 7f); quadTo(-26f, 10f, -39f, 22f) }
            val rightLow = NativePath().apply { moveTo(13f, 7f); quadTo(26f, 12f, 39f, 22f) }
            canvas.drawPath(leftLow, thin)
            canvas.drawPath(rightLow, thin)
        }

        StampEmblem.JIANGNAN_ARCH_BRIDGE -> {
            // 江南单孔高拱石桥 + 倒影圆月 + 乌篷船
            val deck = NativePath().apply {
                moveTo(-39f, 11f)
                quadTo(0f, -18f, 39f, 11f)
            }
            canvas.drawPath(deck, stroke)
            val innerArch = NativePath().apply {
                moveTo(-18f, 12f)
                arcTo(RectF(-18f, -6f, 18f, 30f), 180f, 180f)
            }
            canvas.drawPath(innerArch, stroke)
            // Reflection lower semicircle
            val reflect = NativePath().apply {
                moveTo(-18f, 14f)
                arcTo(RectF(-18f, -2f, 18f, 30f), 180f, -180f)
            }
            canvas.drawPath(reflect, thin)
            // Bridge side balustrade posts
            for (x in listOf(-26f, -14f, 0f, 14f, 26f)) {
                val y = -3.5f + (x * x) / 100f
                canvas.drawLine(x, y - 4f, x, y + 1f, thin)
            }
            // Tiny black-awning boat gliding under arch
            val boat = NativePath().apply { moveTo(-9f, 16f); quadTo(0f, 19.5f, 9f, 16f); close() }
            canvas.drawPath(boat, fill)
            canvas.drawArc(RectF(-5f, 10.5f, 5f, 18f), 180f, 180f, true, fill)
            wave(24f, 38f, 2f, 4)
        }

        StampEmblem.PORCELAIN_VASE -> {
            // 景德镇/泉州/潮州 青花梅瓶
            val vase = NativePath().apply {
                moveTo(-7f, -22f)
                lineTo(7f, -22f)
                lineTo(5.5f, -15f)
                cubicTo(20f, -10f, 22f, 6f, 11f, 21f)
                lineTo(-11f, 21f)
                cubicTo(-22f, 6f, -20f, -10f, -5.5f, -15f)
                close()
            }
            canvas.drawPath(vase, tint)
            canvas.drawPath(vase, stroke)
            // Decorative porcelain bands & scroll motif
            canvas.drawLine(-9f, -22f, 9f, -22f, stroke)
            canvas.drawLine(-16.5f, -5f, 16.5f, -5f, thin)
            canvas.drawLine(-15.5f, 7f, 15.5f, 7f, thin)
            // Center cobalt blossom medallion
            canvas.drawCircle(0f, 1f, 3.2f, fill)
            for (deg in listOf(0, 90, 180, 270)) {
                val a = Math.toRadians(deg.toDouble())
                canvas.drawCircle((6.5f * cos(a)).toFloat(), 1f + (6.5f * sin(a)).toFloat(), 1.6f, fill)
            }
            // Subtle flanking willow curves
            canvas.drawLine(-28f, 21f, 28f, 21f, thin)
        }

        StampEmblem.PRAIRIE_YURT -> {
            // 内蒙古/草原 穹庐蒙古包 + 流云
            // Drifting auspicious cloud top right
            val cloud = NativePath().apply {
                moveTo(12f, -16f)
                quadTo(17f, -22f, 23f, -17f)
                quadTo(29f, -21f, 34f, -15f)
                lineTo(12f, -15f)
            }
            canvas.drawPath(cloud, thin)
            // Domed roof & finial
            canvas.drawCircle(0f, -18f, 2.2f, fill)
            val roof = NativePath().apply {
                moveTo(-25f, 0f)
                quadTo(0f, -21f, 25f, 0f)
                close()
            }
            canvas.drawPath(roof, tint)
            canvas.drawPath(roof, stroke)
            // Cylindrical yurt walls
            canvas.drawRect(-23f, 0f, 23f, 19f, stroke)
            // Door & lattice lines
            canvas.drawRect(-5.5f, 5f, 5.5f, 19f, tint)
            canvas.drawRect(-5.5f, 5f, 5.5f, 19f, stroke)
            canvas.drawLine(-18f, 3f, -10f, 15f, thin)
            canvas.drawLine(-10f, 3f, -18f, 15f, thin)
            canvas.drawLine(10f, 3f, 18f, 15f, thin)
            canvas.drawLine(18f, 3f, 10f, 15f, thin)
            // Rolling grassland horizon
            val grass = NativePath().apply { moveTo(-40f, 20f); quadTo(0f, 17f, 40f, 20f) }
            canvas.drawPath(grass, stroke)
        }

        StampEmblem.SNOW_PINE_LAKE -> {
            // 长白山天池 / 青海湖雪峰 + 寒松
            val peaks = NativePath().apply {
                moveTo(-38f, 12f)
                lineTo(-18f, -17f)
                lineTo(-5f, -3f)
                lineTo(8f, -21f)
                lineTo(24f, -4f)
                lineTo(38f, 12f)
            }
            canvas.drawPath(peaks, tint)
            canvas.drawPath(peaks, stroke)
            // Twin northern spruce trees
            fun pine(x: Float, scale: Float) {
                for (i in 0..2) {
                    val y = 14f - i * 7f * scale
                    val w = (9f - i * 2.2f) * scale
                    val tri = NativePath().apply {
                        moveTo(x, y - 8f * scale)
                        lineTo(x - w, y)
                        lineTo(x + w, y)
                        close()
                    }
                    canvas.drawPath(tri, fill)
                }
            }
            pine(-27f, 0.85f)
            pine(28f, 0.78f)
            // Tranquil alpine lake oval
            canvas.drawOval(RectF(-19f, 11f, 19f, 22f), tint)
            canvas.drawOval(RectF(-19f, 11f, 19f, 22f), stroke)
            wave(17f, 13f, 1.5f, 2)
        }

        StampEmblem.MISTY_PEAKS -> {
            // 张家界 / 泰山 / 庐山 仙峰奇柱 + 云海
            val p1 = NativePath().apply { moveTo(-28f, 17f); lineTo(-25f, -8f); lineTo(-15f, -12f); lineTo(-11f, 17f); close() }
            val p2 = NativePath().apply { moveTo(-9f, 17f); lineTo(-7f, -22f); lineTo(5f, -24f); lineTo(9f, 17f); close() }
            val p3 = NativePath().apply { moveTo(13f, 17f); lineTo(15f, -11f); lineTo(26f, -6f); lineTo(29f, 17f); close() }
            for (p in listOf(p1, p2, p3)) {
                canvas.drawPath(p, tint)
                canvas.drawPath(p, stroke)
            }
            // Horizontal drifting cloud mist ribbons
            canvas.drawLine(-39f, 9f, -14f, 9f, stroke)
            canvas.drawLine(-4f, 14f, 24f, 14f, stroke)
            canvas.drawLine(-33f, 21f, 35f, 21f, thin)
            // Tiny summit pine accent
            canvas.drawLine(-1f, -24f, -1f, -27f, thin)
        }

        StampEmblem.HIBISCUS_BLOSSOM -> {
            // 城花纹章（牡丹/朱槿/山茶 五瓣花 + 枝叶）
            val cy = -2f
            for (i in 0 until 5) {
                canvas.save()
                canvas.rotate(i * 72f, 0f, cy)
                val petal = NativePath().apply {
                    moveTo(0f, cy)
                    cubicTo(-11f, cy - 8f, -11f, cy - 22f, 0f, cy - 23f)
                    cubicTo(11f, cy - 22f, 11f, cy - 8f, 0f, cy)
                    close()
                }
                canvas.drawPath(petal, tint)
                canvas.drawPath(petal, stroke)
                canvas.restore()
            }
            canvas.drawCircle(0f, cy, 4.8f, fill)
            // Flanking leaves
            val lLeaf = NativePath().apply { moveTo(-12f, 14f); quadTo(-27f, 10f, -32f, 19f); quadTo(-20f, 22f, -12f, 14f); close() }
            val rLeaf = NativePath().apply { moveTo(12f, 14f); quadTo(27f, 10f, 32f, 19f); quadTo(20f, 22f, 12f, 14f); close() }
            canvas.drawPath(lLeaf, fill)
            canvas.drawPath(rLeaf, fill)
        }

        StampEmblem.HIGH_SPEED_VIADUCT -> {
            // 高铁枢纽：流线动车 + 多孔高铁高架桥
            val train = NativePath().apply {
                moveTo(-34f, 2f)
                lineTo(14f, 2f)
                quadTo(30f, 2f, 35f, -5f)
                quadTo(28f, -14f, 10f, -14f)
                lineTo(-34f, -14f)
                close()
            }
            canvas.drawPath(train, tint)
            canvas.drawPath(train, stroke)
            // Cockpit windshield & passenger windows
            canvas.drawLine(14f, -11f, 27f, -5f, stroke)
            for (wx in listOf(-26f, -14f, -2f)) canvas.drawRoundRect(RectF(wx, -10f, wx + 8f, -4f), 2f, 2f, fill)
            // Viaduct deck & arches
            canvas.drawLine(-40f, 6f, 40f, 6f, stroke)
            for (ax in listOf(-26f, 0f, 26f)) {
                val arch = NativePath().apply { moveTo(ax - 10f, 21f); quadTo(ax, 7f, ax + 10f, 21f) }
                canvas.drawPath(arch, stroke)
            }
        }
    }
}
