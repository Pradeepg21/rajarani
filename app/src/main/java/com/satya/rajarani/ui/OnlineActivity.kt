package com.satya.rajarani.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.app.ActivityCompat
import com.satya.rajarani.R
import com.satya.rajarani.core.Bi
import com.satya.rajarani.core.ClientController
import com.satya.rajarani.core.HostController
import com.satya.rajarani.core.Net
import com.satya.rajarani.core.Transports
import com.satya.rajarani.net.Cloud
import com.satya.rajarani.core.Prefs
import com.satya.rajarani.core.Session
import com.satya.rajarani.core.Sfx
import com.satya.rajarani.net.Lan
import com.satya.rajarani.net.RoomFinder

/** Host or join a game over the internet (room code) or on the same Wi-Fi / hotspot. */
class OnlineActivity : BaseActivity() {
    private var host: HostController? = null
    private var client: ClientController? = null
    private var finder: RoomFinder? = null
    private var handedOff = false
    private val rooms = mutableMapOf<String, RoomFinder.Room>()
    private var busy = false

    private lateinit var panelChoose: View
    private lateinit var panelHost: View
    private lateinit var panelJoin: View
    private lateinit var panelWaiting: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_online)
        setBar("Play Online", "ऑनलाइन खेलें")
        panelChoose = findViewById(R.id.panelChoose)
        panelHost = findViewById(R.id.panelHost)
        panelJoin = findViewById(R.id.panelJoin)
        panelWaiting = findViewById(R.id.panelWaiting)

        val nameBox = findViewById<EditText>(R.id.myName)
        nameBox.setText(Prefs.playerName)

        if (!Transports.internetReady(this)) {
            findViewById<View>(R.id.internetBox).visibility = View.GONE
            findViewById<TextView>(R.id.onlineTip).setText(R.string.online_tip_lan)
        }
        findViewById<View>(R.id.btnCreateRoom).setOnClickListener {
            Sfx.tap()
            val n = myName(nameBox) ?: return@setOnClickListener
            startHosting(n, Net.INTERNET)
        }
        val codeBox = findViewById<EditText>(R.id.codeInput)
        findViewById<View>(R.id.btnJoinCode).setOnClickListener {
            Sfx.tap()
            myName(nameBox) ?: return@setOnClickListener
            val code = Cloud.cleanCode(codeBox.text.toString())
            if (code == null) {
                toast(Bi("Enter the 6-letter room code from the host", "होस्ट का 6 अक्षर वाला रूम कोड लिखें"))
                codeBox.requestFocus()
            } else {
                join(Net.INTERNET, code)
            }
        }
        findViewById<View>(R.id.btnHost).setOnClickListener {
            Sfx.tap()
            val n = myName(nameBox) ?: return@setOnClickListener
            requestLocalNetwork()
            startHosting(n, Net.LAN)
        }
        findViewById<View>(R.id.btnJoin).setOnClickListener {
            Sfx.tap()
            myName(nameBox) ?: return@setOnClickListener
            requestLocalNetwork()
            startSearching()
        }
        findViewById<View>(R.id.btnShareCode).setOnClickListener {
            Sfx.tap()
            val code = host?.address ?: return@setOnClickListener
            val text = "Let's play Raja Mantri Chor Sipahi! Open the app → Play Online → enter room code $code\n" +
                "राजा मंत्री चोर सिपाही खेलते हैं! ऐप खोलें → ऑनलाइन खेलें → रूम कोड $code डालें"
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
        }
        findViewById<View>(R.id.btnJoinIp).setOnClickListener {
            Sfx.tap()
            val ip = findViewById<EditText>(R.id.ipInput).text.toString().trim()
            if (!Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(ip)) {
                toast(Bi("Enter a valid address like 192.168.1.5", "सही पता लिखें, जैसे 192.168.1.5"))
            } else {
                join(Net.LAN, ip)
            }
        }
        val rounds = findViewById<RadioGroup>(R.id.rounds)
        rounds.check(when (Prefs.rounds) { 5 -> R.id.r5; 15 -> R.id.r15; 20 -> R.id.r20; else -> R.id.r10 })
        findViewById<View>(R.id.btnStartOnline).setOnClickListener {
            Sfx.tap()
            val h = host ?: return@setOnClickListener
            val r = when (rounds.checkedRadioButtonId) { R.id.r5 -> 5; R.id.r15 -> 15; R.id.r20 -> 20; else -> 10 }
            Prefs.rounds = r
            h.onLobby = null
            h.startGame(r)
            handOff(h)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (panelChoose.visibility == View.VISIBLE) finish() else backToChoose()
            }
        })
        findViewById<View>(R.id.btnBack).setOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    /** Android 17+ asks the user before an app may talk to devices on the local network. */
    private fun requestLocalNetwork() {
        if (Build.VERSION.SDK_INT >= 37) {
            ActivityCompat.requestPermissions(this, arrayOf("android.permission.ACCESS_LOCAL_NETWORK"), 7)
        }
    }

    private fun myName(box: EditText): String? {
        val n = box.text.toString().trim()
        if (n.isEmpty()) {
            toast(Bi("Please enter your name", "कृपया अपना नाम लिखें"))
            box.requestFocus()
            return null
        }
        Prefs.playerName = n
        return n
    }

    private fun show(panel: View) {
        for (p in listOf(panelChoose, panelHost, panelJoin, panelWaiting)) p.visibility = if (p == panel) View.VISIBLE else View.GONE
    }

    private fun startHosting(name: String, net: Net) {
        if (busy) return
        busy = true
        val h = HostController(this, name, net)
        host = h
        if (net == Net.INTERNET) toast(Bi("Creating room…", "रूम बन रहा है…"))
        h.open { error ->
            busy = false
            if (host !== h) return@open
            if (error != null) {
                toast(error)
                h.close()
                host = null
                return@open
            }
            h.onLobby = { renderSeats(findViewById(R.id.hostSeats), it, hosting = true) }
            val label = findViewById<TextView>(R.id.hostIpLabel)
            val value = findViewById<TextView>(R.id.hostIp)
            val share = findViewById<View>(R.id.btnShareCode)
            if (net == Net.INTERNET) {
                label.setText(R.string.code_label)
                value.text = h.address
                value.textSize = 40f
                value.letterSpacing = 0.18f
                share.visibility = View.VISIBLE
            } else {
                label.setText(R.string.host_ip_label)
                val ips = h.address
                value.text = ips.ifEmpty { "Turn on Wi-Fi or Hotspot\nWi-Fi या हॉटस्पॉट चालू करें" }
                value.textSize = 28f
                value.letterSpacing = 0f
                share.visibility = View.GONE
            }
            renderSeats(findViewById(R.id.hostSeats), h.lobbyNames(), hosting = true)
            show(panelHost)
        }
    }

    private fun startSearching() {
        show(panelJoin)
        rooms.clear()
        renderRooms()
        val f = RoomFinder(this)
        finder = f
        f.discover(
            onFound = { room -> rooms[room.name] = room; renderRooms() },
            onLost = { n -> rooms.remove(n); renderRooms() },
        )
    }

    private fun renderRooms() {
        val box = findViewById<LinearLayout>(R.id.rooms)
        box.removeAllViews()
        for (room in rooms.values) {
            val v = layoutInflater.inflate(R.layout.item_room, box, false)
            v.findViewById<TextView>(R.id.roomName).text = room.name
            v.findViewById<TextView>(R.id.roomAddr).text = "${room.host}  •  Tap to join / जुड़ने के लिए छुएँ"
            v.setOnClickListener { Sfx.tap(); join(Net.LAN, "${room.host}:${room.port}") }
            box.addView(v)
        }
    }

    private fun join(net: Net, addr: String) {
        if (busy) return
        busy = true
        client?.close()
        val c = ClientController(this, Prefs.playerName, net, addr)
        client = c
        c.onConnected = {
            busy = false
            finder?.stop()
            findViewById<TextView>(R.id.waitRoom).text =
                if (net == Net.INTERNET) "Room • रूम  $addr" else ""
            show(panelWaiting)
        }
        c.onFailed = { msg ->
            busy = false
            toast(msg)
            c.close()
            if (client == c) client = null
            if (panelWaiting.visibility == View.VISIBLE) {
                if (net == Net.LAN) startSearching() else show(panelChoose)
            }
        }
        c.onLobby = { renderSeats(findViewById(R.id.waitSeats), it, hosting = false) }
        c.onStarted = { handOff(c) }
        c.onEnded = { msg ->
            busy = false
            toast(msg)
            c.close()
            client = null
            backToChoose()
        }
        toast(Bi("Connecting to $addr…", "$addr से जुड़ रहे हैं…"))
        c.connect()
    }

    private fun renderSeats(box: LinearLayout, names: List<String>, hosting: Boolean) {
        box.removeAllViews()
        for (i in 0 until 4) {
            val v = layoutInflater.inflate(R.layout.item_seat, box, false)
            val joined = i < names.size
            v.findViewById<TextView>(R.id.seatNo).text = "${i + 1}"
            v.findViewById<TextView>(R.id.seatName).text = when {
                joined && i == 0 -> "${names[0]}  (Host / होस्ट)"
                joined -> names[i]
                else -> "Waiting… or Computer • इंतज़ार… या कंप्यूटर"
            }
            v.alpha = if (joined) 1f else 0.55f
            box.addView(v)
        }
        if (hosting && names.size > 1) Sfx.tap()
    }

    private fun handOff(c: com.satya.rajarani.core.GameController) {
        handedOff = true
        finder?.stop()
        Session.controller?.let { if (it !== c) it.close() }
        Session.controller = c
        startActivity(Intent(this, GameActivity::class.java))
        finish()
    }

    private fun backToChoose() {
        busy = false
        finder?.stop()
        finder = null
        host?.close()
        host = null
        client?.close()
        client = null
        show(panelChoose)
    }

    private fun toast(b: Bi) = Toast.makeText(this, "${b.en}\n${b.hi}", Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        super.onDestroy()
        if (!handedOff) {
            finder?.stop()
            host?.close()
            client?.close()
        }
    }
}
