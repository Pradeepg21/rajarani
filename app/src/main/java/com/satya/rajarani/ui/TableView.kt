package com.satya.rajarani.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.satya.rajarani.R
import com.satya.rajarani.core.Kind
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Round player badge with initial and a gold ring that glows on their turn. */
class AvatarView(context: Context) : View(context) {
    var initial = "?"
        set(v) { field = v; invalidate() }
    var color = Color.rgb(120, 30, 40)
        set(v) { field = v; invalidate() }
    var active = false
        set(v) {
            if (field == v) return
            field = v
            if (v) pulse.start() else { pulse.cancel(); glow = 0f }
            invalidate()
        }
    var badge: String? = null
        set(v) { field = v; invalidate() }

    private var glow = 0f
    private val pulse = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        addUpdateListener { glow = it.animatedValue as Float; invalidate() }
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = ChitView.font(context, R.font.yatra_one)
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.8f
        if (active) {
            p.shader = RadialGradient(cx, cy, r * 1.25f, intArrayOf(Color.argb((200 * glow).toInt() + 40, 255, 210, 80), Color.TRANSPARENT), floatArrayOf(0.6f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r * 1.25f, p)
            p.shader = null
        }
        p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.4f, lighten(color), color, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = r * if (active) 0.16f else 0.1f
        p.color = if (active) Color.rgb(255, 214, 92) else Color.rgb(212, 165, 55)
        c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.FILL
        t.textSize = r * 1.05f
        c.drawText(initial, cx, cy + r * 0.36f, t)
        badge?.let {
            val br = r * 0.36f
            val bx = cx + r * 0.75f
            val by = cy + r * 0.72f
            p.color = Color.rgb(30, 30, 40)
            c.drawCircle(bx, by, br, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = br * 0.18f
            p.color = Color.rgb(212, 165, 55)
            c.drawCircle(bx, by, br, p)
            p.style = Paint.Style.FILL
            val ts = t.textSize
            t.textSize = br * 1.05f
            t.typeface = android.graphics.Typeface.DEFAULT_BOLD
            c.drawText(it, bx, by + br * 0.38f, t)
            t.textSize = ts
            t.typeface = ChitView.font(context, R.font.yatra_one)
        }
    }

    private fun lighten(c: Int): Int {
        fun ch(v: Int) = min(255, v + (255 - v) / 3)
        return Color.rgb(ch(Color.red(c)), ch(Color.green(c)), ch(Color.blue(c)))
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        pulse.cancel()
    }
}

/** A player's place at the table: avatar, name, score and the chit they hold. */
class SeatView(context: Context) : LinearLayout(context) {
    val avatar = AvatarView(context)
    val name = TextView(context)
    val score = TextView(context)
    val chit = ChitView(context).apply { compact = true; visibility = INVISIBLE }
    val status = TextView(context)
    private val dp = resources.displayMetrics.density
    private var pulse: ObjectAnimator? = null

    var selectable = false
        set(v) {
            if (field == v) return
            field = v
            updateBg()
            if (v) {
                pulse = ObjectAnimator.ofFloat(this, "pulseScale", 1f, 1.06f).apply {
                    duration = 600; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start()
                }
            } else {
                pulse?.cancel(); pulse = null; scaleX = 1f; scaleY = 1f
            }
        }
    var picked = false
        set(v) { field = v; updateBg() }

    @Suppress("unused")
    fun setPulseScale(s: Float) { scaleX = s; scaleY = s }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        clipChildren = false
        name.setTextColor(Color.WHITE)
        name.typeface = android.graphics.Typeface.DEFAULT_BOLD
        name.gravity = Gravity.CENTER
        name.maxLines = 1
        name.ellipsize = TextUtils.TruncateAt.END
        score.setTextColor(Color.rgb(245, 210, 122))
        score.gravity = Gravity.CENTER
        score.typeface = android.graphics.Typeface.DEFAULT_BOLD
        status.setTextColor(Color.rgb(40, 20, 0))
        status.gravity = Gravity.CENTER
        status.background = GradientDrawable().apply {
            cornerRadius = 20 * dp
            setColor(Color.rgb(245, 210, 122))
        }
        status.setPadding((6 * dp).toInt(), 0, (6 * dp).toInt(), 0)
        status.maxLines = 1
        status.visibility = INVISIBLE
        addView(avatar)
        addView(name)
        addView(score)
        addView(chit)
        addView(status)
        updateBg()
    }

