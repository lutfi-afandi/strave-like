package com.mecut.track.ui.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.mecut.track.ui.components.RouteProjection

enum class ShareTemplate(val label: String) { MINIMAL("Minimal"), BOLD("Bold"), CARD("Kartu") }

enum class OverlayColor(val label: String, val text: Int, val route: Int) {
    WHITE("Putih", Color.WHITE, Color.WHITE),
    ORANGE("Oranye", Color.WHITE, Color.parseColor("#FF5A1F")),
    DARK("Gelap", Color.parseColor("#111214"), Color.parseColor("#FF5A1F")),
}

/** Everything printed on the share image, already formatted. */
data class ShareContent(
    val title: String,
    val subtitle: String,
    val distanceKm: String,
    val duration: String,
    val speedValue: String,
    val speedUnit: String,
    val speedLabel: String,
    val elevation: String,
    val calories: String,
    val route: List<Pair<Double, Double>>,
)

/**
 * Draws share images with plain android.graphics so the output is pixel-exact
 * 1080x1920 (Instagram Story size) regardless of the phone's screen.
 */
object ShareRenderer {
    const val WIDTH = 1080
    const val HEIGHT = 1920

    private val black = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun render(
        content: ShareContent,
        template: ShareTemplate,
        color: OverlayColor,
        photo: Bitmap?,
        transparent: Boolean,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val onPhoto = photo != null && !transparent
        when {
            transparent -> Unit
            photo != null -> drawPhoto(c, photo)
            else -> drawBrandBackground(c)
        }
        val shadow = onPhoto || transparent
        when (template) {
            ShareTemplate.MINIMAL -> minimal(c, content, color, shadow)
            ShareTemplate.BOLD -> bold(c, content, color, shadow, onPhoto)
            ShareTemplate.CARD -> card(c, content, color)
        }
        return bmp
    }

    // ---------- backgrounds ----------

    private fun drawPhoto(c: Canvas, photo: Bitmap) {
        // Center-crop to 9:16.
        val target = WIDTH.toFloat() / HEIGHT
        val src = if (photo.width.toFloat() / photo.height > target) {
            val w = (photo.height * target).toInt()
            Rect((photo.width - w) / 2, 0, (photo.width + w) / 2, photo.height)
        } else {
            val h = (photo.width / target).toInt()
            Rect(0, (photo.height - h) / 2, photo.width, (photo.height + h) / 2)
        }
        c.drawBitmap(photo, src, Rect(0, 0, WIDTH, HEIGHT), Paint(Paint.FILTER_BITMAP_FLAG))
        // Soft scrims so white text stays readable on bright photos.
        val scrim = Paint()
        scrim.shader = LinearGradient(0f, 0f, 0f, 560f, 0x88000000.toInt(), 0, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, WIDTH.toFloat(), 560f, scrim)
        scrim.shader = LinearGradient(0f, HEIGHT - 900f, 0f, HEIGHT.toFloat(), 0, 0xAA000000.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, HEIGHT - 900f, WIDTH.toFloat(), HEIGHT.toFloat(), scrim)
    }

