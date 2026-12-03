package com.calanai.chat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class DoodleView(context: Context) : View(context) {

    private val d = resources.displayMetrics.density
    private val path = Path()

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(70, 212, 175, 55)
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(35, 212, 175, 55)
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        c.drawColor(if ((resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES) Color.rgb(24, 20, 12) else Color.rgb(255, 250, 238))
        val rnd = Random(7)
        val step = 90f * d
        var y = step / 2
        var row = 0
        while (y < height + step) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < width + step) {
                val jx = x + (rnd.nextFloat() - 0.5f) * step * 0.4f
                val jy = y + (rnd.nextFloat() - 0.5f) * step * 0.4f
                val s = (10 + rnd.nextInt(8)) * d
                val kind = rnd.nextInt(4)
                if (jy > 125f * d && jy < height - 95f * d) when (kind) {
                    0 -> heart(c, jx, jy, s)
                    1 -> star(c, jx, jy, s)
                    2 -> sparkle(c, jx, jy, s)
                    else -> c.drawCircle(jx, jy, s * 0.6f, line)
                }
                x += step
            }
            y += step * 0.8f
            row++
        }
    }

    private fun heart(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        path.moveTo(x, y + s * 0.7f)
        path.cubicTo(x - s * 1.2f, y - s * 0.1f, x - s * 0.5f, y - s * 0.9f, x, y - s * 0.3f)
        path.cubicTo(x + s * 0.5f, y - s * 0.9f, x + s * 1.2f, y - s * 0.1f, x, y + s * 0.7f)
        path.close()
        c.drawPath(path, fill)
        c.drawPath(path, line)
    }

    private fun star(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) s else s * 0.45f
            val a = Math.toRadians((i * 36 - 90).toDouble())
            val px = x + r * cos(a).toFloat()
            val py = y + r * sin(a).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(path, line)
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, s: Float) {
        c.drawLine(x - s, y, x + s, y, line)
        c.drawLine(x, y - s, x, y + s, line)
        c.drawLine(x - s * 0.6f, y - s * 0.6f, x + s * 0.6f, y + s * 0.6f, line)
        c.drawLine(x - s * 0.6f, y + s * 0.6f, x + s * 0.6f, y - s * 0.6f, line)
    }
}
