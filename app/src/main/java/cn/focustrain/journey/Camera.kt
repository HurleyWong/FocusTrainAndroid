package cn.focustrain.journey

import androidx.compose.ui.geometry.Offset

/** pan is the screen displacement of the fixed geographic midpoint from the viewport origin. */
data class Camera(val zoom: Float = 1f, val pan: Offset = Offset.Zero) {
    fun transform(
        anchor: Offset,
        drag: Offset,
        factor: Float,
        maxZoom: Float,
        limit: Offset,
    ): Camera {
        val next = (zoom * factor).coerceIn(.5f, maxZoom)
        val offset = anchor + drag + (pan - anchor) * (next / zoom)
        return Camera(
            next,
            Offset(offset.x.coerceIn(-limit.x, limit.x), offset.y.coerceIn(-limit.y, limit.y)),
        )
    }
}

data class Projection(val unit: Double, val center: Offset) {
    fun translationFrom(old: Projection) = center - old.center * (unit / old.unit).toFloat()
}
