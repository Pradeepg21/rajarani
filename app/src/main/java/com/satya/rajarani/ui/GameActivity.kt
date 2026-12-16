package com.satya.rajarani.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.satya.rajarani.R
import com.satya.rajarani.core.GameController
import com.satya.rajarani.core.GameRecord
import com.satya.rajarani.core.GameState
import com.satya.rajarani.core.Kind
import com.satya.rajarani.core.LocalController
import com.satya.rajarani.core.Mode
import com.satya.rajarani.core.Phase
import com.satya.rajarani.core.PlayerInfo
import com.satya.rajarani.core.Prefs
import com.satya.rajarani.core.Role
import com.satya.rajarani.core.Session
import com.satya.rajarani.core.Sfx
import kotlin.random.Random

class GameActivity : BaseActivity() {
    private lateinit var ctl: GameController
    private lateinit var table: TableView
    private lateinit var msgEn: TextView
    private lateinit var msgHi: TextView
    private lateinit var btnAction: TextView
    private lateinit var curtain: View
    private lateinit var reveal: View
    private lateinit var finalView: View

    private var prevRound = -1
    private var prevPhase: Phase? = null
    private var prevOwner = IntArray(4) { -1 }
    private val inFlight = BooleanArray(4)
    private var first = true

    /** Seat whose private chit may be shown face-up on this screen (-1 none). */
    private var viewer = -1
    /** Seat whose chit is being shown in the private reveal popup (-1 none). */
    private var revealSeat = -1
    private var selectedSuspect = -1
    private var recordSaved = false
    private var bottom = 0

    /** True when only one person looks at this screen (no pass-the-phone). */
    private val single: Boolean
        get() = ctl.mode != Mode.FRIENDS || ctl.localSeats.size <= 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val demo = demoController()
        if (demo != null) {
            Session.controller?.close()
            Session.controller = demo
        }
        val c = Session.controller
        if (c == null) {
            finish()
            return
        }
        ctl = c
        setContentView(R.layout.activity_game)
        table = findViewById(R.id.table)
        msgEn = findViewById(R.id.msgEn)
        msgHi = findViewById(R.id.msgHi)
        btnAction = findViewById(R.id.btnAction)
        curtain = findViewById(R.id.curtain)
        reveal = findViewById(R.id.reveal)
        finalView = findViewById(R.id.finalPanel)
        limitWidth((finalView as android.view.ViewGroup).getChildAt(0), 520)

        bottom = if (ctl.mode == Mode.FRIENDS) 0 else ctl.localSeats.firstOrNull() ?: 0
        table.bottomSeat = bottom
        viewer = if (single) bottom else -1

