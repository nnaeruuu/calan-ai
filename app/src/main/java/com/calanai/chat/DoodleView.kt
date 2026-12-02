package com.calanai.chat

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class DoodleView(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND; strokeWidth = d * 2f
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val palette = intArrayOf(
        Color.rgb(255, 143, 190), Color.rgb(255, 255, 255),
        Color.rgb(255, 182, 213), Color.rgb(205, 130, 225), Color.rgb(255, 190, 120)
    )

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(255, 228, 240))
        val rnd = Random(7)
        val step = (d * 90).toInt()
        var y = step / 2
        var row = 0
        while (y < height + step) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < width + step) {
                val cx = (x + rnd.nextInt(-14, 15)).toFloat()
                val cy = (y + rnd.nextInt(-14, 15)).toFloat()
                val s = d * rnd.nextInt(10, 17)
                line.color = palette[rnd.nextInt(palette.size)]
                dot.color = line.color
                c.save()
                c.rotate(rnd.nextInt(-25, 26).toFloat(), cx, cy)
                when (rnd.nextInt(6)) {
                    0 -> heart(c, cx, cy, s)
                    1 -> star(c, cx, cy, s)
                    2 -> flower(c, cx, cy, s)
                    3 -> face(c, cx, cy, s)
                    4 -> cloud(c, cx, cy, s)
                    else -> sparkle(c, cx, cy, s)
                }
                c.restore()
                x += step
            }
            y += step; row++
        }
    }

    private fun heart(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Path()
        p.moveTo(x, y + s)
        p.cubicTo(x - 2 * s, y - 0.2f * s, x - 0.6f * s, y - 1.6f * s, x, y - 0.5f * s)
        p.cubicTo(x + 0.6f * s, y - 1.6f * s, x + 2 * s, y - 0.2f * s, x, y + s)
        c.drawPath(p, line)
    }

    private fun star(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) s else s * 0.45f
            val a = (PI / 5 * i - PI / 2).toFloat()
            val px = x + r * cos(a); val py = y + r * sin(a)
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close(); c.drawPath(p, line)
    }

    private fun flower(c: Canvas, x: Float, y: Float, s: Float) {
        for (i in 0 until 5) {
            val a = (2 * PI / 5 * i).toFloat()
            c.drawCircle(x + s * 0.7f * cos(a), y + s * 0.7f * sin(a), s * 0.45f, line)
        }
        c.drawCircle(x, y, s * 0.3f, line)
    }

    private fun face(c: Canvas, x: Float, y: Float, s: Float) {
        c.drawCircle(x, y, s, line)
        c.drawCircle(x - s * 0.35f, y - s * 0.15f, s * 0.1f, dot)
        c.drawCircle(x + s * 0.35f, y - s * 0.15f, s * 0.1f, dot)
        c.drawArc(RectF(x - s * 0.45f, y - s * 0.25f, x + s * 0.45f, y + s * 0.55f), 20f, 140f, false, line)
    }

    private fun cloud(c: Canvas, x: Float, y: Float, s: Float) {
        c.drawCircle(x - s * 0.6f, y, s * 0.5f, line)
        c.drawCircle(x, y - s * 0.3f, s * 0.65f, line)
        c.drawCircle(x + s * 0.65f, y, s * 0.45f, line)
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, s: Float) {
        c.drawLine(x - s, y, x + s, y, line)
        c.drawLine(x, y - s, x, y + s, line)
        c.drawLine(x - s * 0.6f, y - s * 0.6f, x + s * 0.6f, y + s * 0.6f, line)
        c.drawLine(x - s * 0.6f, y + s * 0.6f, x + s * 0.6f, y - s * 0.6
python - <<'EOF'
p='app/src/main/java/com/calanai/chat/MainActivity.kt'
s=open(p,encoding='utf-8').read()
rep=[
('Color.rgb(13, 17, 28)','Color.rgb(255, 228, 240)'),
('Color.rgb(25, 31, 47)','Color.rgb(255, 255, 255)'),
('Color.rgb(119, 91, 255)','Color.rgb(255, 105, 180)'),
('Color.rgb(239, 242, 250)','Color.rgb(90, 30, 70)'),
('Color.rgb(43, 49, 66)','Color.rgb(255, 170, 208)'),
('setTextColor(Color.LTGRAY)','setTextColor(Color.rgb(176, 80, 130))'),
('setBackgroundColor(bg)','setBackgroundColor(Color.TRANSPARENT)'),
('setContentView(root)','val frame = FrameLayout(this)\n        frame.addView(DoodleView(this), FrameLayout.LayoutParams(-1, -1))\n        frame.addView(root, FrameLayout.LayoutParams(-1, -1))\n        setContentView(frame)'),
('this.text = text; textSize = 15f; setTextColor(white)','this.text = text; textSize = 15f; setTextColor(if (user) Color.WHITE else white)'),
]
for a,b in rep:
    if a in s:
        s=s.replace(a,b); print('OK  ',a[:40])
    else:
        print('SKIP',a[:40])
open(p,'w',encoding='utf-8').write(s)
