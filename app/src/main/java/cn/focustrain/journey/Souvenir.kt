package cn.focustrain.journey

import android.content.*
import android.graphics.*
import android.os.*
import android.provider.MediaStore
import android.widget.Toast
import java.util.concurrent.Executors

private val exporter = Executors.newSingleThreadExecutor()

fun saveTicket(context: Context, t: Journey) {
    val app = context.applicationContext
    exporter.execute {
        val result = runCatching {
            val bitmap = Bitmap.createBitmap(1200, 1530, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(0xfff4f8ff.toInt())
            val art = BitmapFactory.decodeResource(app.resources, R.drawable.lake)
            canvas.drawBitmap(art, null, Rect(0, 0, 1200, 800), null)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xff165c98.toInt() }
            fun line(text: String, x: Float, y: Float, sz: Float, bold: Boolean = false) {
                paint.isFakeBoldText = bold
                paint.textSize = sz
                paint.textSize = sz * minOf(1f, 1060 / paint.measureText(text))
                canvas.drawText(text, x, y, paint)
            }
            line("专注列车    /    FOCUS TRAIN", 72f, 108f, 40f, true)
            line(
                "到站纪念票      " + t.route.number + "      ·      " + t.purpose.title,
                72f,
                923f,
                42f,
                true,
            )
            line(t.route.label, 72f, 1075f, 92f, true)
            line(
                t.route.vehicle.title + "   ·   " + t.route.length + "   ·   " + span(t.duration),
                72f,
                1190f,
                49f,
            )
            paint.strokeWidth = 3f
            for (i in 0..34) canvas.drawLine(72f + i * 30, 1280f, 89f + i * 30, 1280f, paint)
            line(date(t), 72f, 1410f, 48f)
            paint.color = 0xffd74750.toInt()
            line(if (t.delay > 0) "晚点抵达" else "准时到站", 880f, 1410f, 54f, true)
            val resolver = app.contentResolver
            val v =
                ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "FocusTrain-${t.start}.png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FocusTrain")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v))
            try {
                checkNotNull(resolver.openOutputStream(uri)).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                v.clear()
                v.put(MediaStore.Images.Media.IS_PENDING, 0)
                check(resolver.update(uri, v, null, null) > 0)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(
                    app,
                    if (result.isSuccess) "纪念票已保存到相册" else "保存失败，请检查存储空间",
                    Toast.LENGTH_SHORT,
                )
                .show()
        }
    }
}
