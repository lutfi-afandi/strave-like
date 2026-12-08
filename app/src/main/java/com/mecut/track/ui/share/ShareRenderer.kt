package com.mecut.track.ui.share

import android.content.Context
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
import androidx.core.content.res.ResourcesCompat
import com.mecut.track.R
import com.mecut.track.ui.components.RouteProjection
import com.mecut.track.ui.components.TopoLines

enum class ShareTemplate(val label: String) { MINIMAL("Minimal"), BOLD("Bold"), CARD("Kartu") }

enum class OverlayColor(val label: String, val text: Int, val route: Int) {
    WHITE("Putih", Color.WHITE, Color.WHITE),
    EMERALD("Emerald", Color.WHITE, Color.parseColor("#34D399")),
    INK("Tinta", Color.parseColor("#0E1A16"), Color.parseColor("#059669")),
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
 * Draws share images with android.graphics so the output is pixel-exact 1080x1920
 * (Instagram Story size) on every phone. The overlay is rendered separately as a movable
 * [Sticker] and composed over the background at export time.
 */
object ShareRenderer {
    const val WIDTH = 1080
    const val HEIGHT = 1920
    private const val EMERALD = 0xFF059669.toInt()
    private const val EMERALD_LIGHT = 0xFF34D399.toInt()
    private const val EMERALD_DEEP = 0xFF047857.toInt()

    private const val AMBER = 0xFFF4A63B.toInt()

    private class Faces(val display: Typeface, val bold: Typeface, val semi: Typeface, val medium: Typeface, val script: Typeface)
    private var faces: Faces? = null

    private fun faces(context: Context): Faces = faces ?: Faces(
        display = ResourcesCompat.getFont(context, R.font.raleway_extrabold) ?: Typeface.DEFAULT_BOLD,
        bold = ResourcesCompat.getFont(context, R.font.poppins_bold) ?: Typeface.DEFAULT_BOLD,
        semi = ResourcesCompat.getFont(context, R.font.poppins_semibold) ?: Typeface.DEFAULT_BOLD,
        medium = ResourcesCompat.getFont(context, R.font.poppins_medium) ?: Typeface.DEFAULT,
        script = ResourcesCompat.getFont(context, R.font.kaushan_script) ?: Typeface.DEFAULT_BOLD,
    ).also { faces = it }

    /** The overlay (stats, route, wordmark) cropped to its visible pixels; [home] is where the
     *  template places it on the 1080×1920 canvas. Users move/scale/rotate it like a story sticker. */
    class Sticker(val bitmap: Bitmap, val home: RectF)

    /** Sticker placement on the 1080×1920 canvas: centre point, scale, rotation in degrees. */
    data class StickerTransform(val cx: Float, val cy: Float, val scale: Float = 1f, val rotation: Float = 0f) {
        companion object {
            fun home(s: Sticker) = StickerTransform(s.home.centerX(), s.home.centerY())
        }
    }

    /** Photo or brand background; null for the transparent "Stiker" mode. */
    fun renderBackground(color: OverlayColor, photo: Bitmap?, transparent: Boolean): Bitmap? {
        if (transparent) return null
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (photo != null) drawPhoto(c, photo) else drawBrandBackground(c, color)
        return bmp
    }

    /** Draws [template] on a transparent canvas and crops it to the drawn pixels. */
    fun renderSticker(context: Context, content: ShareContent, template: ShareTemplate, color: OverlayColor, shadow: Boolean): Sticker {
        val f = faces(context)
        val full = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(full)
        when (template) {
            ShareTemplate.MINIMAL -> minimal(c, f, content, color, shadow)
            ShareTemplate.BOLD -> bold(c, f, content, color, shadow)
            ShareTemplate.CARD -> card(c, f, content, color)
        }
        val bounds = opaqueBounds(full)
        val cropped = Bitmap.createBitmap(full, bounds.left, bounds.top, bounds.width(), bounds.height())
        if (cropped !== full) full.recycle()
        return Sticker(cropped, RectF(bounds))
    }

