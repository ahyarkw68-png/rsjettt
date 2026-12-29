package space.rsjettt.control.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser

private val Metal = Color.rgb(184, 190, 200)

/** Latar bersudut potong dengan garis neon, ciri panel RSJETTT. */
class NeonShape(
    private val cut: Float,
    private val top: Int,
    private val bottom: Int,
    private val line: Float,
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = line
        color = Metal
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val c = minOf(cut, h / 2)
        val e = line / 2
        val path = Path().apply {
            moveTo(c, e)
            lineTo(w - c, e)
            lineTo(w - e, c)
            lineTo(w - e, h - c)
            lineTo(w - c, h - e)
            lineTo(c, h - e)
            lineTo(e, h - c)
            lineTo(e, c)
            close()
        }
        fill.shader = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Ikon garis di dalam lingkaran; menyala perak saat aktif. */
class TileIcon(context: Context, pathData: String, private val active: Boolean) : View(context) {
    private val source = PathParser().parsePathString(pathData).toPath().asAndroidPath()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        paint.style = Paint.Style.FILL
        paint.color = if (active) Metal else Color.argb(150, 0, 0, 0)
        canvas.drawCircle(c, c, c - 2, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width * 0.035f
        paint.color = if (active) Color.WHITE else Color.argb(120, 200, 205, 215)
        canvas.drawCircle(c, c, c - 2, paint)

        val scale = width * 0.55f / 24f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(c - 12 * scale, c - 12 * scale)
        }
        val icon = Path(source).apply { transform(matrix) }
        paint.color = if (active) Color.BLACK else Color.WHITE
        paint.strokeWidth = 1.7f * scale
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(icon, paint)
    }
}

/** Meter bertingkat miring di sisi panel. */
class GaugeView(context: Context) : View(context) {
    var fraction = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val count = 8
        val step = height / count.toFloat()
        val lit = (fraction * count + 0.5f).toInt()
        repeat(count) { i ->
            val y = height - (i + 1) * step
            paint.color = if (i < lit) Metal else Color.argb(50, 255, 255, 255)
            val path = Path().apply {
                moveTo(0f, y + step * 0.35f)
                lineTo(width.toFloat(), y)
                lineTo(width.toFloat(), y + step * 0.55f)
                lineTo(0f, y + step * 0.9f)
                close()
            }
            canvas.drawPath(path, paint)
        }
    }
}
