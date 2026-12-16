package com.satya.rajarani.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import com.satya.rajarani.R
import com.satya.rajarani.core.Kind
import com.satya.rajarani.core.LocalController
import com.satya.rajarani.core.Mode
import com.satya.rajarani.core.PlayerInfo
import com.satya.rajarani.core.Prefs
import com.satya.rajarani.core.Session
import com.satya.rajarani.core.Sfx
import com.satya.rajarani.core.botNames

/** Choose names and number of rounds for an offline game. */
class SetupActivity : BaseActivity() {
    private lateinit var mode: Mode
    private val inputs = mutableListOf<EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        mode = Mode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: Mode.COMPUTER.name)

        val humans = findViewById<RadioGroup>(R.id.humans)
        if (mode == Mode.COMPUTER) {
            setBar("Play vs Computer", "कंप्यूटर के साथ खेलें")
            findViewById<View>(R.id.humansBlock).visibility = View.GONE
            findViewById<android.widget.TextView>(R.id.namesTitle).text = getString(R.string.sec_your_name)
            buildInputs(1)
        } else {
            setBar("Play with Friends", "दोस्तों के साथ खेलें")
            humans.setOnCheckedChangeListener { _, id ->
                Sfx.tap()
                buildInputs(when (id) { R.id.h2 -> 2; R.id.h3 -> 3; else -> 4 })
            }
            humans.check(R.id.h4)
        }

        val rounds = findViewById<RadioGroup>(R.id.rounds)
        rounds.check(when (Prefs.rounds) { 5 -> R.id.r5; 15 -> R.id.r15; 20 -> R.id.r20; else -> R.id.r10 })
        rounds.setOnCheckedChangeListener { _, _ -> Sfx.tap() }

        findViewById<View>(R.id.btnStart).setOnClickListener {
            Sfx.tap()
            val r = when (rounds.checkedRadioButtonId) { R.id.r5 -> 5; R.id.r15 -> 15; R.id.r20 -> 20; else -> 10 }
            Prefs.rounds = r
            start(r)
        }
    }

    private fun buildInputs(count: Int) {
        val box = findViewById<LinearLayout>(R.id.names)
        val old = inputs.map { it.text.toString() }
        box.removeAllViews()
        inputs.clear()
        val saved = if (mode == Mode.COMPUTER) listOf(Prefs.playerName) else Prefs.friendNames
        for (i in 0 until count) {
            val e = layoutInflater.inflate(R.layout.item_input, box, false) as EditText
            e.hint = "Player ${i + 1} / खिलाड़ी ${i + 1}"
            e.setText(old.getOrNull(i) ?: saved.getOrNull(i) ?: if (i == 0) Prefs.playerName else "")
            box.addView(e)
            inputs += e
        }
        findViewById<View>(R.id.cpuNote).visibility = if (count < 4) View.VISIBLE else View.GONE
    }

    private fun start(rounds: Int) {
        val names = inputs.mapIndexed { i, e ->
            e.text.toString().trim().ifEmpty { if (mode == Mode.COMPUTER) "You" else "Player ${i + 1}" }
        }
        if (mode == Mode.COMPUTER) Prefs.playerName = inputs[0].text.toString() else Prefs.friendNames = names
        val bots = botNames()
        val players = List(4) { i ->
            if (i < names.size) PlayerInfo(names[i], Kind.HUMAN) else PlayerInfo(bots[i], Kind.BOT)
        }
        Session.controller?.close()
        Session.controller = LocalController(mode, players, rounds)
        startActivity(Intent(this, GameActivity::class.java))
        finish()
    }

    companion object {
        private const val EXTRA_MODE = "mode"
        fun intent(c: Context, mode: Mode) = Intent(c, SetupActivity::class.java).putExtra(EXTRA_MODE, mode.name)
    }
}