    private fun updateBg() {
        background = GradientDrawable().apply {
            cornerRadius = 16 * dp
            when {
                picked -> { setColor(Color.argb(150, 160, 20, 20)); setStroke((3 * dp).toInt(), Color.rgb(255, 90, 80)) }
                selectable -> { setColor(Color.argb(90, 120, 10, 10)); setStroke((2 * dp).toInt(), Color.rgb(255, 140, 120), 8 * dp, 5 * dp) }
                else -> { setColor(Color.argb(70, 0, 0, 0)); setStroke((1 * dp).toInt(), Color.argb(90, 212, 165, 55)) }
            }
        }
    }

    /** Sizes every child for a seat of [w] x [h] pixels. */
    fun sizeFor(w: Int, h: Int) {
        val pad = (h * 0.035f).toInt()
        setPadding(pad, pad, pad, pad)
        val av = (h * 0.30f).toInt()
        avatar.layoutParams = LayoutParams(av, av)
        val nameSp = h * 0.085f / resources.displayMetrics.scaledDensity
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, nameSp)
        name.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        score.setTextSize(TypedValue.COMPLEX_UNIT_SP, nameSp * 0.95f)
        val cw = (w * 0.86f).toInt()
        val ch = (h * 0.30f).toInt()
        chit.layoutParams = LayoutParams(cw, ch).apply { topMargin = (h * 0.01f).toInt() }
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, nameSp * 0.78f)
        status.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = (h * 0.005f).toInt()
        }
    }

    fun setStatus(text: String?) {
        status.text = text ?: ""
        status.visibility = if (text == null) INVISIBLE else VISIBLE
    }

    companion object {
        val COLORS = intArrayOf(
            Color.rgb(140, 28, 40), Color.rgb(28, 90, 150), Color.rgb(26, 120, 70), Color.rgb(150, 90, 20),
        )
    }
}

/**
 * The game table: four seats around the edge (this phone's player at the bottom)
 * and four folded chits in the middle. Purely visual; the activity drives it.
 */
