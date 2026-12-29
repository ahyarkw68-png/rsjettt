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

private val Metal = Color.rgb(190, 190, 190)
internal var Ink = Color.rgb(30, 139, 255)
internal var Smoke = Color.rgb(10, 60, 140)

/** Garis neon: dua lapisan tembus pandang sebagai pendar, lalu garis inti. */
private fun Canvas.neon(path: Path, paint: Paint, width: Float) {
    paint.style = Paint.Style.STROKE
    listOf(6f to 30, 3f to 70, 1f to 255).forEach { (scale, alpha) ->
        paint.strokeWidth = width * scale
        paint.alpha = alpha
        drawPath(path, paint)
    }
}

/** Latar bersudut potong dengan garis neon, ciri panel JETTT. */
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
        color = Ink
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

/** Ikon garis di dalam heksagon; menyala neon saat aktif. */
class TileIcon(context: Context, pathData: String, private val active: Boolean) : View(context) {
    private val source = PathParser().parsePathString(pathData).toPath().asAndroidPath()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val r = c * 0.86f
        val hex = Path().apply {
            moveTo(c, c - r)
            lineTo(c + r * 0.87f, c - r / 2)
            lineTo(c + r * 0.87f, c + r / 2)
            lineTo(c, c + r)
            lineTo(c - r * 0.87f, c + r / 2)
            lineTo(c - r * 0.87f, c - r / 2)
            close()
        }
        val neon = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), Ink, Smoke, Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        paint.shader = if (active) neon else null
        paint.color = if (active) Color.WHITE else Color.argb(190, 18, 18, 18)
        canvas.drawPath(hex, paint)
        paint.shader = neon
        if (active) {
            canvas.neon(hex, paint, width * 0.03f)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width * 0.03f
            paint.alpha = 110
            canvas.drawPath(hex, paint)
        }

        val scale = width * 0.5f / 24f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(c - 12 * scale, c - 12 * scale)
        }
        val icon = Path(source).apply { transform(matrix) }
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = if (active) Color.BLACK else Color.WHITE
        paint.strokeWidth = 1.8f * scale
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(icon, paint)
    }
}

/** Latar HUD bawah: sisi miring dan tonjolan judul di tengah atas. */
class HudShape(
    private val slant: Float,
    private val tab: Float,
    private val top: Int,
    private val bottom: Int,
    private val line: Float,
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = line
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val e = line * 3
        val path = Path().apply {
            moveTo(slant, tab)
            lineTo(w * 0.32f, tab)
            lineTo(w * 0.35f, e)
            lineTo(w * 0.65f, e)
            lineTo(w * 0.68f, tab)
            lineTo(w - slant, tab)
            lineTo(w - e, h - slant)
            lineTo(w - slant, h - e)
            lineTo(slant, h - e)
            lineTo(e, h - slant)
            close()
        }
        fill.shader = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawPath(path, fill)
        stroke.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf(Ink, Smoke, Ink), null, Shader.TileMode.CLAMP)
        canvas.neon(path, stroke, line)
        // Garis balap miring di kedua sisi judul.
        stroke.strokeWidth = line * 3
        stroke.alpha = 170
        for (i in 0..3) {
            val x = w * 0.31f - i * line * 9
            canvas.drawLine(x, tab * 0.3f, x - tab * 0.5f, tab * 0.8f, stroke)
            canvas.drawLine(w - x, tab * 0.3f, w - x + tab * 0.5f, tab * 0.8f, stroke)
        }
        stroke.alpha = 255
        canvas.drawLine(w * 0.38f, h - e - line * 3, w * 0.62f, h - e - line * 3, stroke)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Pengukur tegak bersegmen miring. */
class GaugeView(context: Context, private val label: String, private val mirrored: Boolean) : View(context) {
    private var fraction = 0f
    private var value = "—"
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 8 * density
        color = Color.WHITE
        isFakeBoldText = true
    }

    fun show(amount: Float?, shown: String) {
        fraction = (amount ?: 0f).coerceIn(0f, 1f)
        value = shown
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val area = height - 24 * density
        val step = area / SEGMENTS
        val lean = 5 * density
        val lit = (fraction * SEGMENTS + 0.5f).toInt()
        for (i in 0 until SEGMENTS) {
            val y = area - (i + 1) * step
            val leftY = if (mirrored) y + lean else y
            val rightY = if (mirrored) y else y + lean
            val segment = Path().apply {
                moveTo(2 * density, leftY)
                lineTo(width - 2 * density, rightY)
                lineTo(width - 2 * density, rightY + step * 0.6f)
                lineTo(2 * density, leftY + step * 0.6f)
                close()
            }
            paint.color = when {
                i >= lit -> (Ink and 0x00FFFFFF) or (45 shl 24)
                else -> Ink
            }
            canvas.drawPath(segment, paint)
        }
        canvas.drawText(value, width / 2f, height - 11 * density, text)
        canvas.drawText(label, width / 2f, height - 2 * density, text)
    }

    private companion object {
        const val SEGMENTS = 8
    }
}

/** Ikon garis kecil tanpa latar, untuk bar info monitor. */
class LineIcon(context: Context, pathData: String) : View(context) {
    private val source = PathParser().parsePathString(pathData).toPath().asAndroidPath()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }

    override fun onDraw(canvas: Canvas) {
        val scale = width / 24f
        paint.strokeWidth = 2f * scale
        val icon = Path(source).apply { transform(Matrix().apply { setScale(scale, scale) }) }
        canvas.drawPath(icon, paint)
    }
}
