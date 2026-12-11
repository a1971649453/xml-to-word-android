package com.xmltoword.app.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.xmltoword.docx.IconRenderer
import java.io.ByteArrayOutputStream

/**
 * Renders a crisp 360x216 PNG icon (3x scale for 120pt x 72pt in Word) with a document badge
 * and centered filename label so desktop Word/WPS users immediately see which XML file is attached.
 */
class AndroidIconRenderer : IconRenderer {

    override fun renderPng(displayLabel: String, extension: String): ByteArray {
        val width = 360
        val height = 216
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            // Subtle outer card border so multiple attachments line up cleanly in Word
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFD")
                style = Paint.Style.FILL
            }
            val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D6DFEC")
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            val cardRect = RectF(6f, 6f, width - 6f, height - 6f)
            canvas.drawRoundRect(cardRect, 18f, 18f, cardPaint)
            canvas.drawRoundRect(cardRect, 18f, 18f, cardStroke)

            // Document icon centered in upper half
            val docLeft = 140f
            val docTop = 22f
            val docRight = 220f
            val docBottom = 122f
            val fold = 20f

            val docFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            val docStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B5EBF")
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                strokeJoin = Paint.Join.ROUND
            }
            val docPath = Path().apply {
                moveTo(docLeft, docTop)
                lineTo(docRight - fold, docTop)
                lineTo(docRight, docTop + fold)
                lineTo(docRight, docBottom)
                lineTo(docLeft, docBottom)
                close()
            }
            canvas.drawPath(docPath, docFill)
            canvas.drawPath(docPath, docStroke)

            val foldPath = Path().apply {
                moveTo(docRight - fold, docTop)
                lineTo(docRight - fold, docTop + fold)
                lineTo(docRight, docTop + fold)
            }
            val foldFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D6E4FF")
                style = Paint.Style.FILL
            }
            canvas.drawPath(foldPath, foldFill)
            canvas.drawPath(foldPath, docStroke)

            // Extension badge pill (e.g. XML)
            val badgeText = extension.take(5).ifBlank { "XML" }
            val badgeRect = RectF(docLeft - 10f, docTop + 44f, docRight + 10f, docTop + 80f)
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B5EBF")
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(badgeRect, 8f, 8f, badgePaint)

            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 23f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val badgeBaseline = badgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
            canvas.drawText(badgeText, badgeRect.centerX(), badgeBaseline, badgeTextPaint)

            // Filename label below icon (up to 2 wrapped lines with ellipsis)
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F2937")
                textSize = 22f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val lines = wrapText(displayLabel, labelPaint, maxWidth = width - 36f, maxLines = 2)
            val lineHeight = 28f
            val startY = if (lines.size == 1) 172f else 158f
            lines.forEachIndexed { idx, line ->
                canvas.drawText(line, width / 2f, startY + idx * lineHeight, labelPaint)
            }

            val out = ByteArrayOutputStream(4096)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            return out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isBlank()) return listOf("attachment.xml")
        if (paint.measureText(text) <= maxWidth) return listOf(text)

        val result = mutableListOf<String>()
        var remaining = text
        for (lineIndex in 0 until maxLines) {
            if (remaining.isEmpty()) break
            val isLastLine = lineIndex == maxLines - 1
            if (!isLastLine) {
                val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                result.add(remaining.substring(0, count))
                remaining = remaining.substring(count)
            } else {
                if (paint.measureText(remaining) <= maxWidth) {
                    result.add(remaining)
                } else {
                    val ellipsis = "..."
                    val targetWidth = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(10f)
                    val count = paint.breakText(remaining, true, targetWidth, null).coerceAtLeast(1)
                    result.add(remaining.substring(0, count) + ellipsis)
                }
            }
        }
        return result
    }
}
