package org.vulcao.protege

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/** One flat, vector-drawn volcano. No bitmap, looping work or motion while off. */
internal class VolcanoView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val base = shape(7f,181f, 43f,142f, 70f,133f, 105f,94f, 125f,89f, 140f,104f, 162f,105f, 176f,90f, 195f,97f, 218f,131f, 248f,145f, 293f,181f)
    private val light = shape(103f,97f, 125f,89f, 140f,104f, 162f,105f, 176f,90f, 195f,97f, 211f,119f, 185f,112f, 172f,127f, 159f,117f, 132f,128f, 122f,112f, 91f,116f)
    private val side = shape(7f,181f, 43f,142f, 70f,133f, 105f,94f, 125f,89f, 106f,127f, 126f,146f, 101f,158f, 116f,181f)
    private val right = shape(176f,90f, 195f,97f, 218f,131f, 248f,145f, 293f,181f, 215f,181f, 181f,154f, 198f,139f)
    private var active = false
    private var phase = 0f
    private var animator: ValueAnimator? = null

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun show(isActive: Boolean) {
        if (active == isActive) return
        active = isActive
        syncAnimation()
        invalidate()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        syncAnimation()
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); syncAnimation() }
    override fun onDetachedFromWindow() { stopAnimation(); super.onDetachedFromWindow() }

    private fun syncAnimation() {
        if (!isAttachedToWindow || !active || windowVisibility != VISIBLE || !ValueAnimator.areAnimatorsEnabled()) {
            stopAnimation()
            return
        }
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3400
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }
            start()
        }
    }
    private fun stopAnimation() { animator?.cancel(); animator = null; phase = 0f }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / 300f, height / 208f)
        canvas.save()
        canvas.translate((width - 300f * scale) / 2f, (height - 208f * scale) / 2f)
        canvas.scale(scale, scale)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.rgb(40, 40, 40)
        canvas.drawOval(14f, 161f, 286f, 195f, paint)
        canvas.drawOval(2f, 155f, 298f, 202f, paint)
        paint.style = Paint.Style.FILL
        paint.color = if (active) 0xFF6C2E1B.toInt() else 0xFF363636.toInt()
        canvas.drawPath(base, paint)
        paint.color = if (active) 0xFF49231A.toInt() else 0xFF262626.toInt()
        canvas.drawPath(side, paint)
        canvas.drawPath(right, paint)
        paint.color = if (active) 0xFFFF8C53.toInt() else 0xFF828282.toInt()
        canvas.drawPath(light, paint)
        if (active) {
            for (i in 0..5) {
                val pos = (phase + i / 6f) % 1f
                val x = 149f + (i - 2.5f) * 13f * pos + sin(pos * 6f + i) * 4f
                val y = 89f - pos * (63f + i * 3)
                paint.color = if (i % 2 == 0) 0xFFFFAF70.toInt() else 0xFFFF7338.toInt()
                paint.alpha = (230 * sin(pos * Math.PI).toFloat()).toInt().coerceIn(0, 255)
                canvas.drawCircle(x, y, 2.5f + (i % 3), paint)
            }
        }
        canvas.restore()
    }

    private fun shape(vararg points: Float) = Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        close()
    }
}
