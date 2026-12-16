package com.satya.rajarani.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.satya.rajarani.R
import com.satya.rajarani.core.Role
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * A hand-made looking paper chit torn from a school notebook. Folded it shows only
 * the back of the paper; open it shows the role written in ink in Hindi and English.
 */
class ChitView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var role: Role? = null
        set(v) { field = v; invalidate() }
    var isOpen = false
        set(v) { field = v; invalidate() }
    /** Small face used on players' seats: text only, no picture. */
    var compact = false
        set(v) { field = v; invalidate() }
    var glow = false
        set(v) { field = v; invalidate() }
    var seed: Int = Random.nextInt()
        set(v) { field = v; pathDirty = true; invalidate() }

    private val dp = resources.displayMetrics.density
    private val paper = Path()
    private var pathDirty = true
    private val body = RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 0, 0) }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(255, 214, 92)
    }
    private val texture = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(grain(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val handBold: Typeface? = font(context, R.font.kalam_bold)
    private val hand: Typeface? = font(context, R.font.kalam_regular)
    private var dogEar = 0f

    init {
        // Blur mask filters (soft shadow, glow) need a software layer.
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        pathDirty = true
    }

    /** Animated turn-over to the open or folded face. */
    fun flip(open: Boolean, onHalf: (() -> Unit)? = null) {
        if (open == isOpen) return
        animate().cancel()
        val a = ObjectAnimator.ofFloat(this, SCALE_X, scaleX, 0f).setDuration(140)
        val b = ObjectAnimator.ofFloat(this, SCALE_X, 0f, 1f).setDuration(180)
        a.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                isOpen = open
                onHalf?.invoke()
            }
        })
        AnimatorSet().apply { playSequentially(a, b); start() }
    }

    private fun buildPath() {
        val w = width.toFloat()
        val h = height.toFloat()
        val m = min(w, h)
        val pad = m * 0.07f
        body.set(pad, pad * 0.8f, w - pad, h - pad * 1.2f)
        val rnd = Random(seed)
        paper.reset()
        val tear = body.height() * if (isOpen) 0.035f else 0.05f
        if (isOpen) {
            // Torn top edge, straight sides.
            paper.moveTo(body.left, body.top + rnd.nextFloat() * tear)
            var x = body.left
            while (x < body.right) {
                x = minOf(body.right, x + body.width() * (0.025f + rnd.nextFloat() * 0.04f))
                paper.lineTo(x, body.top + rnd.nextFloat() * tear)
            }
            paper.lineTo(body.right + rnd.nextFloat() * dp, body.bottom)
            paper.lineTo(body.left - rnd.nextFloat() * dp, body.bottom + rnd.nextFloat() * dp)
            paper.close()
            dogEar = 0f
        } else {
            // Folded chit: torn left edge, a small dog-ear on the top right.
            dogEar = min(body.width(), body.height()) * (0.14f + rnd.nextFloat() * 0.08f)
            paper.moveTo(body.left + rnd.nextFloat() * tear, body.top)
            paper.lineTo(body.right - dogEar, body.top + rnd.nextFloat() * dp)
            paper.lineTo(body.right, body.top + dogEar)
            paper.lineTo(body.right - rnd.nextFloat() * dp, body.bottom)
            var y = body.bottom
            paper.lineTo(body.left + rnd.nextFloat() * tear, y)
            while (y > body.top) {
                y = maxOf(body.top, y - body.height() * (0.05f + rnd.nextFloat() * 0.07f))
                paper.lineTo(body.left + rnd.nextFloat() * tear, y)
            }
            paper.close()
        }
        pathDirty = false
    }

    private var builtOpen = false

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        if (pathDirty || builtOpen != isOpen) {
            buildPath()
            builtOpen = isOpen
        }
        val m = min(width, height).toFloat()

        // Soft shadow under the paper.
        shadow.maskFilter = BlurMaskFilter(m * 0.05f, BlurMaskFilter.Blur.NORMAL)
        canvas.save()
        canvas.translate(m * 0.02f, m * 0.04f)
        canvas.drawPath(paper, shadow)
        canvas.restore()

        if (glow) {
            glowPaint.strokeWidth = m * 0.06f
            glowPaint.maskFilter = BlurMaskFilter(m * 0.06f, BlurMaskFilter.Blur.NORMAL)
            canvas.drawPath(paper, glowPaint)
        }

        if (isOpen) drawOpen(canvas) else drawFolded(canvas)
    }

    private fun drawFolded(c: Canvas) {
        val mid = body.centerY()
        fill.color = Color.WHITE
        fill.shader = LinearGradient(0f, body.top, 0f, mid, PAPER_HI, PAPER_CREASE_TOP, Shader.TileMode.CLAMP)
        c.save()
        c.clipPath(paper)
        c.drawRect(body.left - dp * 4, body.top - dp * 4, body.right + dp * 4, mid, fill)
        fill.shader = LinearGradient(0f, mid, 0f, body.bottom, PAPER_CREASE_BOTTOM, PAPER_LO, Shader.TileMode.CLAMP)
        c.drawRect(body.left - dp * 4, mid, body.right + dp * 4, body.bottom + dp * 4, fill)
        fill.shader = null
        c.drawRect(body.left - dp * 4, body.top - dp * 4, body.right + dp * 4, body.bottom + dp * 4, texture)

        // Notebook lines showing faintly through the paper.
        stroke.shader = null
        stroke.color = Color.argb(45, 70, 110, 170)
        stroke.strokeWidth = maxOf(1f, dp * 0.7f)
        val gap = body.height() / 5f
        var y = body.top + gap * 0.6f
        while (y < body.bottom) {
            c.drawLine(body.left, y, body.right, y, stroke)
            y += gap
        }
        // Ink faintly bleeding through, mirrored scribble.
        val rnd = Random(seed + 7)
        stroke.color = Color.argb(28, 25, 40, 90)
        stroke.strokeWidth = body.height() * 0.05f
        stroke.strokeCap = Paint.Cap.ROUND
        val sx = body.left + body.width() * (0.3f + rnd.nextFloat() * 0.1f)
        val sw = body.width() * 0.35f
        val p = Path()
        p.moveTo(sx, mid + body.height() * 0.2f)
        for (i in 1..6) {
            p.lineTo(sx + sw * i / 6f, mid + body.height() * (0.12f + rnd.nextFloat() * 0.18f))
        }
        c.drawPath(p, stroke)
        c.restore()

        // The fold crease.
        stroke.color = Color.argb(150, 120, 96, 50)
        stroke.strokeWidth = maxOf(1f, dp * 1.1f)
        c.drawLine(body.left + dp * 2, mid, body.right - dp, mid, stroke)
        stroke.color = Color.argb(170, 255, 252, 240)
        stroke.strokeWidth = maxOf(1f, dp * 0.8f)
        c.drawLine(body.left + dp * 2, mid - dp * 1.2f, body.right - dp, mid - dp * 1.2f, stroke)

        // Dog-ear: the corner folded over shows the back of the paper.
        if (dogEar > 0) {
            val ear = Path().apply {
                moveTo(body.right - dogEar, body.top)
                lineTo(body.right, body.top + dogEar)
                lineTo(body.right - dogEar * 0.92f, body.top + dogEar * 0.92f)
                close()
            }
            fill.color = Color.WHITE
            fill.shader = LinearGradient(
                body.right - dogEar, body.top, body.right, body.top + dogEar,
                Color.rgb(214, 196, 150), Color.rgb(246, 236, 208), Shader.TileMode.CLAMP,
            )
            c.drawPath(ear, fill)
            fill.shader = null
            stroke.color = Color.argb(90, 110, 85, 40)
            stroke.strokeWidth = maxOf(1f, dp * 0.6f)
            c.drawPath(ear, stroke)
        }
        stroke.color = Color.argb(70, 140, 115, 60)
        stroke.strokeWidth = maxOf(1f, dp * 0.6f)
        c.drawPath(paper, stroke)
    }

    private fun drawOpen(c: Canvas) {
        val r = role
        fill.color = Color.WHITE
        fill.shader = LinearGradient(0f, body.top, 0f, body.bottom, PAPER_HI, PAPER_OPEN_LO, Shader.TileMode.CLAMP)
        c.drawPath(paper, fill)
        fill.shader = null
        c.save()
        c.clipPath(paper)
        c.drawRect(body, texture)

        // Ruled lines and the red margin of a school notebook.
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = Color.argb(if (compact) 60 else 95, 70, 120, 190)
        stroke.strokeWidth = maxOf(1f, dp * 0.8f)
        val lines = if (compact) 4 else 9
        val gap = body.height() / lines
        var y = body.top + gap * 0.9f
        while (y < body.bottom) {
            c.drawLine(body.left, y, body.right, y, stroke)
            y += gap
        }
        stroke.color = Color.argb(if (compact) 80 else 130, 220, 70, 70)
        val mx = body.left + body.width() * 0.12f
        c.drawLine(mx, body.top, mx, body.bottom, stroke)

        // Old fold creases (it was folded in four).
        val cx = body.centerX()
        val cy = body.centerY()
        stroke.color = Color.argb(40, 90, 70, 30)
        stroke.strokeWidth = maxOf(1f, dp)
        c.drawLine(cx, body.top, cx, body.bottom, stroke)
        c.drawLine(body.left, cy, body.right, cy, stroke)
        stroke.color = Color.argb(70, 255, 255, 250)
        c.drawLine(cx + dp, body.top, cx + dp, body.bottom, stroke)
        c.drawLine(body.left, cy + dp, body.right, cy + dp, stroke)
        fill.color = Color.argb(14, 60, 40, 0)
        c.drawRect(body.left, body.top, cx, cy, fill)
        c.drawRect(cx, cy, body.right, body.bottom, fill)

        if (r != null) {
            if (compact) drawCompactFace(c, r) else drawFullFace(c, r)
        }
        c.restore()
        stroke.color = Color.argb(70, 140, 115, 60)
        stroke.strokeWidth = maxOf(1f, dp * 0.6f)
        c.drawPath(paper, stroke)
    }

    private fun drawFullFace(c: Canvas, r: Role) {
        val w = body.width()
        val h = body.height()
        val s = min(w * 0.62f, h * 0.36f)
        val box = RectF(body.centerX() - s / 2, body.top + h * 0.09f, body.centerX() + s / 2, body.top + h * 0.09f + s)
        Emblems.draw(c, r, box)

        val ink = inkOf(r)
        text.color = ink
        text.typeface = handBold
        fitText(r.hi, h * 0.17f, w * 0.86f)
        c.drawText(r.hi, body.centerX(), body.top + h * 0.64f, text)
        text.typeface = handBold
        text.letterSpacing = 0.08f
        fitText(r.en.uppercase(), h * 0.085f, w * 0.8f)
        c.drawText(r.en.uppercase(), body.centerX(), body.top + h * 0.76f, text)
        text.letterSpacing = 0f
        text.typeface = hand
        text.color = Color.argb(220, 40, 40, 60)
        val pts = "${r.points} अंक  •  ${r.points} pts"
        fitText(pts, h * 0.065f, w * 0.86f)
        c.drawText(pts, body.centerX(), body.top + h * 0.9f, text)
        // Underline stroke, as if drawn with a pen.
        stroke.color = Color.argb(150, Color.red(ink), Color.green(ink), Color.blue(ink))
        stroke.strokeWidth = h * 0.012f
        stroke.strokeCap = Paint.Cap.ROUND
        val u = Path()
        val uy = body.top + h * 0.795f
        u.moveTo(body.centerX() - w * 0.25f, uy)
        u.quadTo(body.centerX(), uy + h * 0.015f, body.centerX() + w * 0.27f, uy - h * 0.008f)
        c.drawPath(u, stroke)
    }

    private fun drawCompactFace(c: Canvas, r: Role) {
        val w = body.width()
        val h = body.height()
        text.color = inkOf(r)
        text.typeface = handBold
        fitText(r.hi, h * 0.42f, w * 0.86f)
        c.drawText(r.hi, body.centerX(), body.top + h * 0.5f, text)
        fitText(r.en.uppercase(), h * 0.22f, w * 0.8f)
        c.drawText(r.en.uppercase(), body.centerX(), body.top + h * 0.74f, text)
        text.typeface = hand
        text.color = Color.argb(210, 40, 40, 60)
        fitText(r.points.toString(), h * 0.19f, w * 0.8f)
        c.drawText(r.points.toString(), body.centerX(), body.top + h * 0.95f, text)
    }

    private fun fitText(s: String, size: Float, maxW: Float) {
        text.textSize = size
        val tw = text.measureText(s)
        if (tw > maxW) text.textSize = size * maxW / tw
    }

    companion object {
        private val PAPER_HI = Color.rgb(253, 248, 232)
        private val PAPER_LO = Color.rgb(240, 228, 196)
        private val PAPER_OPEN_LO = Color.rgb(242, 231, 203)
        private val PAPER_CREASE_TOP = Color.rgb(232, 218, 182)
        private val PAPER_CREASE_BOTTOM = Color.rgb(214, 197, 156)

        fun inkOf(r: Role): Int = when (r) {
            Role.RAJA -> Color.rgb(170, 28, 28)
            Role.MANTRI -> Color.rgb(26, 58, 138)
            Role.SIPAHI -> Color.rgb(27, 94, 32)
            Role.CHOR -> Color.rgb(28, 28, 28)
        }

        private var grainBmp: Bitmap? = null

        /** Paper fibre speckles, shared by all chits. */
        fun grain(): Bitmap {
            grainBmp?.let { return it }
            val size = 128
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val rnd = Random(42)
            val px = IntArray(size * size) {
                val v = rnd.nextInt(100)
                when {
                    v < 6 -> Color.argb(18 + rnd.nextInt(18), 90, 70, 30)
                    v < 10 -> Color.argb(30, 255, 255, 255)
                    else -> Color.TRANSPARENT
                }
            }
            bmp.setPixels(px, 0, size, 0, 0, size, size)
            grainBmp = bmp
            return bmp
        }

        private val fonts = mutableMapOf<Int, Typeface?>()
        fun font(context: Context, id: Int): Typeface? =
            fonts.getOrPut(id) { try { ResourcesCompat.getFont(context, id) } catch (_: Exception) { null } }
    }
}

