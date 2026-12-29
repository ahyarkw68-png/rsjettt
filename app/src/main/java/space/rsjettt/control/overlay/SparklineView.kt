package space.rsjettt.control.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Grafik garis kecil untuk 30 sampel terakhir. Digambar ulang hanya saat data baru masuk. */
class SparklineView(context: Context) : View(context) {
    private var values: List<Float> = emptyList()
    private var max = 100f
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * resources.displayMetrics.density
        color = Color.rgb(215, 220, 228)
    }

    fun show(data: List<Float>, scale: Float) {
        values = data.toList()
        max = scale
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (values.size < 2) return
        path.reset()
        values.forEachIndexed { i, v ->
            val x = width * (i + 30 - values.size) / 29f
            val y = height - 2 - (height - 4) * (v / max).coerceIn(0f, 1f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }
}
