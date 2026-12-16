package com.satya.rajarani.ui

import android.graphics.Color
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.satya.rajarani.R
import com.satya.rajarani.core.GameState

/** Round-by-round score sheet, written like a notebook page. */
object ScoreboardDialog {
    fun show(a: BaseActivity, s: GameState) {
        val dp = a.dp
        val ink = a.getColor(R.color.ink)
        val maroon = a.getColor(R.color.maroon)
        val leader = s.ranking()[0]
        val hasScores = s.roundScores.isNotEmpty()

        val table = TableLayout(a).apply {
            setPadding((10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt())
            isStretchAllColumns = true
        }

        fun cell(text: String, color: Int, bold: Boolean = false, size: Float = 16f): TextView =
            a.label(text, size, color, bold, R.font.kalam_bold).apply {
                gravity = Gravity.CENTER
                setPadding((6 * dp).toInt(), (4 * dp).toInt(), (6 * dp).toInt(), (4 * dp).toInt())
                maxLines = 1
            }

        val header = TableRow(a)
        header.addView(cell("#", maroon, true))
        for (i in 0..3) {
            val n = s.players[i].name.removeSuffix(" (CPU)")
            header.addView(cell((if (hasScores && i == leader) "👑 " else "") + n.take(9), maroon, true, 15f))
        }
        table.addView(header)
        table.addView(rule(a, 2, maroon))

        if (!hasScores) {
            val r = TableRow(a)
            r.addView(cell("—", ink))
            r.addView(cell("No rounds yet • अभी कोई राउंड नहीं", ink, size = 14f), TableRow.LayoutParams().apply { span = 4 })
            table.addView(r)
        }
        s.roundScores.forEachIndexed { idx, row ->
            val r = TableRow(a)
            r.addView(cell("${idx + 1}", Color.argb(180, 60, 60, 80)))
            for (p in row) r.addView(cell(p.toString(), if (p == 0) Color.rgb(170, 30, 30) else ink))
            table.addView(r)
            table.addView(rule(a, 1, Color.argb(70, 70, 120, 190)))
        }
        table.addView(rule(a, 2, maroon))
        val total = TableRow(a)
        total.addView(cell("Σ", maroon, true))
        for (i in 0..3) total.addView(cell("%,d".format(s.totals[i]), maroon, true, 17f))
        table.addView(total)

        val paper = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_paper)
            addView(HorizontalScrollView(a).apply {
                isFillViewport = true
                addView(table)
            })
        }
        val wrap = ScrollView(a).apply {
            setPadding((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), 0)
            addView(paper)
        }
        MaterialAlertDialogBuilder(a)
            .setTitle("Scoreboard • स्कोरबोर्ड  (${s.roundScores.size}/${s.totalRounds})")
            .setView(wrap)
            .setPositiveButton("Close • बंद करें", null)
            .show()
    }

    private fun rule(a: BaseActivity, h: Int, color: Int) = android.view.View(a).apply {
        setBackgroundColor(color)
        layoutParams = TableLayout.LayoutParams(TableLayout.LayoutParams.MATCH_PARENT, (h * a.dp).toInt().coerceAtLeast(1))
    }
}