/** Ink drawings for each role: crown, scroll, shield and the thief's mask. */
object Emblems {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    fun draw(c: Canvas, r: Role, b: RectF) = when (r) {
        Role.RAJA -> crown(c, b)
        Role.MANTRI -> scroll(c, b)
        Role.SIPAHI -> shield(c, b)
        Role.CHOR -> mask(c, b)
    }

    private fun RectF.x(f: Float) = left + width() * f
    private fun RectF.y(f: Float) = top + height() * f

    fun crown(c: Canvas, b: RectF) {
        val w = b.width()
        val p = Path().apply {
            moveTo(b.x(0.12f), b.y(0.78f))
            lineTo(b.x(0.05f), b.y(0.32f))
            lineTo(b.x(0.30f), b.y(0.55f))
            lineTo(b.x(0.50f), b.y(0.16f))
            lineTo(b.x(0.70f), b.y(0.55f))
            lineTo(b.x(0.95f), b.y(0.32f))
            lineTo(b.x(0.88f), b.y(0.78f))
            close()
        }
        val gold = LinearGradient(0f, b.top, 0f, b.bottom, Color.rgb(255, 224, 120), Color.rgb(196, 134, 24), Shader.TileMode.CLAMP)
        fill.shader = gold
        c.drawPath(p, fill)
        val band = RectF(b.x(0.1f), b.y(0.76f), b.x(0.9f), b.y(0.94f))
        c.drawRoundRect(band, w * 0.03f, w * 0.03f, fill)
        fill.shader = null
        line.color = Color.rgb(110, 62, 0)
        line.strokeWidth = w * 0.035f
        c.drawPath(p, line)
        c.drawRoundRect(band, w * 0.03f, w * 0.03f, line)
        for ((fx, fy) in listOf(0.05f to 0.3f, 0.5f to 0.13f, 0.95f to 0.3f)) {
            fill.color = Color.rgb(255, 214, 90)
            c.drawCircle(b.x(fx), b.y(fy), w * 0.065f, fill)
            c.drawCircle(b.x(fx), b.y(fy), w * 0.065f, line)
        }
        fill.color = Color.rgb(200, 20, 40)
        c.drawCircle(b.x(0.5f), b.y(0.85f), w * 0.06f, fill)
        fill.color = Color.rgb(20, 110, 190)
        c.drawCircle(b.x(0.28f), b.y(0.85f), w * 0.04f, fill)
        c.drawCircle(b.x(0.72f), b.y(0.85f), w * 0.04f, fill)
        fill.color = Color.rgb(30, 140, 70)
        c.drawCircle(b.x(0.5f), b.y(0.52f), w * 0.05f, fill)
        line.strokeWidth = w * 0.02f
        c.drawCircle(b.x(0.5f), b.y(0.52f), w * 0.05f, line)
    }

