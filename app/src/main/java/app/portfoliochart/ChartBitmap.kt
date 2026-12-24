package app.portfoliochart

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** Draws the line. Its colors read on both the light and the dark ground. */
object ChartBitmap {
    private const val UP = 0xFF16A067.toInt()
    private const val DOWN = 0xFFE5554C.toInt()
    private const val BAR = 0xFF3D84D9.toInt()
    private const val BAR_PAST = 0xA03D84D9.toInt()
    private const val EMPTY = 0x507F8A99

    fun draw(data: ChartData, width: Int, height: Int, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val color = if (data.change < 0) DOWN else UP
        val inset = 5 * density
        val left = inset
        val right = width - inset
        val top = inset
        val bottom = height - inset

        val t0 = data.points.first().t
        val span = (data.points.last().t - t0).toFloat()
        val range = (data.high - data.low).toFloat()
        fun x(p: Point) = if (span > 0) left + (p.t - t0) / span * (right - left) else right
        fun y(v: Double) =
            if (range > 0) bottom - ((v - data.low).toFloat() / range) * (bottom - top)
            else (top + bottom) / 2

        val line = Path()
        data.points.forEachIndexed { i, p ->
            if (i == 0) line.moveTo(x(p), y(p.y)) else line.lineTo(x(p), y(p.y))
        }
        val last = data.points.last()

        if (data.points.size > 1) {
            val area = Path(line)
            area.lineTo(x(last), height.toFloat())
            area.lineTo(x(data.points.first()), height.toFloat())
            area.close()
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                (color and 0x00FFFFFF) or 0x40000000, color and 0x00FFFFFF,
                Shader.TileMode.CLAMP,
            )
            canvas.drawPath(area, fill)

            val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 2 * density
            stroke.strokeJoin = Paint.Join.ROUND
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.color = color
            canvas.drawPath(line, stroke)
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        dot.color = color
        canvas.drawCircle(x(last), y(last.y), 3.5f * density, dot)
        return bitmap
    }

    /** One bar a month in equal slots, so the month letters below line up. */
    fun bars(totals: List<Double>, width: Int, height: Int, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val slot = width / totals.size.toFloat()
        val bar = slot * 0.6f
        val radius = minOf(3 * density, bar / 2)
        val stub = 2 * density
        val max = totals.max()
        totals.forEachIndexed { i, total ->
            val left = i * slot + (slot - bar) / 2
            val share = if (max > 0) (total / max).toFloat().coerceAtLeast(0f) else 0f
            val tall = maxOf(stub, share * height)
            paint.color = when {
                share == 0f -> EMPTY
                i == totals.lastIndex -> BAR
                else -> BAR_PAST
            }
            canvas.drawRoundRect(left, height - tall, left + bar, height.toFloat(), radius, radius, paint)
        }
        return bitmap
    }
}
