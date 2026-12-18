package com.example.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.math.max
import kotlin.math.sin

/**
 * Lightweight, 60fps acoustic equalizer view drawn directly inside the Gapir Voice Keyboard IME.
 */
class ImeWaveformView(context: Context) : View(context) {

    private val barCount = 24
    private val bars = FloatArray(barCount) { 0.16f }
    private val rect = RectF()

    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val idlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x55758583
    }

    private var isListening = false
    private var phase = 0f

    fun setListening(listening: Boolean) {
        isListening = listening
        if (!listening) {
            for (i in bars.indices) {
                bars[i] = 0.16f
            }
        }
        invalidate()
    }

    fun pushLevel(normalized: Float) {
        val clamped = normalized.coerceIn(0.12f, 1f)
        for (i in 0 until barCount - 1) {
            bars[i] = bars[i + 1]
        }
        bars[barCount - 1] = clamped
        phase += 0.35f
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0) {
            activePaint.shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                0f,
                intArrayOf(0xFF0D7A73.toInt(), 0xFFE05A3F.toInt(), 0xFF0D7A73.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val slotWidth = w / barCount
        val barWidth = max(slotWidth * 0.48f, resources.displayMetrics.density * 3f)
        val radius = barWidth / 2f

        for (i in 0 until barCount) {
            val fraction = if (isListening) {
                val ripple = 0.08f * sin(phase + i * 0.42f)
                (bars[i] + ripple).coerceIn(0.16f, 1f)
            } else {
                0.18f + 0.08f * sin(i * 0.55f)
            }
            val barH = max(h * fraction, barWidth)
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (h - barH) / 2f
            rect.set(left, top, left + barWidth, top + barH)
            canvas.drawRoundRect(rect, radius, radius, if (isListening) activePaint else idlePaint)
        }
    }
}