    fun scroll(c: Canvas, b: RectF) {
        val w = b.width()
        val ink = Color.rgb(26, 58, 138)
        fill.shader = null
        fill.color = Color.rgb(255, 244, 210)
        val sheet = RectF(b.x(0.2f), b.y(0.14f), b.x(0.8f), b.y(0.86f))
        c.drawRect(sheet, fill)
        line.color = ink
        line.strokeWidth = w * 0.03f
        c.drawRect(sheet, line)
        fill.shader = LinearGradient(0f, 0f, 0f, b.height() * 0.12f, Color.rgb(236, 210, 150), Color.rgb(190, 150, 80), Shader.TileMode.MIRROR)
        for (top in listOf(0.06f, 0.8f)) {
            val roll = RectF(b.x(0.12f), b.y(top), b.x(0.88f), b.y(top + 0.13f))
            c.drawRoundRect(roll, w * 0.06f, w * 0.06f, fill)
            c.drawRoundRect(roll, w * 0.06f, w * 0.06f, line)
        }
        fill.shader = null
        line.strokeWidth = w * 0.025f
        for ((i, fy) in listOf(0.3f, 0.4f, 0.5f, 0.6f).withIndex()) {
            val end = if (i == 3) 0.52f else 0.7f
            c.drawLine(b.x(0.3f), b.y(fy), b.x(end), b.y(fy), line)
        }
        // Wax seal.
        fill.color = Color.rgb(180, 30, 30)
        c.drawCircle(b.x(0.64f), b.y(0.7f), w * 0.075f, fill)
        line.color = Color.rgb(120, 10, 10)
        line.strokeWidth = w * 0.015f
        c.drawCircle(b.x(0.64f), b.y(0.7f), w * 0.045f, line)
        // Quill.
        val q = Path().apply {
            moveTo(b.x(0.92f), b.y(0.02f))
            quadTo(b.x(0.98f), b.y(0.3f), b.x(0.7f), b.y(0.5f))
            quadTo(b.x(0.8f), b.y(0.2f), b.x(0.92f), b.y(0.02f))
            close()
        }
        fill.color = Color.rgb(250, 250, 255)
        c.drawPath(q, fill)
        line.color = ink
        line.strokeWidth = w * 0.02f
        c.drawPath(q, line)
        c.drawLine(b.x(0.9f), b.y(0.08f), b.x(0.66f), b.y(0.58f), line)
    }

