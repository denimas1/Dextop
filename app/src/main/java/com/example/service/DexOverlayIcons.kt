package com.example.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.example.data.BuiltInAppId

/**
 * Lightweight vector-drawn icons for the persistent Accessibility taskbar so it
 * matches the crisp Samsung DeX taskbar style with zero drawable bloat.
 */
object DexOverlayIcons {

    enum class Glyph {
        RECENTS,
        HOME_CIRCLE,
        BACK_CHEVRON,
        SEARCH,
        APPS_GRID,
        SPLIT_DESKTOP,
        VOLUME_ON,
        VOLUME_MUTED,
        WIFI_ON,
        WIFI_OFF,
        SIGNAL,
        COLLAPSE_DOWN,
        CHARGING_BOLT,
        BLUETOOTH_ON,
        BLUETOOTH_OFF,
        DATA_SWAP,
        DARK_MODE,
        LIGHT_MODE,
        ROTATE,
        RAM_SAVER,
        FREEFORM,
        LOCK,
        NOTIFICATIONS,
        CLOSE,
    }

    fun glyph(type: Glyph, color: Int): Drawable = GlyphDrawable(type, color)

    fun builtInBadge(id: BuiltInAppId): Drawable = BuiltInBadgeDrawable(id)

    fun roundedAppBitmap(source: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        val radius = sizePx * 0.27f
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        source.setBounds(0, 0, sizePx, sizePx)
        source.draw(canvas)
        canvas.restore()
        return bitmap
    }