    /** Final image exactly as previewed: background, then the sticker at [t]. */
    fun compose(background: Bitmap?, sticker: Sticker, t: StickerTransform): Bitmap {
        val out = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        background?.let { c.drawBitmap(it, 0f, 0f, null) }
        c.save()
        c.translate(t.cx, t.cy)
        c.rotate(t.rotation)
        c.scale(t.scale, t.scale)
        c.drawBitmap(sticker.bitmap, -sticker.bitmap.width / 2f, -sticker.bitmap.height / 2f,
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        c.restore()
        return out
    }

    /** Smallest rectangle holding every visibly drawn pixel (shadows included), with a little margin. */
    private fun opaqueBounds(bmp: Bitmap): Rect {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((px[row + x] ushr 24) > 6) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    maxY = y
                }
            }
        }
        if (maxX < 0) return Rect(0, 0, w, h)
        val m = 12
        return Rect((minX - m).coerceAtLeast(0), (minY - m).coerceAtLeast(0), (maxX + m + 1).coerceAtMost(w), (maxY + m + 1).coerceAtMost(h))
    }

    // ---------- backgrounds ----------

    private fun drawPhoto(c: Canvas, photo: Bitmap) {
        val target = WIDTH.toFloat() / HEIGHT
        val src = if (photo.width.toFloat() / photo.height > target) {
            val w = (photo.height * target).toInt()
            Rect((photo.width - w) / 2, 0, (photo.width + w) / 2, photo.height)
        } else {
            val h = (photo.width / target).toInt()
            Rect(0, (photo.height - h) / 2, photo.width, (photo.height + h) / 2)
        }
        c.drawBitmap(photo, src, Rect(0, 0, WIDTH, HEIGHT), Paint(Paint.FILTER_BITMAP_FLAG))
        val scrim = Paint()
        scrim.shader = LinearGradient(0f, 0f, 0f, 560f, 0x88000000.toInt(), 0, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, WIDTH.toFloat(), 560f, scrim)
        scrim.shader = LinearGradient(0f, HEIGHT - 900f, 0f, HEIGHT.toFloat(), 0, 0xB0000000.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, HEIGHT - 900f, WIDTH.toFloat(), HEIGHT.toFloat(), scrim)
    }

    /** Deep emerald (or paper, for ink text) with topographic contour lines. */
    private fun drawBrandBackground(c: Canvas, color: OverlayColor) {
        val light = color == OverlayColor.INK
        val p = Paint()
        p.shader = if (light) LinearGradient(0f, 0f, 0f, HEIGHT.toFloat(),
            Color.parseColor("#F5F7F2"), Color.parseColor("#D3F1E3"), Shader.TileMode.CLAMP)
        else LinearGradient(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
            Color.parseColor("#065F46"), Color.parseColor("#022C22"), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), p)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f
            this.color = if (light) 0x1F059669 else 0x2634D399
        }
        val side = HEIGHT.toFloat()
        TopoLines.loops(seed = 5, hills = 3, rings = 9).forEach { loop ->
            val path = Path()
            loop.forEachIndexed { i, (x, y) ->
                val px = x * side - (side - WIDTH) / 2; val py = y * side
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            c.drawPath(path, line)
        }
    }

    // ---------- templates ----------

    /** Strava-like centred sticker: three stats stacked, route underneath. */
    private fun minimal(c: Canvas, f: Faces, s: ShareContent, color: OverlayColor, shadow: Boolean) {
        val cx = WIDTH / 2f
        scriptText(c, s.title, cx, 300f, 92f, f.script, gradientFor(color), outline = null, align = Paint.Align.CENTER,
            shadow = true, maxWidth = WIDTH - 160f)
        var y = 420f
        val rows = listOf("Jarak" to "${s.distanceKm} km", s.speedLabel to "${s.speedValue}${s.speedUnit}", "Waktu" to s.duration)
        for ((label, value) in rows) {
            text(c, label.uppercase(), cx, y, 34f, f.medium, color.text, Paint.Align.CENTER, shadow, alpha = 200, spacing = 0.18f)
            text(c, value, cx, y + 112f, 108f, f.bold, color.text, Paint.Align.CENTER, shadow, spacing = -0.02f)
            y += 240f
        }
        // y ends at 1140: route box 1170..1670, wordmark at 1790 (canvas is 1920 tall).
        route(c, s.route, RectF(cx - 250f, y + 30f, cx + 250f, y + 530f), color.route, 14f, shadow)
        wordmark(c, f, cx, y + 650f, color.text, Paint.Align.CENTER, shadow)
    }

    /** Huge distance number with a large route: magazine-cover feel. */
    private fun bold(c: Canvas, f: Faces, s: ShareContent, color: OverlayColor, shadow: Boolean) {
        val left = 80f
        scriptText(c, s.title, left, 220f, 84f, f.script, intArrayOf(color.text, color.text), outline = outlineFor(color),
            align = Paint.Align.LEFT, shadow = true, maxWidth = WIDTH - left * 2)
        text(c, s.subtitle, left, 282f, 34f, f.medium, color.text, Paint.Align.LEFT, shadow, alpha = 200)
        val dist = paint(300f, f.bold, color.text, Paint.Align.LEFT, true).apply {
            letterSpacing = -0.05f
            val g = gradientFor(color)
            shader = LinearGradient(0f, 580f - 220f, 0f, 580f, g[0], g[1], Shader.TileMode.CLAMP)
        }
        c.drawText(s.distanceKm, left - 14f, 580f, dist)
        val w = dist.measureText(s.distanceKm)
        text(c, "km", left + w + 6f, 580f, 80f, f.semi, if (color == OverlayColor.WHITE) color.text else color.route, Paint.Align.LEFT, shadow)

        route(c, s.route, RectF(150f, 680f, WIDTH - 150f, 1460f), color.route, 18f, shadow)

        val cols = listOf(s.speedLabel to "${s.speedValue}${s.speedUnit}", "Waktu" to s.duration, "Elevasi" to s.elevation)
        val colW = (WIDTH - left * 2) / 3
        cols.forEachIndexed { i, (label, value) ->
            val x = left + colW * i
            text(c, label.uppercase(), x, 1640f, 30f, f.medium, color.text, Paint.Align.LEFT, shadow, alpha = 200, spacing = 0.15f)
            text(c, value, x, 1716f, 60f, f.bold, color.text, Paint.Align.LEFT, shadow, maxWidth = colW - 24f)
        }
        wordmark(c, f, WIDTH - left, 1840f, color.text, Paint.Align.RIGHT, shadow)
    }

    /** Rounded card at the bottom: mini route on a contour tile plus a 2x2 stat grid. */
    private fun card(c: Canvas, f: Faces, s: ShareContent, color: OverlayColor) {
        val lightCard = color == OverlayColor.INK
        val cardRect = RectF(60f, HEIGHT - 760f, WIDTH - 60f, HEIGHT - 120f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (lightCard) Color.parseColor("#F2FFFFFF") else Color.parseColor("#E60E1A16")
        }
        c.drawRoundRect(cardRect, 56f, 56f, bg)
        val fg = if (lightCard) Color.parseColor("#0E1A16") else Color.WHITE
        val pad = 60f
        scriptText(c, s.title, cardRect.left + pad, cardRect.top + 112f, 66f, f.script,
            if (lightCard) intArrayOf(EMERALD_DEEP, EMERALD) else intArrayOf(Color.WHITE, EMERALD_LIGHT),
            outline = null, align = Paint.Align.LEFT, shadow = false, maxWidth = cardRect.width() - pad * 2)
        text(c, s.subtitle, cardRect.left + pad, cardRect.top + 166f, 32f, f.medium, fg, Paint.Align.LEFT, false, alpha = 170)

        val tile = RectF(cardRect.left + pad, cardRect.top + 210f, cardRect.left + pad + 320f, cardRect.top + 530f)
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (lightCard) Color.parseColor("#D3F1E3") else Color.parseColor("#14FFFFFF")
        }
        c.drawRoundRect(tile, 36f, 36f, tilePaint)
        val inset = RectF(tile.left + 36f, tile.top + 36f, tile.right - 36f, tile.bottom - 36f)
        route(c, s.route, inset, if (lightCard) EMERALD else EMERALD_LIGHT, 11f, false)

        val gx = tile.right + 56f
        val gw = (cardRect.right - pad - gx) / 2
        val cells = listOf(
            "Jarak" to "${s.distanceKm} km", "Waktu" to s.duration,
            s.speedLabel to "${s.speedValue}${s.speedUnit}", "Elevasi" to s.elevation,
        )
        cells.forEachIndexed { i, (label, value) ->
            val x = gx + (i % 2) * gw
            val y = tile.top + 56f + (i / 2) * 180f
            text(c, label.uppercase(), x, y, 26f, f.medium, fg, Paint.Align.LEFT, false, alpha = 160, spacing = 0.15f)
            text(c, value, x, y + 70f, 52f, f.bold, fg, Paint.Align.LEFT, false, maxWidth = gw - 20f)
        }
        wordmark(c, f, cardRect.right - pad, cardRect.bottom - 44f, if (lightCard) EMERALD else EMERALD_LIGHT, Paint.Align.RIGHT, false)
    }

    // ---------- helpers ----------

    /** "jejak." in brush script with an amber full stop (the finish marker). */
    private fun wordmark(c: Canvas, f: Faces, x: Float, y: Float, color: Int, align: Paint.Align, shadow: Boolean) {
        val word = paint(64f, f.script, color, Paint.Align.LEFT, shadow)
        val dot = paint(64f, f.script, AMBER, Paint.Align.LEFT, shadow)
        val total = word.measureText("jejak") + dot.measureText(".")
        val start = when (align) {
            Paint.Align.CENTER -> x - total / 2
            Paint.Align.RIGHT -> x - total
            else -> x
        }
        c.drawText("jejak", start, y, word)
        c.drawText(".", start + word.measureText("jejak"), y, dot)
    }

    /** Vertical fill gradient (top, bottom) for headline text in each overlay colour. */
    private fun gradientFor(color: OverlayColor) = when (color) {
        OverlayColor.WHITE -> intArrayOf(Color.WHITE, Color.parseColor("#D3F1E3"))
        OverlayColor.EMERALD -> intArrayOf(Color.WHITE, Color.parseColor("#6EE7B7"))
        OverlayColor.INK -> intArrayOf(Color.parseColor("#0E1A16"), Color.parseColor("#047857"))
    }

    private fun outlineFor(color: OverlayColor) = when (color) {
        OverlayColor.INK -> Color.parseColor("#A7E3C8")
        else -> EMERALD
    }

    /**
     * Brush-script line: optional outline stroked first (carrying the shadow), then a gradient fill on top.
     * Long titles shrink to fit [maxWidth].
     */
    private fun scriptText(
        c: Canvas, value: String, x: Float, y: Float, size: Float, face: Typeface, gradient: IntArray,
        outline: Int?, align: Paint.Align, shadow: Boolean, maxWidth: Float,
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; textAlign = align }
        if (fill.measureText(value) > maxWidth) fill.textSize = size * maxWidth / fill.measureText(value)
        val top = y - fill.textSize
        if (outline != null) {
            val stroke = Paint(fill).apply {
                style = Paint.Style.STROKE; strokeWidth = fill.textSize * 0.14f; strokeJoin = Paint.Join.ROUND
                this.color = outline
                if (shadow) setShadowLayer(18f, 0f, 8f, 0x55000000)
            }
            c.drawText(value, x, y, stroke)
        } else if (shadow) {
            fill.setShadowLayer(16f, 0f, 6f, 0x55000000)
        }
        fill.color = gradient[0]
        fill.shader = LinearGradient(0f, top, 0f, y, gradient[0], gradient[1], Shader.TileMode.CLAMP)
        c.drawText(value, x, y, fill)
    }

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
        // Finish marker: ringed dot at the last point.
        val (ex, ey) = pts.last()
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        dot.color = color
        c.drawCircle(dx + ex * side, dy + ey * side, width * 1.4f, dot)
        dot.color = Color.WHITE
        c.drawCircle(dx + ex * side, dy + ey * side, width * 0.6f, dot)
    }
}
