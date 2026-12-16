package com.satya.rajarani.ui

import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.satya.rajarani.R
import com.satya.rajarani.core.Mode
import com.satya.rajarani.core.Prefs
import com.satya.rajarani.core.Role
import com.satya.rajarani.core.Sfx
import java.util.Date

/** Builds bilingual content pages (rule book, help) in code. */
class Page(private val a: BaseActivity, private val box: LinearLayout) {
    private val dp = a.dp
    private val cream = a.getColor(R.color.cream)
    private val gold = a.getColor(R.color.gold_light)

    fun heading(en: String, hi: String) {
        val v = a.label(en, 20f, cream, bold = true)
        v.setPadding(0, (22 * dp).toInt(), 0, 0)
        box.addView(v)
        box.addView(a.label(hi, 19f, gold, font = R.font.yatra_one))
        box.addView(View(a).apply { setBackgroundColor(Color.argb(120, 224, 176, 74)) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (1.5f * dp).toInt()).apply {
                topMargin = (6 * dp).toInt(); bottomMargin = (8 * dp).toInt()
            })
    }

    fun para(en: String, hi: String) {
        val card = card()
        card.addView(a.label(en, 15f, a.getColor(R.color.ink)).apply { setLineSpacing(0f, 1.15f) })
        card.addView(a.label(hi, 16f, a.getColor(R.color.maroon)).apply {
            setLineSpacing(0f, 1.2f); setPadding(0, (6 * dp).toInt(), 0, 0)
        })
    }

    fun step(n: String, en: String, hi: String) {
        val card = card()
        val row = card.row()
        row.gravity = Gravity.TOP
        row.addView(TextView(a).apply {
            text = n
            gravity = Gravity.CENTER
            setTextColor(a.getColor(R.color.maroon_deep))
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setBackgroundResource(R.drawable.bg_icon_circle)
        }, LinearLayout.LayoutParams((32 * dp).toInt(), (32 * dp).toInt()).apply { marginEnd = (12 * dp).toInt() })
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        col.addView(a.label(en, 15f, a.getColor(R.color.ink)).apply { setLineSpacing(0f, 1.15f) })
        col.addView(a.label(hi, 16f, a.getColor(R.color.maroon)).apply { setLineSpacing(0f, 1.2f); setPadding(0, (4 * dp).toInt(), 0, 0) })
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    fun card(): LinearLayout = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_paper)
        setPadding((14 * dp).toInt(), (12 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
        box.addView(this, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = (10 * dp).toInt()
        })
    }

    /** One chit with its description. */
    fun chit(r: Role, en: String, hi: String) {
        val card = card()
        val row = card.row()
        row.addView(ChitView(a).apply { role = r; isOpen = true; seed = r.ordinal * 31 + 5 },
            LinearLayout.LayoutParams((92 * dp).toInt(), (122 * dp).toInt()).apply { marginEnd = (12 * dp).toInt() })
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        col.addView(a.label("${r.en} • ${r.hi}", 19f, ChitView.inkOf(r), font = R.font.kalam_bold))
        col.addView(a.label("${r.points} points • ${r.points} अंक", 14f, a.getColor(R.color.ink_brown), bold = true))
        col.addView(a.label(en, 14f, a.getColor(R.color.ink)).apply { setPadding(0, (6 * dp).toInt(), 0, 0) })
        col.addView(a.label(hi, 15f, a.getColor(R.color.maroon)).apply { setPadding(0, (4 * dp).toInt(), 0, 0) })
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    fun table(rows: List<List<String>>) {
        val card = card()
        rows.forEachIndexed { i, cells ->
            val row = card.row()
            row.setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            cells.forEachIndexed { j, c ->
                val color = if (i == 0) a.getColor(R.color.maroon) else a.getColor(R.color.ink)
                row.addView(a.label(c, if (i == 0) 13f else 16f, color, bold = i == 0 || j == 0, font = if (i == 0) 0 else R.font.kalam_bold).apply {
                    gravity = if (j == 0) Gravity.START else Gravity.CENTER
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, if (j == 0) 1.3f else 1f))
            }
            if (i < rows.size - 1) card.addView(View(a).apply { setBackgroundColor(Color.argb(60, 120, 90, 40)) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (1 * dp).toInt().coerceAtLeast(1)))
        }
    }
}

class RulesActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setBar("Rule Book", "नियम पुस्तिका")
        val p = Page(this, findViewById(R.id.content))

        p.heading("About the game", "खेल के बारे में")
        p.para(
            "Raja Mantri Chor Sipahi is a classic Indian game for four players, played with four folded paper chits. Everyone picks a chit in secret, and the Mantri has to find out who the Chor is.",
            "राजा मंत्री चोर सिपाही चार खिलाड़ियों का एक पुराना भारतीय खेल है, जो चार मुड़ी हुई पर्चियों से खेला जाता है। सब छुपाकर एक-एक पर्ची उठाते हैं और मंत्री को पता लगाना होता है कि चोर कौन है।",
        )

