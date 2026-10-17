package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import java.util.Locale

object GoldChartRenderer {

    fun render(
        prices: List<Double>,
        width: Int = 360,
        height: Int = 180,
        symbol: String = "",
        period: String = ""
    ): Bitmap {
        val safeWidth = width.coerceAtLeast(100)
        val safeHeight = height.coerceAtLeast(60)
        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (prices.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7C8299")
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Loading chart...", safeWidth / 2f, safeHeight / 2f, emptyPaint)
            return bitmap
        }

        val paddingLeft = 8f
        val paddingRight = 12f
        val paddingTop = 18f
        val paddingBottom = 16f

        val plotWidth = safeWidth - paddingLeft - paddingRight
        val plotHeight = safeHeight - paddingTop - paddingBottom

        val minPrice = prices.minOrNull() ?: 0.0
        val maxPrice = prices.maxOrNull() ?: 1.0
        val priceRange = if (maxPrice > minPrice) maxPrice - minPrice else 1.0

        val points = prices.mapIndexed { index, price ->
            val x = paddingLeft + (index.toFloat() / (prices.size - 1).coerceAtLeast(1)) * plotWidth
            val normalized = ((price - minPrice) / priceRange).toFloat()
            val y = paddingTop + plotHeight * (1f - normalized)
            Pair(x, y)
        }

        // 1. Draw subtle background grid reference lines
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1F30")
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(paddingLeft, paddingTop, safeWidth - paddingRight, paddingTop, gridPaint)
        canvas.drawLine(paddingLeft, paddingTop + plotHeight * 0.5f, safeWidth - paddingRight, paddingTop + plotHeight * 0.5f, gridPaint)
        canvas.drawLine(paddingLeft, paddingTop + plotHeight, safeWidth - paddingRight, paddingTop + plotHeight, gridPaint)

        // 2. High and Low labels
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun formatPrice(v: Double): String {
            return if (v >= 1000) String.format(Locale.US, "%,.0f", v) else String.format(Locale.US, "%.1f", v)
        }

        val cleanSymbol = symbol.trim()
        val symPrefix = if (cleanSymbol.isNotEmpty()) "$cleanSymbol " else ""

        textPaint.color = Color.parseColor("#FFD700")
        canvas.drawText("H: $symPrefix${formatPrice(maxPrice)}", paddingLeft + 2f, paddingTop - 4f, textPaint)

        textPaint.color = Color.parseColor("#8E94A8")
        canvas.drawText("L: $symPrefix${formatPrice(minPrice)}", paddingLeft + 2f, paddingTop + plotHeight + 13f, textPaint)

        if (period.isNotEmpty()) {
            val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10f
                color = Color.parseColor("#5A6075")
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(period, safeWidth - paddingRight - 2f, paddingTop - 4f, periodPaint)
        }

        // 3. Build smooth line path & area path
        val linePath = Path()
        val areaPath = Path()

        points.forEachIndexed { i, pt ->
            if (i == 0) {
                linePath.moveTo(pt.first, pt.second)
                areaPath.moveTo(pt.first, pt.second)
            } else {
                val prev = points[i - 1]
                val midX = (prev.first + pt.first) / 2f
                linePath.cubicTo(midX, prev.second, midX, pt.second, pt.first, pt.second)
                areaPath.cubicTo(midX, prev.second, midX, pt.second, pt.first, pt.second)
            }
        }

        // Close area path along bottom of plot
        areaPath.lineTo(points.last().first, paddingTop + plotHeight)
        areaPath.lineTo(points.first().first, paddingTop + plotHeight)
        areaPath.close()

        // 4. Fill area with gold gradient
        val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, paddingTop,
                0f, paddingTop + plotHeight,
                Color.parseColor("#45FFD700"), // Radiant gold glow
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawPath(areaPath, gradientPaint)

        // 5. Stroke line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD700")
            strokeWidth = 3f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, linePaint)

        // 6. Draw latest active point glow & center dot
        val lastPoint = points.last()
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44FFD700")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(lastPoint.first, lastPoint.second, 8f, glowPaint)

        val dotRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD700")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(lastPoint.first, lastPoint.second, 4.5f, dotRingPaint)

        val dotCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(lastPoint.first, lastPoint.second, 2.5f, dotCenterPaint)

        return bitmap
    }
}