    private class GlyphDrawable(
        private val type: Glyph,
        private val tintColor: Int,
    ) : Drawable() {

        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = tintColor
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = tintColor
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            val s = minOf(w, h)
            val cx = bounds.exactCenterX()
            val cy = bounds.exactCenterY()
            val sw = (s * 0.088f).coerceAtLeast(1.6f)
            strokePaint.strokeWidth = sw

            when (type) {
                Glyph.RECENTS -> {
                    val barH = s * 0.56f
                    val gap = s * 0.22f
                    val top = cy - barH / 2f
                    val bottom = cy + barH / 2f
                    for (dx in listOf(-gap, 0f, gap)) {
                        canvas.drawLine(cx + dx, top, cx + dx, bottom, strokePaint)
                    }
                }
                Glyph.HOME_CIRCLE -> {
                    canvas.drawCircle(cx, cy, s * 0.29f, strokePaint)
                }
                Glyph.BACK_CHEVRON -> {
                    val p = Path().apply {
                        moveTo(cx + s * 0.14f, cy - s * 0.28f)
                        lineTo(cx - s * 0.14f, cy)
                        lineTo(cx + s * 0.14f, cy + s * 0.28f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                Glyph.SEARCH -> {
                    val r = s * 0.24f
                    val lx = cx - s * 0.06f
                    val ly = cy - s * 0.06f
                    canvas.drawCircle(lx, ly, r, strokePaint)
                    canvas.drawLine(
                        lx + r * 0.72f,
                        ly + r * 0.72f,
                        cx + s * 0.31f,
                        cy + s * 0.31f,
                        strokePaint,
                    )
                }
                Glyph.APPS_GRID -> {
                    val dotR = s * 0.082f
                    val step = s * 0.245f
                    for (row in -1..1) {
                        for (col in -1..1) {
                            canvas.drawCircle(cx + col * step, cy + row * step, dotR, fillPaint)
                        }
                    }
                }
                Glyph.SPLIT_DESKTOP -> {
                    val padX = s * 0.16f
                    val padY = s * 0.20f
                    val rect = RectF(cx - s / 2f + padX, cy - s / 2f + padY, cx + s / 2f - padX, cy + s / 2f - padY)
                    canvas.drawRoundRect(rect, s * 0.10f, s * 0.10f, strokePaint)
                    canvas.drawLine(cx, rect.top + sw * 0.5f, cx, rect.bottom - sw * 0.5f, strokePaint)
                }
                Glyph.VOLUME_ON, Glyph.VOLUME_MUTED -> {
                    val spk = Path().apply {
                        moveTo(cx - s * 0.30f, cy - s * 0.12f)
                        lineTo(cx - s * 0.14f, cy - s * 0.12f)
                        lineTo(cx + s * 0.04f, cy - s * 0.28f)
                        lineTo(cx + s * 0.04f, cy + s * 0.28f)
                        lineTo(cx - s * 0.14f, cy + s * 0.12f)
                        lineTo(cx - s * 0.30f, cy + s * 0.12f)
                        close()
                    }
                    canvas.drawPath(spk, fillPaint)
                    if (type == Glyph.VOLUME_ON) {
                        val arc1 = RectF(cx - s * 0.08f, cy - s * 0.17f, cx + s * 0.20f, cy + s * 0.17f)
                        val arc2 = RectF(cx - s * 0.08f, cy - s * 0.29f, cx + s * 0.32f, cy + s * 0.29f)
                        canvas.drawArc(arc1, -48f, 96f, false, strokePaint)
                        canvas.drawArc(arc2, -48f, 96f, false, strokePaint)
                    } else {
                        canvas.drawLine(cx + s * 0.14f, cy - s * 0.13f, cx + s * 0.32f, cy + s * 0.13f, strokePaint)
                        canvas.drawLine(cx + s * 0.32f, cy - s * 0.13f, cx + s * 0.14f, cy + s * 0.13f, strokePaint)
                    }
                }
                Glyph.WIFI_ON, Glyph.WIFI_OFF -> {
                    val baseY = cy + s * 0.22f
                    val r1 = s * 0.22f
                    val r2 = s * 0.39f
                    val r3 = s * 0.56f
                    canvas.drawArc(RectF(cx - r3, baseY - r3, cx + r3, baseY + r3), -132f, 84f, false, strokePaint)
                    canvas.drawArc(RectF(cx - r2, baseY - r2, cx + r2, baseY + r2), -132f, 84f, false, strokePaint)
                    canvas.drawArc(RectF(cx - r1, baseY - r1, cx + r1, baseY + r1), -132f, 84f, false, strokePaint)
                    canvas.drawCircle(cx, baseY + s * 0.01f, s * 0.07f, fillPaint)
                    if (type == Glyph.WIFI_OFF) {
                        canvas.drawLine(cx - s * 0.34f, cy - s * 0.30f, cx + s * 0.34f, cy + s * 0.30f, strokePaint)
                    }
                }
                Glyph.SIGNAL -> {
                    val barW = s * 0.11f
                    val gap = s * 0.065f
                    val startX = cx - (barW * 4f + gap * 3f) / 2f
                    val bottom = cy + s * 0.28f
                    val heights = listOf(0.20f, 0.32f, 0.44f, 0.58f)
                    heights.forEachIndexed { idx, hf ->
                        val left = startX + idx * (barW + gap)
                        val rect = RectF(left, bottom - s * hf, left + barW, bottom)
                        canvas.drawRoundRect(rect, barW / 2f, barW / 2f, fillPaint)
                    }
                }
                Glyph.COLLAPSE_DOWN -> {
                    val p = Path().apply {
                        moveTo(cx - s * 0.22f, cy - s * 0.10f)
                        lineTo(cx, cy + s * 0.13f)
                        lineTo(cx + s * 0.22f, cy - s * 0.10f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                Glyph.CHARGING_BOLT -> {
                    val bolt = Path().apply {
                        moveTo(cx + s * 0.08f, cy - s * 0.42f)
                        lineTo(cx - s * 0.22f, cy + s * 0.05f)
                        lineTo(cx + s * 0.02f, cy + s * 0.05f)
                        lineTo(cx - s * 0.10f, cy + s * 0.42f)
                        lineTo(cx + s * 0.24f, cy - s * 0.07f)
                        lineTo(cx - s * 0.01f, cy - s * 0.07f)
                        close()
                    }
                    canvas.drawPath(bolt, fillPaint)
                }
                Glyph.BLUETOOTH_ON, Glyph.BLUETOOTH_OFF -> {
                    val bt = Path().apply {
                        moveTo(cx - s * 0.16f, cy - s * 0.14f)
                        lineTo(cx + s * 0.18f, cy + s * 0.16f)
                        lineTo(cx, cy + s * 0.34f)
                        lineTo(cx, cy - s * 0.34f)
                        lineTo(cx + s * 0.18f, cy - s * 0.16f)
                        lineTo(cx - s * 0.16f, cy + s * 0.14f)
                    }
                    canvas.drawPath(bt, strokePaint)
                    if (type == Glyph.BLUETOOTH_OFF) {
                        canvas.drawLine(cx - s * 0.32f, cy - s * 0.30f, cx + s * 0.32f, cy + s * 0.30f, strokePaint)
                    }
                }
                Glyph.DATA_SWAP -> {
                    // Up arrow (left)
                    val lx = cx - s * 0.13f
                    canvas.drawLine(lx, cy + s * 0.24f, lx, cy - s * 0.24f, strokePaint)
                    canvas.drawLine(lx - s * 0.12f, cy - s * 0.11f, lx, cy - s * 0.25f, strokePaint)
                    canvas.drawLine(lx + s * 0.12f, cy - s * 0.11f, lx, cy - s * 0.25f, strokePaint)
                    // Down arrow (right)
                    val rx = cx + s * 0.13f
                    canvas.drawLine(rx, cy - s * 0.24f, rx, cy + s * 0.24f, strokePaint)
                    canvas.drawLine(rx - s * 0.12f, cy + s * 0.11f, rx, cy + s * 0.25f, strokePaint)
                    canvas.drawLine(rx + s * 0.12f, cy + s * 0.11f, rx, cy + s * 0.25f, strokePaint)
                }
                Glyph.DARK_MODE -> {
                    val moon = Path().apply {
                        addCircle(cx, cy, s * 0.28f, Path.Direction.CW)
                        val cut = Path().apply {
                            addCircle(cx + s * 0.13f, cy - s * 0.10f, s * 0.23f, Path.Direction.CW)
                        }
                        op(cut, Path.Op.DIFFERENCE)
                    }
                    canvas.drawPath(moon, fillPaint)
                }
                Glyph.LIGHT_MODE -> {
                    canvas.drawCircle(cx, cy, s * 0.15f, fillPaint)
                    for (deg in 0 until 360 step 45) {
                        val rad = Math.toRadians(deg.toDouble())
                        val sx = cx + (Math.cos(rad) * s * 0.23f).toFloat()
                        val sy = cy + (Math.sin(rad) * s * 0.23f).toFloat()
                        val ex = cx + (Math.cos(rad) * s * 0.33f).toFloat()
                        val ey = cy + (Math.sin(rad) * s * 0.33f).toFloat()
                        canvas.drawLine(sx, sy, ex, ey, strokePaint)
                    }
                }
                Glyph.ROTATE -> {
                    val r = s * 0.26f
                    canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -55f, 250f, false, strokePaint)
                    val ax = cx + (Math.cos(Math.toRadians(-55.0)) * r).toFloat()
                    val ay = cy + (Math.sin(Math.toRadians(-55.0)) * r).toFloat()
                    canvas.drawLine(ax - s * 0.12f, ay - s * 0.02f, ax, ay, strokePaint)
                    canvas.drawLine(ax + s * 0.01f, ay - s * 0.12f, ax, ay, strokePaint)
                }
                Glyph.RAM_SAVER -> {
                    val r = s * 0.30f
                    canvas.drawArc(RectF(cx - r, cy - r + s * 0.06f, cx + r, cy + r + s * 0.06f), 190f, 160f, false, strokePaint)
                    canvas.drawLine(cx, cy + s * 0.12f, cx + s * 0.16f, cy - s * 0.09f, strokePaint)
                    canvas.drawCircle(cx, cy + s * 0.12f, s * 0.065f, fillPaint)
                }
                Glyph.FREEFORM -> {
                    val backRect = RectF(cx - s * 0.30f, cy - s * 0.24f, cx + s * 0.24f, cy + s * 0.24f)
                    canvas.drawRoundRect(backRect, s * 0.09f, s * 0.09f, strokePaint)
                    val pip = RectF(cx - s * 0.02f, cy + s * 0.01f, cx + s * 0.30f, cy + s * 0.28f)
                    canvas.drawRoundRect(pip, s * 0.06f, s * 0.06f, fillPaint)
                }
                Glyph.LOCK -> {
                    val shackle = RectF(cx - s * 0.15f, cy - s * 0.30f, cx + s * 0.15f, cy - s * 0.02f)
                    canvas.drawArc(shackle, 180f, 180f, false, strokePaint)
                    canvas.drawLine(shackle.left, cy - s * 0.16f, shackle.left, cy - s * 0.04f, strokePaint)
                    canvas.drawLine(shackle.right, cy - s * 0.16f, shackle.right, cy - s * 0.04f, strokePaint)
                    val body = RectF(cx - s * 0.23f, cy - s * 0.06f, cx + s * 0.23f, cy + s * 0.28f)
                    canvas.drawRoundRect(body, s * 0.08f, s * 0.08f, fillPaint)
                }
                Glyph.NOTIFICATIONS -> {
                    val bell = Path().apply {
                        moveTo(cx - s * 0.24f, cy + s * 0.14f)
                        lineTo(cx - s * 0.17f, cy - s * 0.08f)
                        cubicTo(cx - s * 0.17f, cy - s * 0.27f, cx + s * 0.17f, cy - s * 0.27f, cx + s * 0.17f, cy - s * 0.08f)
                        lineTo(cx + s * 0.24f, cy + s * 0.14f)
                        close()
                    }
                    canvas.drawPath(bell, strokePaint)
                    canvas.drawCircle(cx, cy + s * 0.24f, s * 0.055f, fillPaint)
                }
                Glyph.CLOSE -> {
                    canvas.drawLine(cx - s * 0.20f, cy - s * 0.20f, cx + s * 0.20f, cy + s * 0.20f, strokePaint)
                    canvas.drawLine(cx + s * 0.20f, cy - s * 0.20f, cx - s * 0.20f, cy + s * 0.20f, strokePaint)
                }
            }
        }

        override fun setAlpha(alpha: Int) {
            strokePaint.alpha = alpha
            fillPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            strokePaint.colorFilter = colorFilter
            fillPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class BuiltInBadgeDrawable(
        private val id: BuiltInAppId,
    ) : Drawable() {

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.WHITE
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            val s = minOf(w, h)
            val rect = RectF(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
            val (topC, botC) = when (id) {
                BuiltInAppId.FILES -> Color.parseColor("#FFD066") to Color.parseColor("#FFB53B")
                BuiltInAppId.NOTES -> Color.parseColor("#FF726F") to Color.parseColor("#E74C4C")
                BuiltInAppId.CALCULATOR -> Color.parseColor("#71DA78") to Color.parseColor("#4CAF50")
                BuiltInAppId.BROWSER -> Color.parseColor("#5CA8FF") to Color.parseColor("#2E86FF")
                BuiltInAppId.MONITOR -> Color.parseColor("#3CE0CF") to Color.parseColor("#00B8A9")
                BuiltInAppId.SETTINGS -> Color.parseColor("#7A8BA3") to Color.parseColor("#5D6B82")
            }
            bgPaint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, topC, botC, Shader.TileMode.CLAMP)
            val radius = s * 0.27f
            canvas.drawRoundRect(rect, radius, radius, bgPaint)

            val cx = rect.centerX()
            val cy = rect.centerY()
            iconStroke.strokeWidth = (s * 0.068f).coerceAtLeast(1.4f)

            when (id) {
                BuiltInAppId.FILES -> {
                    val f = Path().apply {
                        moveTo(cx - s * 0.26f, cy - s * 0.19f)
                        lineTo(cx - s * 0.06f, cy - s * 0.19f)
                        lineTo(cx, cy - s * 0.11f)
                        lineTo(cx + s * 0.26f, cy - s * 0.11f)
                        lineTo(cx + s * 0.26f, cy + s * 0.20f)
                        lineTo(cx - s * 0.26f, cy + s * 0.20f)
                        close()
                    }
                    canvas.drawPath(f, iconFill)
                }
                BuiltInAppId.NOTES -> {
                    val doc = RectF(cx - s * 0.20f, cy - s * 0.24f, cx + s * 0.20f, cy + s * 0.24f)
                    canvas.drawRoundRect(doc, s * 0.06f, s * 0.06f, iconFill)
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#E74C4C")
                        strokeWidth = (s * 0.055f).coerceAtLeast(1.2f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(cx - s * 0.11f, cy - s * 0.08f, cx + s * 0.11f, cy - s * 0.08f, linePaint)
                    canvas.drawLine(cx - s * 0.11f, cy + s * 0.02f, cx + s * 0.11f, cy + s * 0.02f, linePaint)
                    canvas.drawLine(cx - s * 0.11f, cy + s * 0.12f, cx + s * 0.04f, cy + s * 0.12f, linePaint)
                }
                BuiltInAppId.CALCULATOR -> {
                    val r = s * 0.22f
                    canvas.drawRoundRect(RectF(cx - r, cy - r, cx + r, cy + r), s * 0.05f, s * 0.05f, iconStroke)
                    canvas.drawLine(cx - s * 0.13f, cy - s * 0.10f, cx - s * 0.04f, cy - s * 0.10f, iconStroke)
                    canvas.drawLine(cx - s * 0.085f, cy - s * 0.145f, cx - s * 0.085f, cy - s * 0.055f, iconStroke)
                    canvas.drawLine(cx + s * 0.04f, cy - s * 0.10f, cx + s * 0.13f, cy - s * 0.10f, iconStroke)
                    canvas.drawLine(cx - s * 0.12f, cy + s * 0.10f, cx - s * 0.04f, cy + s * 0.10f, iconStroke)
                    canvas.drawLine(cx + s * 0.04f, cy + s * 0.07f, cx + s * 0.12f, cy + s * 0.13f, iconStroke)
                    canvas.drawLine(cx + s * 0.12f, cy + s * 0.07f, cx + s * 0.04f, cy + s * 0.13f, iconStroke)
                }
                BuiltInAppId.BROWSER -> {
                    val r = s * 0.25f
                    canvas.drawCircle(cx, cy, r, iconStroke)
                    canvas.drawOval(RectF(cx - r * 0.48f, cy - r, cx + r * 0.48f, cy + r), iconStroke)
                    canvas.drawLine(cx - r, cy, cx + r, cy, iconStroke)
                }
                BuiltInAppId.MONITOR -> {
                    val chip = RectF(cx - s * 0.18f, cy - s * 0.18f, cx + s * 0.18f, cy + s * 0.18f)
                    canvas.drawRoundRect(chip, s * 0.05f, s * 0.05f, iconStroke)
                    canvas.drawRect(cx - s * 0.08f, cy - s * 0.08f, cx + s * 0.08f, cy + s * 0.08f, iconFill)
                    val p = s * 0.27f
                    canvas.drawLine(cx - s * 0.07f, cy - p, cx - s * 0.07f, cy - s * 0.18f, iconStroke)
                    canvas.drawLine(cx + s * 0.07f, cy - p, cx + s * 0.07f, cy - s * 0.18f, iconStroke)
                    canvas.drawLine(cx - s * 0.07f, cy + s * 0.18f, cx - s * 0.07f, cy + p, iconStroke)
                    canvas.drawLine(cx + s * 0.07f, cy + s * 0.18f, cx + s * 0.07f, cy + p, iconStroke)
                }
                BuiltInAppId.SETTINGS -> {
                    canvas.drawCircle(cx, cy, s * 0.17f, iconStroke)
                    canvas.drawCircle(cx, cy, s * 0.065f, iconFill)
                    for (deg in 0 until 360 step 45) {
                        val rad = Math.toRadians(deg.toDouble())
                        val sx = cx + (Math.cos(rad) * s * 0.19f).toFloat()
                        val sy = cy + (Math.sin(rad) * s * 0.19f).toFloat()
                        val ex = cx + (Math.cos(rad) * s * 0.26f).toFloat()
                        val ey = cy + (Math.sin(rad) * s * 0.26f).toFloat()
                        canvas.drawLine(sx, sy, ex, ey, iconStroke)
                    }
                }
            }
        }

        override fun setAlpha(alpha: Int) {
            bgPaint.alpha = alpha
            iconFill.alpha = alpha
            iconStroke.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            bgPaint.colorFilter = colorFilter
            iconFill.colorFilter = colorFilter
            iconStroke.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