        table.onChitTap = ::onChitTap
        table.onSeatTap = ::onSeatTap
        btnAction.setOnClickListener { onAction() }
        findViewById<View>(R.id.btnExit).setOnClickListener { confirmExit() }
        findViewById<View>(R.id.btnBoard).setOnClickListener { Sfx.tap(); ScoreboardDialog.show(this, ctl.state) }
        findViewById<View>(R.id.btnFinalBoard).setOnClickListener { Sfx.tap(); ScoreboardDialog.show(this, ctl.state) }
        findViewById<View>(R.id.btnRules).setOnClickListener { Sfx.tap(); startActivity(Intent(this, RulesActivity::class.java)) }
        val sound = findViewById<ImageView>(R.id.btnSound)
        sound.setImageResource(if (Prefs.sound) R.drawable.ic_volume else R.drawable.ic_volume_off)
        sound.setOnClickListener {
            Prefs.sound = !Prefs.sound
            sound.setImageResource(if (Prefs.sound) R.drawable.ic_volume else R.drawable.ic_volume_off)
            Sfx.tap()
        }
        findViewById<View>(R.id.btnAgain).setOnClickListener {
            Sfx.tap()
            recordSaved = false
            finalView.visibility = View.GONE
            ctl.restart()
        }
        findViewById<View>(R.id.btnAgain).visibility = if (ctl.canAdvance) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnHome).setOnClickListener { Sfx.tap(); leave() }
        findViewById<View>(R.id.curtainBtn).setOnClickListener {
            Sfx.tap()
            viewer = ctl.state.picker
            curtain.visibility = View.GONE
            render(ctl.state)
        }
        findViewById<View>(R.id.revealBtn).setOnClickListener { closeReveal() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    finalView.visibility == View.VISIBLE && ctl.state.phase != Phase.GAME_OVER -> finalView.visibility = View.GONE
                    else -> confirmExit()
                }
            }
        })

        ctl.onState = { render(it) }
        ctl.onEvent = { Toast.makeText(this, "${it.en}\n${it.hi}", Toast.LENGTH_LONG).show() }
        ctl.onEnded = { msg ->
            if (!isFinishing) {
                MaterialAlertDialogBuilder(this)
                    .setTitle("Game ended • खेल बंद")
                    .setMessage("${msg.en}\n\n${msg.hi}")
                    .setCancelable(false)
                    .setPositiveButton("OK • ठीक है") { _, _ -> leave() }
                    .show()
            }
        }
        render(ctl.state)
        (ctl as? LocalController)?.refresh()
        if (intent.getBooleanExtra("demo_board", false)) {
            table.post { ScoreboardDialog.show(this, ctl.state) }
        }
    }

    // ---------------------------------------------------------------- render

    private fun name(s: GameState, seat: Int) = s.players[seat].name

    private fun render(s: GameState) {
        val newRound = s.round != prevRound || (s.phase == Phase.PICK && prevPhase != null && prevPhase != Phase.PICK)
        findViewById<TextView>(R.id.roundEn).text = "Round ${s.round} of ${s.totalRounds}"
        findViewById<TextView>(R.id.roundHi).text = "राउंड ${s.round} / ${s.totalRounds}"

        for (seat in 0..3) {
            val sv = table.seats[seat]
            val p = s.players[seat]
            sv.name.text = if (single && seat == bottom && p.name != "You") "${p.name} (You)" else p.name
            sv.score.text = "%,d".format(s.totals[seat])
            sv.avatar.initial = p.name.trim().firstOrNull()?.uppercase() ?: "?"
            table.setKind(seat, p.kind)
        }

        if (newRound) {
            table.deal(animate = !first)
            if (!first) Sfx.shuffle()
            prevOwner = IntArray(4) { -1 }
            inFlight.fill(false)
            selectedSuspect = -1
            if (s.round == 1) recordSaved = false
            if (s.phase != Phase.GAME_OVER) finalView.visibility = View.GONE
            if (single) viewer = bottom
        }
        if (first) {
            // Show the current table as it is, without replaying picks.
            prevOwner = s.chitOwner.copyOf()
            for (c in 0..3) if (s.chitOwner[c] >= 0) table.chits[c].visibility = View.INVISIBLE
        }

        // Chits that were just picked fly to their new owner.
        for (c in 0..3) {
            val owner = s.chitOwner[c]
            if (owner >= 0 && prevOwner[c] < 0) {
                inFlight[owner] = true
                table.chits[c].glow = false
                Sfx.flip()
                val wantReveal = shouldReveal(s, owner)
                if (wantReveal) revealSeat = owner
                table.flyToSeat(c, owner) {
                    inFlight[owner] = false
                    updateSeatChit(ctl.state, owner, animate = false)
                    if (wantReveal) showReveal(owner)
                }
            }
        }
        prevOwner = s.chitOwner.copyOf()

        val phaseChanged = s.phase != prevPhase
        for (seat in 0..3) updateSeatChit(s, seat, animate = !first)

        val canPick = canPickNow(s)
        for (c in 0..3) table.chits[c].glow = canPick && s.chitOwner[c] < 0

        // Turn markers and seat badges.
        for (seat in 0..3) {
            val sv = table.seats[seat]
            sv.avatar.active = (s.phase == Phase.PICK && seat == s.picker) || (s.phase == Phase.GUESS && seat == s.mantriSeat)
            sv.setStatus(
                when {
                    s.phase == Phase.PICK && seat == s.picker -> "चुन रहे… Picking"
                    s.phase == Phase.GUESS && seat == s.mantriSeat -> "सोच रहे… Thinking"
                    (s.phase == Phase.RESULT) && s.roundScores.isNotEmpty() -> "+${s.roundScores.last()[seat]}"
                    else -> null
                }
            )
            val mantriHere = s.phase == Phase.GUESS && s.mantriSeat in ctl.localSeats && revealSeat < 0
            sv.selectable = mantriHere && seat in s.suspects()
            sv.picked = mantriHere && seat == selectedSuspect
        }

        if (phaseChanged) {
            when (s.phase) {
                Phase.GUESS -> if (!first) { Sfx.flip(); Sfx.buzz(20) }
                Phase.RESULT -> onResult(s)
                Phase.GAME_OVER -> onGameOver(s)
                else -> {}
            }
        }

        updatePanel(s, canPick)
        updateCurtain(s)

        prevRound = s.round
        prevPhase = s.phase
        first = false
    }

    private fun shouldReveal(s: GameState, owner: Int): Boolean =
        !first && owner in ctl.localSeats && s.players[owner].kind == Kind.HUMAN &&
            s.roles[owner] != null && (single || viewer == owner)

    private fun canPickNow(s: GameState): Boolean =
        s.phase == Phase.PICK && s.picker in ctl.localSeats && s.players[s.picker].kind == Kind.HUMAN &&
            (single || viewer == s.picker) && revealSeat < 0

    private fun updateSeatChit(s: GameState, seat: Int, animate: Boolean) {
        val v = table.seats[seat].chit
        if (s.chitOf(seat) < 0) {
            v.visibility = View.INVISIBLE
            return
        }
        if (inFlight[seat]) return
        v.visibility = View.VISIBLE
        val show = s.isVisible(seat, viewer) && s.roles[seat] != null
        if (show) {
            v.role = s.roles[seat]
            if (!v.isOpen) { if (animate) v.flip(true) else v.isOpen = true }
        } else if (v.isOpen) {
            if (animate) v.flip(false) { v.role = null } else { v.isOpen = false; v.role = null }
        }
    }

    private fun updatePanel(s: GameState, canPick: Boolean) {
        var action: String? = null
        var enabled = true
        val (en, hi) = when (s.phase) {
            Phase.PICK -> {
                val n = name(s, s.picker)
                when {
                    canPick && single -> "Your turn — pick a chit" to "आपकी बारी — एक पर्ची उठाइए"
                    canPick -> "$n, pick a chit" to "$n, एक पर्ची उठाइए"
                    else -> "$n is picking a chit…" to "$n पर्ची उठा रहे हैं…"
                }
            }
            Phase.GUESS -> {
                val r = name(s, s.rajaSeat)
                val m = name(s, s.mantriSeat)
                if (s.mantriSeat in ctl.localSeats) {
                    if (selectedSuspect >= 0) {
                        val t = name(s, selectedSuspect).removeSuffix(" (CPU)")
                        action = "Catch $t!\n$t को पकड़ो!"
                    }
                    if (single) "You are the Mantri! Tap the Chor." to "आप मंत्री हैं! चोर को छूकर पकड़िए।"
                    else "Mantri $m, tap the Chor!" to "मंत्री $m, चोर को छूकर पकड़िए!"
                } else {
                    "Raja $r: “Mantri $m, find the Chor!”" to "राजा $r: “मंत्री $m, चोर को पकड़ो!”"
                }
            }
            Phase.RESULT -> {
                val m = name(s, s.mantriSeat)
                val chor = name(s, s.roles.indexOf(Role.CHOR))
                action = when {
                    !ctl.canAdvance -> { enabled = false; "Waiting for host\nहोस्ट का इंतज़ार" }
                    s.round >= s.totalRounds -> getString(R.string.final_result)
                    else -> getString(R.string.next_round)
                }
                if (s.correct == 1) "$m caught the Chor, $chor!" to "मंत्री $m ने चोर $chor को पकड़ लिया!"
                else "Wrong guess! $chor escaped with 800." to "गलत अनुमान! चोर $chor 800 अंक ले गया।"
            }
            Phase.GAME_OVER -> {
                action = getString(R.string.final_result)
                winnerLine(s)
            }
        }
        msgEn.text = en
        msgHi.text = hi
        if (action == null) {
            btnAction.visibility = View.GONE
        } else {
            btnAction.visibility = View.VISIBLE
            btnAction.text = biSpan(action)
            btnAction.isEnabled = enabled
            btnAction.alpha = if (enabled) 1f else 0.7f
        }
    }

    private fun updateCurtain(s: GameState) {
        val need = !single && s.phase == Phase.PICK && s.players[s.picker].kind == Kind.HUMAN &&
            viewer != s.picker && revealSeat < 0
        if (!need) {
            curtain.visibility = View.GONE
            return
        }
        val n = name(s, s.picker)
        findViewById<TextView>(R.id.curtainEn).text = "Pass the phone to $n"
        findViewById<TextView>(R.id.curtainHi).text = "फ़ोन $n को दीजिए"
        findViewById<TextView>(R.id.curtainBtn).text = biSpan("I am $n — Continue\nमैं $n हूँ — आगे बढ़ें")
        if (curtain.visibility != View.VISIBLE) {
            curtain.visibility = View.VISIBLE
            curtain.alpha = 0f
            curtain.animate().alpha(1f).setDuration(250).start()
        }
    }

    // ---------------------------------------------------------------- events

    private fun onChitTap(c: Int) {
        val s = ctl.state
        if (!canPickNow(s) || s.chitOwner[c] >= 0) return
        Sfx.tap()
        Sfx.buzz()
        ctl.pick(s.picker, c)
    }

    private fun onSeatTap(seat: Int) {
        val s = ctl.state
        if (s.phase != Phase.GUESS || s.mantriSeat !in ctl.localSeats || seat !in s.suspects() || revealSeat >= 0) return
        Sfx.tap()
        selectedSuspect = seat
        render(s)
    }

    private fun onAction() {
        val s = ctl.state
        Sfx.tap()
        when (s.phase) {
            Phase.GUESS -> if (selectedSuspect >= 0 && s.mantriSeat in ctl.localSeats) {
                val t = selectedSuspect
                selectedSuspect = -1
                ctl.guess(s.mantriSeat, t)
            }
            Phase.RESULT -> if (ctl.canAdvance) ctl.next()
            Phase.GAME_OVER -> showFinal(s)
            else -> {}
        }
    }

    private fun showReveal(seat: Int) {
        val s = ctl.state
        val role = s.roles[seat] ?: run { revealSeat = -1; return }
        revealSeat = seat
        val n = name(s, seat)
        val en = findViewById<TextView>(R.id.revealEn)
        val hi = findViewById<TextView>(R.id.revealHi)
        val secret = role != Role.RAJA
        if (single) {
            en.text = "You are the ${role.en}!" + if (secret) "\nKeep it secret!" else ""
            hi.text = "आप ${role.hi} हैं!" + if (secret) "\nकिसी को मत बताना!" else ""
        } else {
            en.text = "$n, you are the ${role.en}!"
            hi.text = "$n, आप ${role.hi} हैं!"
        }
        val chit = findViewById<ChitView>(R.id.revealChit)
        chit.seed = Random.nextInt()
        chit.isOpen = false
        chit.role = role
        findViewById<TextView>(R.id.revealBtn).text = biSpan(getString(if (single) R.string.ok else R.string.ok_hide))
        if (ctl.mode == Mode.ONLINE) {
            // Never hold up other players: the popup closes itself.
            reveal.postDelayed({ if (revealSeat == seat && reveal.visibility == View.VISIBLE) closeReveal() }, 3500)
        } else {
            ctl.hold = true
        }
        reveal.visibility = View.VISIBLE
        reveal.alpha = 0f
        reveal.animate().alpha(1f).setDuration(200).start()
        chit.postDelayed({ Sfx.flip(); chit.flip(true) }, 350)
        render(s)
    }

    private fun closeReveal() {
        Sfx.tap()
        reveal.visibility = View.GONE
        revealSeat = -1
        ctl.hold = false
        if (!single) viewer = -1
        render(ctl.state)
    }

    private fun onResult(s: GameState) {
        // The stamp goes on the Chor: CAUGHT, or ESCAPED after a wrong guess.
        val target = s.roles.indexOf(Role.CHOR)
        if (s.guessTarget < 0 || target < 0 || s.roundScores.isEmpty()) return
        val pts = s.roundScores.last()
        table.postDelayed({
            if (ctl.state.phase != Phase.RESULT) return@postDelayed
            table.showStamp(target, s.correct == 1)
            if (s.correct == 1) Sfx.correct() else Sfx.wrong()
            Sfx.buzz(60)
            for (seat in 0..3) table.floatPoints(seat, pts[seat])
        }, if (first) 0L else 650L)
    }

    private fun onGameOver(s: GameState) {
        if (!recordSaved) {
            recordSaved = true
            Prefs.addRecord(
                GameRecord(
                    System.currentTimeMillis(), ctl.mode, s.players.map { it.name },
                    s.totals.copyOf(), s.totalRounds, if (single) bottom else -1,
                )
            )
        }
        table.hideStamp()
        table.postDelayed({ if (ctl.state.phase == Phase.GAME_OVER) showFinal(ctl.state) }, if (first) 0L else 500L)
    }

    private fun winnerLine(s: GameState): Pair<String, String> {
        val rank = s.ranking()
        val top = s.totals[rank[0]]
        val winners = rank.filter { s.totals[it] == top }
        return when {
            winners.size > 1 -> {
                val n = winners.joinToString(" & ") { name(s, it) }
                "It's a tie: $n!" to "बराबरी: $n!"
            }
            single && winners[0] == bottom -> "You win! Long live the Raja!" to "आप जीत गए! शाबाश!"
            else -> "${name(s, winners[0])} wins!" to "${name(s, winners[0])} जीत गए!"
        }
    }

    private fun showFinal(s: GameState) {
        val (en, hi) = winnerLine(s)
        findViewById<TextView>(R.id.winnerText).text = "$en\n$hi"
        val box = findViewById<LinearLayout>(R.id.standings)
        box.removeAllViews()
        val medals = listOf("🥇", "🥈", "🥉", "4")
        val rank = s.ranking()
        rank.forEachIndexed { i, seat ->
            val row = box.row()
            row.setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
            val m = label(medals[i], 24f, getColor(R.color.ink_brown), bold = true).apply {
                gravity = Gravity.CENTER
                minWidth = (44 * dp).toInt()
            }
            row.addView(m)
            val nm = label(name(s, seat), 18f, getColor(R.color.ink), font = R.font.kalam_bold)
            row.addView(nm, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(label("%,d".format(s.totals[seat]), 18f, getColor(R.color.maroon), bold = true))
            if (i < 3) box.addView(View(this).apply { setBackgroundColor(Color.argb(50, 120, 90, 40)) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (1 * dp).toInt()))
        }
        if (finalView.visibility != View.VISIBLE) {
            Sfx.win()
            finalView.visibility = View.VISIBLE
            val card = findViewById<View>(R.id.finalCard)
            card.scaleX = 0.7f
            card.scaleY = 0.7f
            card.alpha = 0f
            card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(350).start()
        }
    }

    private fun confirmExit() {
        Sfx.tap()
        MaterialAlertDialogBuilder(this)
            .setTitle("Leave the game? • खेल छोड़ें?")
            .setMessage(
                if (ctl.mode == Mode.ONLINE) "Other players will be disconnected or replaced by the computer.\nदूसरे खिलाड़ियों का गेम बंद हो जाएगा या कंप्यूटर खेलेगा।"
                else "Your progress in this game will be lost.\nइस खेल की प्रगति खो जाएगी।"
            )
            .setPositiveButton("Leave • छोड़ें") { _, _ -> leave() }
            .setNegativeButton("Stay • रुकें", null)
            .show()
    }

    private fun leave() {
        ctl.onState = null
        ctl.onEnded = null
        ctl.close()
        if (Session.controller === ctl) Session.controller = null
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::ctl.isInitialized && isFinishing && Session.controller === ctl) {
            ctl.close()
            Session.controller = null
        }
    }

    // ------------------------------------------------- screenshot demo (debug)

    /** Debug builds only: jump straight to a game situation for store screenshots. */
    private fun demoController(): LocalController? {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return null
        val rounds = intent.getIntExtra("demo_rounds", -1)
        if (rounds < 0) return null
        val phase = Phase.valueOf(intent.getStringExtra("demo_phase") ?: "PICK")
        val role = intent.getStringExtra("demo_role")?.let { Role.valueOf(it) }
        val mode = Mode.valueOf(intent.getStringExtra("demo_mode") ?: "COMPUTER")
        val wantCorrect = intent.getBooleanExtra("demo_correct", false)
        val wantWin = intent.getBooleanExtra("demo_win", false)
        val total = intent.getIntExtra("demo_total", 10)
        val names = if (mode == Mode.FRIENDS) listOf("Aarav", "Priya", "Rohan", "Meera")
        else listOf("Aarav", "Chintu (CPU)", "Pinky (CPU)", "Golu (CPU)")
        for (seed in 1..5000) {
            val players = names.mapIndexed { i, n ->
                PlayerInfo(n, if (mode == Mode.FRIENDS || i == 0) Kind.HUMAN else Kind.BOT)
            }
            val c = LocalController(mode, players, total, Random(seed))
            c.fastForward(rounds, phase)
            val s = c.state
            if (role != null && s.roles[0] != role) continue
            if (wantCorrect && s.correct != 1) continue
            if (wantWin && s.ranking()[0] != 0) continue
            c.botDelayScale = 1000f
            return c
        }
        return null
    }
}
