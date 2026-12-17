package com.pawbytes.tracker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.pawbytes.tracker.data.HourUsage

/** Draws the widget's hourly bar chart into a bitmap (widgets can't run custom views). */
object WidgetChart {
    data class Colors(val wifi: Int, val mobile: Int, val empty: Int)

    fun render(
        hours: List<HourUsage>,
        now: Long,
        widthPx: Int,
        heightPx: Int,
        colors: Colors,
    ): Bitmap {
        val w = widthPx.coerceIn(48, 1400)
        val h = heightPx.coerceIn(24, 500)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (hours.isEmpty()) return bmp
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val n = hours.size
        val slot = w / n.toFloat()
        val barW = slot * 0.64f
        val radius = barW / 2f
        val pawRoom = (h * 0.2f).coerceIn(6f, 26f)
        val chartH = h - pawRoom - 2f
        val bottom = h.toFloat() - 1f
        val max = hours.maxOf { it.wifi.total + it.mobile.total }.coerceAtLeast(1L)
        var peakIndex = -1
        var peak = 0L

        hours.forEachIndexed { i, hour ->
            val x = i * slot + (slot - barW) / 2f
            val total = hour.wifi.total + hour.mobile.total
            if (hour.hourStart > now || total == 0L) {
                paint.color = colors.empty
                val dot = (barW * 0.28f).coerceAtLeast(1.5f)
                canvas.drawCircle(x + barW / 2f, bottom - dot, dot, paint)
                return@forEachIndexed
            }
            if (total > peak) {
                peak = total
                peakIndex = i
            }
            val barH = (total.toFloat() / max * chartH).coerceAtLeast(barW.coerceAtMost(4f))
            val rect = RectF(x, bottom - barH, x + barW, bottom)
            val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            paint.color = colors.wifi
            canvas.drawPath(path, paint)
            if (hour.mobile.total > 0) {
                val mobileH = hour.mobile.total.toFloat() / total * barH
                canvas.save()
                canvas.clipPath(path)
                paint.color = colors.mobile
                canvas.drawRect(x, bottom - mobileH, x + barW, bottom, paint)
                canvas.restore()
            }
        }

        // A little paw print stamped on top of the busiest hour.
        if (peakIndex >= 0) {
            val peakTotal = hours[peakIndex].wifi.total + hours[peakIndex].mobile.total
            val barH = peakTotal.toFloat() / max * chartH
            val cx = peakIndex * slot + slot / 2f
            val size = (pawRoom * 0.9f).coerceAtMost(slot * 1.6f)
            val cy = (bottom - barH - size * 0.62f).coerceAtLeast(size * 0.55f)
            paint.color = colors.wifi
            drawPaw(canvas, cx, cy, size, paint)
        }
        return bmp
    }

    /** A paw print of roughly [size] px centred on ([cx], [cy]). */
    fun drawPaw(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val u = size / 24f
        // main bean
        canvas.drawOval(RectF(cx - 6f * u, cy - 0.5f * u, cx + 6f * u, cy + 8.5f * u), paint)
        // toes
        fun toe(dx: Float, dy: Float, rx: Float, ry: Float) =
            canvas.drawOval(RectF(cx + dx * u - rx * u, cy + dy * u - ry * u, cx + dx * u + rx * u, cy + dy * u + ry * u), paint)
        toe(-6.8f, -1.6f, 2f, 2.3f)
        toe(-3f, -5.8f, 2.1f, 2.5f)
        toe(3f, -5.8f, 2.1f, 2.5f)
        toe(6.8f, -1.6f, 2f, 2.3f)
    }
}