        p.heading("The four chits", "चार पर्चियाँ")
        p.chit(Role.RAJA, "The King. Always gets 1000 points and calls on the Mantri.", "राजा को हमेशा 1000 अंक मिलते हैं। वही मंत्री को चोर पकड़ने का हुक्म देता है।")
        p.chit(Role.MANTRI, "The Minister. Keeps 800 points only if he catches the Chor.", "मंत्री को 800 अंक तभी मिलते हैं जब वह चोर को सही पकड़ता है।")
        p.chit(Role.SIPAHI, "The Soldier. Always gets 500 points.", "सिपाही को हमेशा 500 अंक मिलते हैं।")
        p.chit(Role.CHOR, "The Thief. Gets 0 if caught, but steals the Mantri's 800 if not.", "चोर पकड़ा गया तो 0 अंक, नहीं पकड़ा गया तो मंत्री के 800 अंक चोर के।")

        p.heading("How to play", "कैसे खेलें")
        p.step("1", "The four chits are folded and shuffled on the table.", "चारों पर्चियाँ मोड़कर मेज़ पर मिला दी जाती हैं।")
        p.step("2", "Each player picks one chit in turn and looks at it secretly.", "हर खिलाड़ी बारी-बारी से एक पर्ची उठाता है और छुपाकर देखता है।")
        p.step("3", "The Raja shows his chit and says: “Mantri, find the Chor!”", "राजा अपनी पर्ची दिखाता है और कहता है: “मंत्री, चोर को पकड़ो!”")
        p.step("4", "The Mantri shows his chit too, and must guess which of the other two players is the Chor.", "मंत्री भी अपनी पर्ची खोलता है और बाकी दो खिलाड़ियों में से चोर को पहचानता है।")
        p.step("5", "All chits are opened and the points are written on the scoreboard.", "सभी पर्चियाँ खोली जाती हैं और अंक स्कोरबोर्ड पर लिखे जाते हैं।")
        p.step("6", "A new round starts. The player who picks first changes every round.", "नया राउंड शुरू होता है। हर राउंड में पहले पर्ची उठाने वाला बदल जाता है।")

        p.heading("Scoring", "अंक तालिका")
        p.table(
            listOf(
                listOf("Chit • पर्ची", "Chor caught\nचोर पकड़ा", "Chor escaped\nचोर बचा"),
                listOf("राजा Raja", "1000", "1000"),
                listOf("मंत्री Mantri", "800", "0"),
                listOf("सिपाही Sipahi", "500", "500"),
                listOf("चोर Chor", "0", "800"),
            )
        )

        p.heading("Who wins?", "कौन जीतेगा?")
        p.para(
            "Choose 5, 10, 15 or 20 rounds before the game. After the last round, the player with the highest total score wins.",
            "खेल से पहले 5, 10, 15 या 20 राउंड चुनें। आखिरी राउंड के बाद जिसके कुल अंक सबसे ज़्यादा होंगे, वही विजेता है।",
        )

        p.heading("Tips", "सुझाव")
        p.step("★", "Keep a straight face! The Chor should act just like the Sipahi.", "चेहरा सामान्य रखें! चोर को बिल्कुल सिपाही की तरह बर्ताव करना चाहिए।")
        p.step("★", "Mantri, watch both players carefully before you guess.", "मंत्री जी, अनुमान लगाने से पहले दोनों खिलाड़ियों को ध्यान से देखें।")
        p.step("★", "Playing with friends on one phone? Look at your chit privately, then fold it and pass the phone.", "एक फ़ोन पर दोस्तों के साथ? अपनी पर्ची अकेले में देखें, फिर मोड़कर फ़ोन आगे बढ़ाएँ।")
    }
}

class HelpActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setBar("Help", "मदद")
        val p = Page(this, findViewById(R.id.content))

        p.heading("Game modes", "खेल के तरीके")
        p.step("1", "Play vs Computer — you against three computer players.", "कंप्यूटर के साथ — आप और तीन कंप्यूटर खिलाड़ी।")
        p.step("2", "Play with Friends — 2 to 4 people share one phone. When the screen shows your name, take the phone, pick a chit, look, then hide it and pass on. Empty seats are played by the computer.", "दोस्तों के साथ — 2 से 4 लोग एक ही फ़ोन पर। जब स्क्रीन पर आपका नाम आए, फ़ोन लें, पर्ची उठाएँ, देखें, फिर छुपाकर आगे बढ़ाएँ। खाली जगह पर कंप्यूटर खेलता है।")
        p.step("3", "Play Online — everyone plays on their own phone: over the internet with a room code, or on the same Wi-Fi / hotspot.", "ऑनलाइन — सब अपने-अपने फ़ोन पर: इंटरनेट पर रूम कोड से, या एक ही Wi-Fi / हॉटस्पॉट पर।")

        p.heading("Play over the internet (room code)", "इंटरनेट पर खेलें (रूम कोड)")
        p.step("1", "One player taps Play Online → “Create a Room”. A 6-letter room code appears.", "एक खिलाड़ी ऑनलाइन खेलें → “रूम बनाएँ” दबाए। 6 अक्षर का रूम कोड दिखेगा।")
        p.step("2", "Send the code to your friends — tap “Share Code” to send it on WhatsApp or SMS.", "कोड दोस्तों को भेजें — WhatsApp या SMS पर भेजने के लिए “कोड भेजें” दबाएँ।")
        p.step("3", "Friends open Play Online, type the code and tap “Join”. They can be anywhere, on any Wi-Fi or mobile data.", "दोस्त ऑनलाइन खेलें खोलें, कोड लिखें और “जुड़ें” दबाएँ। वे कहीं भी, किसी भी Wi-Fi या मोबाइल डेटा पर हो सकते हैं।")
        p.step("4", "The host chooses the rounds and taps “Start Game”. Empty seats are played by the computer.", "होस्ट राउंड चुनकर “खेल शुरू करें” दबाए। खाली जगह पर कंप्यूटर खेलेगा।")

        p.heading("Play on the same Wi-Fi (no internet)", "एक ही Wi-Fi पर खेलें (बिना इंटरनेट)")
        p.step("1", "Connect all phones to the same Wi-Fi. No Wi-Fi? Turn on the hotspot on one phone and connect the others to it.", "सभी फ़ोन एक ही Wi-Fi से जोड़ें। Wi-Fi नहीं है? एक फ़ोन का हॉटस्पॉट चालू करें और बाकी फ़ोन उससे जोड़ें।")
        p.step("2", "One player taps “Host on Wi-Fi”.", "एक खिलाड़ी “गेम होस्ट करें” दबाए।")
        p.step("3", "Others tap “Find Games Nearby” and choose the room, or type the address shown on the host's screen.", "बाकी खिलाड़ी “दोस्त के गेम से जुड़ें” दबाएँ और रूम चुनें, या होस्ट की स्क्रीन पर दिखा पता लिखें।")

        p.heading("During the game", "खेल के दौरान")
        p.step("✋", "Your turn to pick? The chits on the table glow. Tap any one of them.", "पर्ची उठाने की बारी? मेज़ की पर्चियाँ चमकेंगी। किसी एक को छुएँ।")
        p.step("🔍", "You are the Mantri? Tap one of the two highlighted players, then press “Catch”.", "आप मंत्री हैं? चमकते हुए दो खिलाड़ियों में से एक को छुएँ, फिर “पकड़ो” दबाएँ।")
        p.step("📊", "Tap the chart icon at the top to see the score of every round.", "हर राउंड का स्कोर देखने के लिए ऊपर चार्ट वाला आइकन दबाएँ।")
        p.step("📖", "Tap the book icon at any time to read the rules.", "नियम पढ़ने के लिए कभी भी किताब वाला आइकन दबाएँ।")

        p.heading("Questions", "सवाल-जवाब")
        p.para(
            "I can't see my friend's room.\nMake sure both phones are on the same network and allow the nearby devices / local network permission. Some office or public Wi-Fi networks stop phones from seeing each other — use a phone hotspot instead, or type the host's address.",
            "दोस्त का रूम नहीं दिख रहा?\nदेखें कि दोनों फ़ोन एक ही नेटवर्क पर हों और “आस-पास के डिवाइस / लोकल नेटवर्क” की अनुमति दी हो। कुछ ऑफ़िस या पब्लिक Wi-Fi फ़ोन को आपस में जुड़ने नहीं देते — तब हॉटस्पॉट इस्तेमाल करें या होस्ट का पता लिखें।",
        )
        p.para(
            "Does online play use internet data?\nRoom-code games use very little data (well under 1 MB per game). Same-Wi-Fi games use no internet at all.",
            "क्या ऑनलाइन खेलने में इंटरनेट डेटा लगता है?\nरूम कोड वाले गेम में बहुत कम डेटा लगता है (एक गेम में 1 MB से भी कम)। एक ही Wi-Fi वाले गेम में इंटरनेट बिल्कुल नहीं लगता।",
        )
        p.para(
            "“Room not found”?\nCheck the code with the host. A room closes when the host leaves the game.",
            "“रूम नहीं मिला”?\nहोस्ट से कोड दोबारा जाँचें। होस्ट के गेम छोड़ते ही रूम बंद हो जाता है।",
        )
        p.para(
            "What if a player leaves an online game?\nThe computer takes over their seat and the game goes on.",
            "अगर कोई खिलाड़ी ऑनलाइन गेम छोड़ दे?\nउसकी जगह कंप्यूटर खेलने लगता है और खेल चलता रहता है।",
        )
        p.para(
            "How do I turn off sound?\nUse Settings on the main menu, or the speaker icon during a game.",
            "आवाज़ कैसे बंद करें?\nमुख्य मेनू में सेटिंग्स से, या खेल के दौरान स्पीकर आइकन से।",
        )

        p.heading("Privacy", "गोपनीयता")
        p.para(
            "Scores and game history are saved only on your phone. In room-code games, your player name and moves pass through our game server (Google Firebase) and are deleted when the game ends. No ads, no tracking.",
            "स्कोर और गेम हिस्ट्री सिर्फ़ आपके फ़ोन में सेव होते हैं। रूम कोड वाले गेम में आपका नाम और चालें हमारे गेम सर्वर (Google Firebase) से होकर जाती हैं और गेम खत्म होते ही मिटा दी जाती हैं। कोई विज्ञापन या ट्रैकिंग नहीं।",
        )
    }
}

