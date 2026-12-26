package cn.focustrain.journey

import java.io.InputStream

data class City(val name: String) {
    val keyword
        get() = "$name 旅行"
}

class CityIndex(stream: InputStream) {
    private val places =
        stream.bufferedReader().useLines { rows ->
            rows.associate { line -> line.substringBefore('\t') to City(line.substringAfter('\t')) }
        }

    operator fun get(station: String) = places[station]

    fun groups(names: List<String>): Map<City, List<String>> =
        names
            .distinct()
            .mapNotNull { stop -> places[stop]?.let { it to stop } }
            .groupBy({ it.first }, { it.second })
}