    fun shield(c: Canvas, b: RectF) {
        val w = b.width()
        // Two crossed lathis behind the shield.
        line.color = Color.rgb(120, 72, 30)
        line.strokeWidth = w * 0.06f
        c.drawLine(b.x(0.08f), b.y(0.08f), b.x(0.92f), b.y(0.92f), line)
        c.drawLine(b.x(0.92f), b.y(0.08f), b.x(0.08f), b.y(0.92f), line)
        val p = Path().apply {
            moveTo(b.x(0.18f), b.y(0.16f))
            lineTo(b.x(0.5f), b.y(0.06f))
            lineTo(b.x(0.82f), b.y(0.16f))
            lineTo(b.x(0.82f), b.y(0.46f))
            quadTo(b.x(0.82f), b.y(0.8f), b.x(0.5f), b.y(0.95f))
            quadTo(b.x(0.18f), b.y(0.8f), b.x(0.18f), b.y(0.46f))
            close()
        }
        fill.shader = LinearGradient(0f, b.top, 0f, b.bottom, Color.rgb(110, 190, 110), Color.rgb(30, 110, 40), Shader.TileMode.CLAMP)
        c.drawPath(p, fill)
        fill.shader = null
        line.color = Color.rgb(20, 70, 25)
        line.strokeWidth = w * 0.035f
        c.drawPath(p, line)
        // Gold star.
        val star = Path()
        val cx = b.x(0.5f)
        val cy = b.y(0.48f)
        for (i in 0 until 10) {
            val rad = if (i % 2 == 0) w * 0.19f else w * 0.08f
            val a = Math.PI / 2 + i * Math.PI / 5
            val x = cx + (rad * cos(a)).toFloat()
            val y = cy - (rad * sin(a)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        fill.color = Color.rgb(255, 210, 70)
        c.drawPath(star, fill)
        line.color = Color.rgb(140, 90, 0)
        line.strokeWidth = w * 0.015f
        c.drawPath(star, line)
    }

    fun mask(c: Canvas, b: RectF) {
        val w = b.width()
        // Money bag with the rupee sign.
        fill.color = Color.rgb(150, 110, 70)
        val bag = Path().apply {
            moveTo(b.x(0.42f), b.y(0.52f))
            lineTo(b.x(0.58f), b.y(0.52f))
            quadTo(b.x(0.86f), b.y(0.64f), b.x(0.8f), b.y(0.86f))
            quadTo(b.x(0.5f), b.y(1.02f), b.x(0.2f), b.y(0.86f))
            quadTo(b.x(0.14f), b.y(0.64f), b.x(0.42f), b.y(0.52f))
            close()
        }
        c.drawPath(bag, fill)
        line.color = Color.rgb(70, 45, 20)
        line.strokeWidth = w * 0.025f
        c.drawPath(bag, line)
        c.drawLine(b.x(0.38f), b.y(0.55f), b.x(0.62f), b.y(0.55f), line)
        txt.color = Color.rgb(255, 230, 150)
        txt.textSize = w * 0.22f
        c.drawText("₹", b.x(0.5f), b.y(0.86f), txt)

        // Bandit's eye mask.
        val m = Path().apply {
            moveTo(b.x(0.06f), b.y(0.22f))
            quadTo(b.x(0.5f), b.y(0.04f), b.x(0.94f), b.y(0.22f))
            lineTo(b.x(0.9f), b.y(0.38f))
            quadTo(b.x(0.7f), b.y(0.5f), b.x(0.5f), b.y(0.36f))
            quadTo(b.x(0.3f), b.y(0.5f), b.x(0.1f), b.y(0.38f))
            close()
        }
        fill.color = Color.rgb(25, 25, 30)
        c.drawPath(m, fill)
        fill.color = Color.rgb(250, 244, 226)
        c.drawOval(RectF(b.x(0.2f), b.y(0.22f), b.x(0.4f), b.y(0.33f)), fill)
        c.drawOval(RectF(b.x(0.6f), b.y(0.22f), b.x(0.8f), b.y(0.33f)), fill)
        // Mask ties.
        line.color = Color.rgb(25, 25, 30)
        line.strokeWidth = w * 0.03f
        c.drawLine(b.x(0.07f), b.y(0.28f), b.x(0.0f), b.y(0.42f), line)
        c.drawLine(b.x(0.07f), b.y(0.28f), b.x(0.03f), b.y(0.46f), line)
    }
}
