package com.bd4search.ffliveevidencemonitor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

/** User-guided screenshot annotation. Coordinates are normalized to the source image. */
data class NormalizedHudRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun isValid(): Boolean =
        left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            left >= 0f && top >= 0f && right <= 1f && bottom <= 1f &&
            right - left >= 0.005f && bottom - top >= 0.005f
}

class HudAnnotationView(
    context: Context,
    private val bitmap: Bitmap
) : View(context) {
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 220, 245)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3322DDF5 }
    private val imageRect = RectF()
    private var startX = 0f
    private var startY = 0f
    private var endX = 0f
    private var endY = 0f
    private var hasSelection = false

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = min(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val drawWidth = bitmap.width * scale
        val drawHeight = bitmap.height * scale
        imageRect.set(
            (width - drawWidth) / 2f,
            (height - drawHeight) / 2f,
            (width + drawWidth) / 2f,
            (height + drawHeight) / 2f
        )
        canvas.drawColor(Color.rgb(7, 19, 29))
        canvas.drawBitmap(bitmap, null, imageRect, imagePaint)
        if (hasSelection) {
            val selected = selectionRect()
            canvas.drawRect(imageRect, shadePaint)
            canvas.drawRect(selected, fillPaint)
            canvas.drawRect(selected, borderPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!imageRect.contains(event.x, event.y)) return false
                startX = event.x.coerceIn(imageRect.left, imageRect.right)
                startY = event.y.coerceIn(imageRect.top, imageRect.bottom)
                endX = startX
                endY = startY
                hasSelection = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!hasSelection) return false
                endX = event.x.coerceIn(imageRect.left, imageRect.right)
                endY = event.y.coerceIn(imageRect.top, imageRect.bottom)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!hasSelection) return false
                endX = event.x.coerceIn(imageRect.left, imageRect.right)
                endY = event.y.coerceIn(imageRect.top, imageRect.bottom)
                invalidate()
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                clearSelection()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun clearSelection() {
        hasSelection = false
        invalidate()
    }

    fun normalizedSelection(): NormalizedHudRect? {
        if (!hasSelection || imageRect.width() <= 0f || imageRect.height() <= 0f) return null
        val left = ((min(startX, endX) - imageRect.left) / imageRect.width()).coerceIn(0f, 1f)
        val top = ((min(startY, endY) - imageRect.top) / imageRect.height()).coerceIn(0f, 1f)
        val right = ((max(startX, endX) - imageRect.left) / imageRect.width()).coerceIn(0f, 1f)
        val bottom = ((max(startY, endY) - imageRect.top) / imageRect.height()).coerceIn(0f, 1f)
        return NormalizedHudRect(left, top, right, bottom).takeIf { it.isValid() }
    }

    private fun selectionRect() = RectF(
        min(startX, endX), min(startY, endY), max(startX, endX), max(startY, endY)
    )
}


/** Validated collection of user-labelled regions from one screenshot. */
data class HudControlRegion(val label: String, val bounds: NormalizedHudRect)

object HudAnnotationBatchValidator {
    fun validate(regions: List<HudControlRegion>): List<String> = buildList {
        if (regions.isEmpty()) add("At least one control region is required.")
        if (regions.any { it.label.isBlank() }) add("Every control region needs a label.")
        if (regions.any { !it.bounds.isValid() }) add("Every control region must have valid normalized bounds.")
        val labels = regions.map { it.label.trim().lowercase() }
        if (labels.distinct().size != labels.size) add("Control labels must be unique.")
        if (regions.size > 32) add("A screenshot cannot contain more than 32 annotated regions.")
    }
}
