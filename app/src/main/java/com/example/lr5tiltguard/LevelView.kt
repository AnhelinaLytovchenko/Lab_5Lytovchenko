package com.example.lr5tiltguard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

class LevelView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(80, 96, 112); strokeWidth = 3f; style = Paint.Style.STROKE }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 193, 7); strokeWidth = 5f; style = Paint.Style.STROKE }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 188, 212); style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; textAlign = Paint.Align.CENTER }
    var pitch = 0f
    var roll = 0f
    var angle = 0f

    fun updateValues(newPitch: Float, newRoll: Float, newAngle: Float) {
        pitch = newPitch
        roll = newRoll
        angle = newAngle
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val r = min(w, h) * 0.36f
        canvas.drawCircle(cx, cy, r, gridPaint)
        canvas.drawCircle(cx, cy, r * 0.55f, gridPaint)
        canvas.drawLine(cx - r, cy, cx + r, cy, centerPaint)
        canvas.drawLine(cx, cy - r, cx, cy + r, centerPaint)
        val bx = cx + (roll / 45f).coerceIn(-1f, 1f) * r
        val by = cy + (pitch / 45f).coerceIn(-1f, 1f) * r
        canvas.drawCircle(bx, by, r * 0.14f, bubblePaint)
        canvas.drawText("Нахил: ${angle.toInt()}°", cx, h - 28f, textPaint)
    }
}