    private fun drawBrandBackground(c: Canvas) {
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
            Color.parseColor("#1F2126"), Color.parseColor("#0B0C0E"), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), p)
        p.shader = null
        p.color = Color.parseColor("#22FF5A1F")
        c.drawCircle(WIDTH * 0.9f, HEIGHT * 0.12f, 520f, p)
    }

    // ---------- templates ----------

    /** Strava-like centred sticker: three stats stacked, route underneath. */
    private fun minimal(c: Canvas, s: ShareContent, color: OverlayColor, shadow: Boolean) {
        val cx = WIDTH / 2f
        var y = 520f
        val rows = listOf("Jarak" to "${s.distanceKm} km", s.speedLabel to "${s.speedValue}${s.speedUnit}", "Waktu" to s.duration)
        for ((label, value) in rows) {
            text(c, label, cx, y, 40f, medium, color.text, Paint.Align.CENTER, shadow, alpha = 210)
            text(c, value, cx, y + 104f, 104f, black, color.text, Paint.Align.CENTER, shadow)
            y += 250f
        }
        route(c, s.route, RectF(cx - 260f, y, cx + 260f, y + 520f), color.route, 14f, shadow)
        text(c, "JEJAK", cx, y + 640f, 36f, black, color.text, Paint.Align.CENTER, shadow, alpha = 200, spacing = 0.4f)
    }

    /** Huge distance number with a large route, magazine-cover feel. */
    private fun bold(c: Canvas, s: ShareContent, color: OverlayColor, shadow: Boolean, onPhoto: Boolean) {
        val left = 80f
        text(c, s.title.uppercase(), left, 200f, 44f, black, color.text, Paint.Align.LEFT, shadow, spacing = 0.08f)
        text(c, s.subtitle, left, 258f, 34f, medium, color.text, Paint.Align.LEFT, shadow, alpha = 200)
        val distPaint = paint(300f, black, color.text, Paint.Align.LEFT, shadow)
        distPaint.letterSpacing = -0.04f
        c.drawText(s.distanceKm, left - 12f, 560f, distPaint)
        val w = distPaint.measureText(s.distanceKm)
        text(c, "KM", left + w + 8f, 560f, 72f, black, color.route, Paint.Align.LEFT, shadow)

        route(c, s.route, RectF(140f, 660f, WIDTH - 140f, 1460f), color.route, 18f, shadow)

        val cols = listOf(s.speedLabel to "${s.speedValue}${s.speedUnit}", "Waktu" to s.duration, "Elevasi" to s.elevation)
        val colW = (WIDTH - left * 2) / 3
        cols.forEachIndexed { i, (label, value) ->
            val x = left + colW * i
            text(c, label, x, 1640f, 36f, medium, color.text, Paint.Align.LEFT, shadow, alpha = 200)
            text(c, value, x, 1720f, 64f, black, color.text, Paint.Align.LEFT, shadow, maxWidth = colW - 24f)
        }
        if (!onPhoto) text(c, "JEJAK", WIDTH - left, 1840f, 30f, black, color.route, Paint.Align.RIGHT, false, spacing = 0.4f)
    }

    /** Frosted card at the bottom: mini route plus a 2x2 stat grid. */
    private fun card(c: Canvas, s: ShareContent, color: OverlayColor) {
        val dark = color != OverlayColor.DARK
        val cardRect = RectF(60f, HEIGHT - 760f, WIDTH - 60f, HEIGHT - 120f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (dark) Color.parseColor("#CC111214") else Color.parseColor("#EEFFFFFF")
        }
        c.drawRoundRect(cardRect, 56f, 56f, bg)
        val fg = if (dark) Color.WHITE else Color.parseColor("#111214")
        val pad = 60f
        text(c, s.title, cardRect.left + pad, cardRect.top + 100f, 52f, black, fg, Paint.Align.LEFT, false)
        text(c, s.subtitle, cardRect.left + pad, cardRect.top + 156f, 32f, medium, fg, Paint.Align.LEFT, false, alpha = 170)

        val routeBox = RectF(cardRect.left + pad, cardRect.top + 220f, cardRect.left + pad + 320f, cardRect.top + 540f)
        route(c, s.route, routeBox, color.route.takeIf { it != Color.WHITE } ?: Color.parseColor("#FF5A1F"), 12f, false)

        val gx = routeBox.right + 60f
        val gw = (cardRect.right - pad - gx) / 2
        val cells = listOf(
            "Jarak" to "${s.distanceKm} km", "Waktu" to s.duration,
            s.speedLabel to "${s.speedValue}${s.speedUnit}", "Elevasi" to s.elevation,
        )
        cells.forEachIndexed { i, (label, value) ->
            val x = gx + (i % 2) * gw
            val y = routeBox.top + 60f + (i / 2) * 190f
            text(c, label, x, y, 30f, medium, fg, Paint.Align.LEFT, false, alpha = 170)
            text(c, value, x, y + 72f, 56f, black, fg, Paint.Align.LEFT, false, maxWidth = gw - 24f)
        }
        text(c, "JEJAK", cardRect.right - pad, cardRect.bottom - 40f, 26f, black, Color.parseColor("#FF5A1F"), Paint.Align.RIGHT, false, spacing = 0.4f)
    }

    // ---------- helpers ----------

    private fun paint(size: Float, face: Typeface, color: Int, align: Paint.Align, shadow: Boolean) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; typeface = face; this.color = color; textAlign = align
            if (shadow) setShadowLayer(10f, 0f, 3f, 0x66000000)
        }

    private fun text(
        c: Canvas, value: String, x: Float, y: Float, size: Float, face: Typeface, color: Int,
        align: Paint.Align, shadow: Boolean, alpha: Int = 255, spacing: Float = 0f, maxWidth: Float = 0f,
    ) {
        val p = paint(size, face, color, align, shadow)
        p.alpha = alpha
        p.letterSpacing = spacing
        // Shrink long values (e.g. "12:34:56") so neighbouring columns never collide.
        if (maxWidth > 0) {
            val w = p.measureText(value)
            if (w > maxWidth) p.textSize = size * maxWidth / w
        }
        c.drawText(value, x, y, p)
    }

    private fun route(c: Canvas, latLon: List<Pair<Double, Double>>, box: RectF, color: Int, width: Float, shadow: Boolean) {
        val pts = RouteProjection.normalize(latLon)
        if (pts.isEmpty()) return
        val side = minOf(box.width(), box.height())
        val dx = box.centerX() - side / 2
        val dy = box.centerY() - side / 2
        val path = Path()
        pts.forEachIndexed { i, (x, y) ->
            if (i == 0) path.moveTo(dx + x * side, dy + y * side) else path.lineTo(dx + x * side, dy + y * side)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = width; this.color = color
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            if (shadow) setShadowLayer(12f, 0f, 4f, 0x55000000)
        }
        c.drawPath(path, p)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        val (sx, sy) = pts.first(); val (ex, ey) = pts.last()
        dot.color = Color.WHITE
        c.drawCircle(dx + ex * side, dy + ey * side, width * 1.3f, dot)
        dot.color = color
        c.drawCircle(dx + ex * side, dy + ey * side, width * 0.8f, dot)
        dot.color = color
        c.drawCircle(dx + sx * side, dy + sy * side, width * 1.0f, dot)
    }
}