/** Saved results: totals, wins and the list of past games. */
class HistoryActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setBar("Scoreboard", "स्कोरबोर्ड")
        build()
    }

    private fun build() {
        val box = findViewById<LinearLayout>(R.id.content)
        box.removeAllViews()
        val stats = box.row()
        stats.setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
        for ((value, label) in listOf(
            Prefs.gamesPlayed.toString() to getString(R.string.games_played),
            Prefs.wins.toString() to getString(R.string.games_won),
            "%,d".format(Prefs.bestScore) to getString(R.string.best_score),
        )) {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_stat)
                setPadding(0, (12 * dp).toInt(), 0, (12 * dp).toInt())
            }
            tile.addView(label(value, 26f, getColor(R.color.gold_light), font = R.font.yatra_one).apply { gravity = Gravity.CENTER })
            tile.addView(label(biSpan(label), 13f, getColor(R.color.cream)).apply { gravity = Gravity.CENTER })
            stats.addView(tile, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (4 * dp).toInt(); marginEnd = (4 * dp).toInt()
            })
        }

        val list = Prefs.history()
        if (list.isEmpty()) {
            box.addView(label(getString(R.string.no_games), 16f, getColor(R.color.cream)).apply {
                gravity = Gravity.CENTER
                setPadding(0, (40 * dp).toInt(), 0, 0)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            return
        }
        box.addView(label("Recent games • हाल के खेल", 16f, getColor(R.color.gold_light), bold = true).apply {
            setPadding((4 * dp).toInt(), (16 * dp).toInt(), 0, (8 * dp).toInt())
        })
        val page = Page(this, box)
        for (g in list) {
            val card = page.card()
            val head = card.row()
            val modeTxt = when (g.mode) {
                Mode.COMPUTER -> "vs Computer • कंप्यूटर"
                Mode.FRIENDS -> "Friends • दोस्त"
                Mode.ONLINE -> "Online • ऑनलाइन"
            }
            head.addView(label(modeTxt, 13f, getColor(R.color.maroon), bold = true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val date = DateFormat.getMediumDateFormat(this).format(Date(g.time)) + "  " + DateFormat.getTimeFormat(this).format(Date(g.time))
            head.addView(label(date, 12f, Color.argb(170, 60, 50, 40)))
            val order = (0..3).sortedByDescending { g.totals[it] }
            for ((i, seat) in order.withIndex()) {
                val row = card.row()
                row.setPadding(0, (3 * dp).toInt(), 0, 0)
                val crown = if (i == 0) "👑 " else "    "
                val me = if (seat == g.mySeat) "  (You)" else ""
                row.addView(label(crown + g.names[seat] + me, 16f, getColor(R.color.ink), font = R.font.kalam_bold),
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(label("%,d".format(g.totals[seat]), 16f, getColor(R.color.maroon), bold = true))
            }
            card.addView(label("${g.rounds} rounds • ${g.rounds} राउंड", 12f, Color.argb(170, 60, 50, 40)).apply {
                setPadding(0, (4 * dp).toInt(), 0, 0)
            })
        }
        val clear = TextView(this, null, 0, R.style.RR_Button_Dark).apply {
            text = biSpan(getString(R.string.clear_history))
            setOnClickListener {
                Sfx.tap()
                MaterialAlertDialogBuilder(this@HistoryActivity)
                    .setTitle("Clear history? • इतिहास मिटाएँ?")
                    .setPositiveButton("Clear • मिटाएँ") { _, _ -> Prefs.clearHistory(); build() }
                    .setNegativeButton("Cancel • रद्द करें", null)
                    .show()
            }
        }
        box.addView(clear, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = (16 * dp).toInt()
        })
    }
}
