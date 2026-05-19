package com.example.lr5tiltguard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

class SparkLineView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val values = ArrayDeque<Float>()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(76, 175, 80); strokeWidth = 5f; style = Paint.Style.STROKE }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 100, 110); strokeWidth = 2f }

    fun addValue(value: Float) {
        if (values.size > 70) values.removeFirst()
        values.addLast(value)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        val w = width.toFloat()
        canvas.drawLine(0f, h * 0.5f, w, h * 0.5f, axisPaint)
        if (values.size < 2) return
        val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val step = w / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, v ->
            val x = index * step
            val y = h - (v / max).coerceIn(0f, 1f) * h
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, linePaint)
    }
}
