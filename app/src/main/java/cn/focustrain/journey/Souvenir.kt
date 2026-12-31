package cn.focustrain.journey

import android.content.*
import android.graphics.*
import android.os.*
import android.provider.MediaStore
import android.widget.Toast
import java.util.concurrent.Executors

private val exporter = Executors.newSingleThreadExecutor()
private val SOUVENIR_MONO_BOLD: Typeface by lazy { Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
private val SOUVENIR_SANS_BOLD: Typeface by lazy { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

fun saveTicket(context: Context, t: Journey) {
    val app = context.applicationContext
    exporter.execute {
        val result = runCatching {
            val w = 1200
            val h = 1620
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)

                // OpenUI gallery off-white matte background
                canvas.drawColor(0xFFF5F5F5.toInt())

                // Crisp white boarding pass card with subtle hairline border
                val cardRect = RectF(56f, 56f, w - 56f, h - 56f)
                val cardPath = Path().apply { addRoundRect(cardRect, 44f, 44f, Path.Direction.CW) }
                val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDFDFD.toInt() }
                val cardBorder =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0x1F0D0D0D
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                    }
                canvas.drawPath(cardPath, cardFill)

                // Clip hero lake artwork to top half of card
                canvas.save()
                canvas.clipPath(cardPath)
                val art = BitmapFactory.decodeResource(app.resources, R.drawable.lake)
                try {
                    canvas.drawBitmap(art, null, Rect(56, 56, w - 56, 780), null)
                } finally {
                    art.recycle()
                }
                // Subtle top dark scrim for crisp OpenUI masthead
                val topScrim =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader =
                            LinearGradient(
                                0f,
                                56f,
                                0f,
                                230f,
                                0x8A0D0D0D.toInt(),
                                0x000D0D0D,
                                Shader.TileMode.CLAMP,
                            )
                    }
                canvas.drawRect(56f, 56f, w - 56f, 230f, topScrim)
                canvas.restore()

                canvas.drawPath(cardPath, cardBorder)

                val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0D0D0D.toInt() }
                val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x990D0D0D.toInt() }
                val monoBold = SOUVENIR_MONO_BOLD
                val sansBold = SOUVENIR_SANS_BOLD

            fun drawFit(
                text: String,
                x: Float,
                y: Float,
                sz: Float,
                paint: Paint,
                maxWidth: Float = 940f,
            ) {
                paint.textSize = sz
                val m = paint.measureText(text)
                if (m > maxWidth && m > 0f) paint.textSize = sz * (maxWidth / m)
                canvas.drawText(text, x, y, paint)
            }

            // Masthead
            val mastPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFAFAFA.toInt()
                    typeface = monoBold
                    letterSpacing = 0.08f
                }
            drawFit("专注列车  /  FOCUS TRAIN", 112f, 138f, 32f, mastPaint)

            // Train number & purpose pill badge
            val badgeText =
                (t.route.number.ifBlank { "历史旅程" }) + "  ·  " + t.purpose.title
            val badgeTextPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0D0D0D.toInt()
                    typeface = monoBold
                    textSize = 30f
                }
            val bw = badgeTextPaint.measureText(badgeText) + 56f
            val badgeRect = RectF(112f, 836f, 112f + bw, 902f)
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0F0D0D0D }
            canvas.drawRoundRect(badgeRect, 33f, 33f, badgeBg)
            canvas.drawText(badgeText, 140f, 880f, badgeTextPaint)

            // Status pill badge on top right
            val statusText = if (t.delay > 0) "晚点抵达" else "准时到站"
            val statusFg = if (t.delay > 0) 0xFF9A5B13.toInt() else 0xFF146C3B.toInt()
            val statusBg = if (t.delay > 0) 0x29F4A340 else 0x1F00A67D
            val statusTextPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = statusFg
                    typeface = sansBold
                    textSize = 30f
                }
            val sw = statusTextPaint.measureText(statusText) + 52f
            val statusRect = RectF(w - 112f - sw, 836f, w - 112f, 902f)
            canvas.drawRoundRect(statusRect, 33f, 33f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusBg })
            canvas.drawText(statusText, statusRect.left + 26f, 880f, statusTextPaint)

            // Route title
            inkPaint.typeface = sansBold
            drawFit(t.route.label, 112f, 1020f, 76f, inkPaint, 976f)

            // Route meta
            mutedPaint.typeface = Typeface.DEFAULT
            drawFit(
                t.route.vehicle.title + "  ·  " + t.route.length + "  ·  " + span(t.duration),
                112f,
                1106f,
                38f,
                mutedPaint,
                680f,
            )

            // Perforation dashed divider + circular notches
            val dashPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x220D0D0D
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    pathEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
                }
            val tearY = 1230f
            canvas.drawLine(86f, tearY, w - 86f, tearY, dashPaint)
            val notchFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F5.toInt() }
            canvas.drawCircle(56f, tearY, 26f, notchFill)
            canvas.drawCircle(w - 56f, tearY, 26f, notchFill)

            // Bottom date & destination landmark epithet
            val spec = cityStampSpec(t.route.b.city, t.route.b.province)
            val stampDate =
                (t.creditDate ?: localDay(t.end)).format(FMT_STAMP_DATE)

            mutedPaint.typeface = monoBold
            drawFit(date(t), 112f, 1344f, 34f, mutedPaint, 620f)
            inkPaint.typeface = sansBold
            drawFit(
                "${spec.displayName} · ${spec.landmarkTitle}",
                112f,
                1420f,
                36f,
                inkPaint,
                620f,
            )
            mutedPaint.typeface = Typeface.DEFAULT
            drawFit(
                "${t.route.a.code} → ${t.route.b.code}  ·  ${spec.epithet}纪念章",
                112f,
                1482f,
                28f,
                mutedPaint,
                620f,
            )

            // Stamp the destination city's bespoke distinctive vector stamp!
            drawCityStampCanvas(
                canvas = canvas,
                cx = w - 255f,
                cy = 1368f,
                diameter = 310f,
                spec = spec,
                stationCode = t.route.b.code,
                dateLabel = stampDate,
                night = false,
                tilted = true,
                compact = false,
            )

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
            } finally {
                bitmap.recycle()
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