class TableView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    val seats = Array(4) { SeatView(context) }
    val chits = Array(4) { ChitView(context) }
    private val stamp = TextView(context)
    private var stampX = -1
    private var stampY = -1
    private val dp = resources.displayMetrics.density
    /** Seat shown at the bottom. */
    var bottomSeat = 0
        set(v) { field = v; requestLayout() }
    private val gridRects = Array(4) { RectF() }
    private val tilt = FloatArray(4)
    private val feltPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val felt = RectF()

    var onChitTap: ((Int) -> Unit)? = null
    var onSeatTap: ((Int) -> Unit)? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
        chits.forEachIndexed { i, c ->
            c.seed = Random.nextInt()
            c.setOnClickListener { onChitTap?.invoke(i) }
            addView(c)
        }
        seats.forEachIndexed { i, s ->
            s.setOnClickListener { onSeatTap?.invoke(i) }
            s.avatar.color = SeatView.COLORS[i]
            addView(s)
        }
        stamp.visibility = INVISIBLE
        stamp.gravity = Gravity.CENTER
        stamp.typeface = ChitView.font(context, R.font.yatra_one)
        stamp.setPadding((10 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
        addView(stamp, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        reshuffleTilt()
    }

    fun posOf(seat: Int) = (seat - bottomSeat + 4) % 4

    private fun reshuffleTilt() {
        for (i in 0..3) tilt[i] = Random.nextFloat() * 16f - 8f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val (sw, sh) = seatSize(w, h)
        for (s in seats) {
            s.sizeFor(sw, sh)
            s.measure(MeasureSpec.makeMeasureSpec(sw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(sh, MeasureSpec.EXACTLY))
        }
        computeGrid(w, h, sw, sh)
        for (i in 0..3) {
            val r = gridRects[i]
            chits[i].measure(
                MeasureSpec.makeMeasureSpec(r.width().toInt(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(r.height().toInt(), MeasureSpec.EXACTLY),
            )
        }
        stamp.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST))
    }

    private fun seatSize(w: Int, h: Int): Pair<Int, Int> {
        val m = min(w, h)
        // Landscape (tablets): side seats never share a column with top/bottom, so they can be taller.
        val frac = if (w > h) 0.31f else 0.27f
        val sh = (min(h * frac, max(m * 0.36f, 120 * dp))).coerceAtMost(280 * dp).toInt()
        val sw = (sh * 0.74f).coerceAtMost(w * 0.25f).toInt()
        return sw to sh
    }

    private fun computeGrid(w: Int, h: Int, sw: Int, sh: Int) {
        val pad = 8 * dp
        val left = sw + pad * 2
        val right = w - sw - pad * 2
        val top = sh + pad * 1.5f
        val bottom = h - sh - pad * 1.5f
        val aw = right - left
        val ah = bottom - top
        // Chits are 4:3; choose the bigger of a 2x2 grid or a single row.
        val g = 0.14f
        val cw2 = min(aw / 2f, ah / 2f * 4f / 3f) * (1 - g)
        val cw1 = min(aw / 4f, ah * 4f / 3f) * (1 - g)
        val cw = max(cw2, cw1).coerceAtMost(200 * dp)
        val chH = cw * 3f / 4f
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        for (i in 0..3) {
            val (x, y) = if (cw2 >= cw1) {
                val col = i % 2
                val row = i / 2
                (cx + (col - 0.5f) * cw / (1 - g)) to (cy + (row - 0.5f) * chH / (1 - g))
            } else {
                (cx + (i - 1.5f) * cw / (1 - g)) to cy
            }
            gridRects[i].set(x - cw / 2, y - chH / 2, x + cw / 2, y + chH / 2)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        val pad = (8 * dp).toInt()
        for (seat in 0..3) {
            val v = seats[seat]
            val sw = v.measuredWidth
            val sh = v.measuredHeight
            val (x, y) = when (posOf(seat)) {
                0 -> (w - sw) / 2 to h - sh - pad
                1 -> pad to (h - sh) / 2
                2 -> (w - sw) / 2 to pad
                else -> w - sw - pad to (h - sh) / 2
            }
            v.layout(x, y, x + sw, y + sh)
        }
        for (i in 0..3) {
            val rc = gridRects[i]
            chits[i].layout(rc.left.toInt(), rc.top.toInt(), rc.right.toInt(), rc.bottom.toInt())
            if (chits[i].animation == null && !flying[i]) chits[i].rotation = tilt[i]
        }
        val sx = if (stampX >= 0) stampX else (w - stamp.measuredWidth) / 2
        val sy = if (stampY >= 0) stampY else (h - stamp.measuredHeight) / 2
        stamp.layout(sx, sy, sx + stamp.measuredWidth, sy + stamp.measuredHeight)
        felt.set(w * 0.03f, h * 0.03f, w * 0.97f, h * 0.97f)
    }

    override fun onDraw(c: Canvas) {
        // Green felt with a wooden rim.
        val r = min(width, height) * 0.12f
        feltPaint.shader = RadialGradient(width / 2f, height / 2f, max(width, height) * 0.6f,
            Color.rgb(36, 110, 70), Color.rgb(12, 52, 32), Shader.TileMode.CLAMP)
        c.drawRoundRect(felt, r, r, feltPaint)
        rimPaint.strokeWidth = 7 * dp
        rimPaint.color = Color.rgb(92, 52, 22)
        c.drawRoundRect(felt, r, r, rimPaint)
        rimPaint.strokeWidth = 1.5f * dp
        rimPaint.color = Color.argb(160, 212, 165, 55)
        val inner = RectF(felt.left + 6 * dp, felt.top + 6 * dp, felt.right - 6 * dp, felt.bottom - 6 * dp)
        c.drawRoundRect(inner, r * 0.85f, r * 0.85f, rimPaint)
    }

    private val flying = BooleanArray(4)

    /** New round: chits gather, swirl and spread out again, all folded. */
    fun deal(animate: Boolean) {
        reshuffleTilt()
        for (s in seats) {
            s.chit.visibility = View.INVISIBLE
            s.chit.isOpen = false
            s.chit.role = null
        }
        hideStamp()
        for (i in 0..3) {
            val c = chits[i]
            c.animate().cancel()
            flying[i] = false
            c.isOpen = false
            c.role = null
            c.glow = false
            c.seed = Random.nextInt()
            c.visibility = View.VISIBLE
            c.alpha = 1f
            c.scaleX = 1f
            c.scaleY = 1f
            if (!animate || width == 0) {
                c.translationX = 0f
                c.translationY = 0f
                c.rotation = tilt[i]
                continue
            }
            val r = gridRects[i]
            val dx = width / 2f - r.centerX()
            val dy = height / 2f - r.centerY()
            c.translationX = dx
            c.translationY = dy
            c.rotation = Random.nextFloat() * 360f
            c.animate()
                .translationX(0f).translationY(0f).rotation(tilt[i] + 360f * (if (i % 2 == 0) 1 else -1))
                .setStartDelay(150L + i * 90L).setDuration(650)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction { c.rotation = tilt[i] }
                .start()
        }
    }

    /** A chit flies from the middle to the seat that picked it. */
    fun flyToSeat(chit: Int, seat: Int, onEnd: () -> Unit) {
        val c = chits[chit]
        val s = seats[seat]
        val target = s.chit
        if (width == 0 || s.width == 0) {
            c.visibility = View.INVISIBLE
            onEnd()
            return
        }
        flying[chit] = true
        val tx = s.left + target.left + target.width / 2f
        val ty = s.top + target.top + target.height / 2f
        val sc = target.width.toFloat() / c.width
        c.animate().cancel()
        c.animate()
            .translationX(tx - (c.left + c.width / 2f))
            .translationY(ty - (c.top + c.height / 2f))
            .scaleX(sc).scaleY(sc).rotation(0f)
            .setStartDelay(0).setDuration(420)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                c.visibility = View.INVISIBLE
                c.translationX = 0f
                c.translationY = 0f
                c.scaleX = 1f
                c.scaleY = 1f
                flying[chit] = false
                onEnd()
            }
            .start()
    }

    /** Rubber stamp over a seat: CAUGHT or ESCAPED. */
    fun showStamp(seat: Int, caught: Boolean) {
        val s = seats[seat]
        stamp.text = if (caught) "पकड़ा गया!\nCAUGHT" else "बच गया!\nESCAPED"
        val col = if (caught) Color.rgb(200, 25, 25) else Color.rgb(25, 120, 50)
        stamp.setTextColor(col)
        stamp.textSize = 18f
        stamp.background = GradientDrawable().apply {
            cornerRadius = 8 * dp
            setColor(Color.argb(225, 255, 248, 230))
            setStroke((3 * dp).toInt(), col)
        }
        stamp.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST))
        val cx = s.left + s.width / 2f
        val cy = s.top + s.height * 0.45f
        val x = (cx - stamp.measuredWidth / 2f).coerceIn(0f, (width - stamp.measuredWidth).toFloat())
        val y = (cy - stamp.measuredHeight / 2f).coerceIn(0f, (height - stamp.measuredHeight).toFloat())
        stampX = x.toInt()
        stampY = y.toInt()
        stamp.layout(stampX, stampY, stampX + stamp.measuredWidth, stampY + stamp.measuredHeight)
        stamp.visibility = View.VISIBLE
        stamp.bringToFront()
        stamp.rotation = -14f
        stamp.alpha = 0f
        stamp.scaleX = 2.6f
        stamp.scaleY = 2.6f
        stamp.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
            .setInterpolator(OvershootInterpolator(1.4f)).start()
    }

    fun hideStamp() {
        stamp.animate().cancel()
        stamp.visibility = View.INVISIBLE
    }

    /** "+800" rising from a seat. */
    fun floatPoints(seat: Int, points: Int) {
        val s = seats[seat]
        val tv = TextView(context).apply {
            text = if (points > 0) "+$points" else "0"
            setTextColor(if (points > 0) Color.rgb(255, 222, 120) else Color.rgb(255, 150, 140))
            textSize = 22f
            typeface = ChitView.font(context, R.font.yatra_one)
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
        }
        addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        tv.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        val x = s.left + (s.width - tv.measuredWidth) / 2
        val y = s.top + s.avatar.top
        tv.layout(x, y, x + tv.measuredWidth, y + tv.measuredHeight)
        tv.alpha = 0f
        tv.animate().alpha(1f).translationY(-40 * dp).setDuration(700).withEndAction {
            tv.animate().alpha(0f).setStartDelay(900).setDuration(400).withEndAction { removeView(tv) }.start()
        }.start()
    }

    fun setKind(seat: Int, kind: Kind) {
        seats[seat].avatar.badge = when (kind) {
            Kind.BOT -> "AI"
            Kind.REMOTE -> "W"
            Kind.HUMAN -> null
        }
    }
}
