package com.satya.rajarani.ui

import android.app.Application
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.satya.rajarani.R
import com.satya.rajarani.core.Prefs
import com.satya.rajarani.core.Sfx
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class RajaRaniApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Sfx.init(this)
    }
}

/** Common setup: edge-to-edge insets, bilingual text styling, centred content on tablets. */
abstract class BaseActivity : AppCompatActivity() {
    val dp: Float get() = resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        styleBilingual(root)
        findViewById<View>(R.id.content)?.let { limitWidth(it) }
        findViewById<View>(R.id.btnBack)?.setOnClickListener { Sfx.tap(); finish() }
    }

    /** Keeps forms readable on tablets by capping the content width. */
    fun limitWidth(v: View, maxDp: Int = 560) {
        v.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                val parent = view.parent as? View ?: return
                val max = (maxDp * dp).toInt()
                val want = if (parent.width > max) max else ViewGroup.LayoutParams.MATCH_PARENT
                val lp = view.layoutParams
                if (lp.width != want) {
                    lp.width = want
                    // Changing size during a layout pass is ignored; apply it right after.
                    view.post { view.layoutParams = lp }
                }
            }
        })
    }

    fun setBar(en: String, hi: String) {
        findViewById<TextView>(R.id.barTitle)?.text = en
        findViewById<TextView>(R.id.barSub)?.text = hi
    }
}

/** For TextViews tagged "bi": first line bold, the Hindi second line a little smaller. */
fun styleBilingual(v: View) {
    if (v is TextView && v.tag == "bi") v.text = biSpan(v.text.toString())
    if (v is ViewGroup) for (i in 0 until v.childCount) styleBilingual(v.getChildAt(i))
}

fun biSpan(s: String): CharSequence {
    val nl = s.indexOf('\n')
    if (nl < 0) return s
    return SpannableString(s).apply {
        setSpan(StyleSpan(Typeface.BOLD), 0, nl, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(RelativeSizeSpan(0.82f), nl + 1, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(StyleSpan(Typeface.NORMAL), nl + 1, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

fun TextView.setBi(en: String, hi: String) {
    text = biSpan("$en\n$hi")
}

/** Faint golden rangoli pattern behind the home screen. */
class MandalaView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(34, 245, 210, 122)
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height * 0.2f
        val base = min(width, height) * 0.5f
        p.strokeWidth = resources.displayMetrics.density * 1.2f
        for (ring in 1..5) {
            val r = base * ring / 4f
            c.drawCircle(cx, cy, r, p)
            val petals = 8 * ring
            for (i in 0 until petals) {
                val a = Math.PI * 2 * i / petals
                val x = cx + (r * cos(a)).toFloat()
                val y = cy + (r * sin(a)).toFloat()
                c.drawCircle(x, y, base / (6f + ring * 2), p)
            }
        }
    }
}

/** Small helper to build simple text rows in code. */
fun Context.label(text: CharSequence, sizeSp: Float, color: Int, bold: Boolean = false, font: Int = 0): TextView =
    TextView(this).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(color)
        if (font != 0) typeface = ChitView.font(this@label, font)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

fun LinearLayout.row(): LinearLayout = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    this@row.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
}
