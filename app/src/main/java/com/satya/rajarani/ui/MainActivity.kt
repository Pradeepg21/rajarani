package com.satya.rajarani.ui

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.satya.rajarani.R
import com.satya.rajarani.core.Mode
import com.satya.rajarani.core.Prefs
import com.satya.rajarani.core.Role
import com.satya.rajarani.core.Sfx

class MainActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        buildLogo()
        findViewById<View>(R.id.btnComputer).setOnClickListener { open(SetupActivity.intent(this, Mode.COMPUTER)) }
        findViewById<View>(R.id.btnFriends).setOnClickListener { open(SetupActivity.intent(this, Mode.FRIENDS)) }
        findViewById<View>(R.id.btnOnline).setOnClickListener { open(Intent(this, OnlineActivity::class.java)) }
        findViewById<View>(R.id.btnRules).setOnClickListener { open(Intent(this, RulesActivity::class.java)) }
        findViewById<View>(R.id.btnHelp).setOnClickListener { open(Intent(this, HelpActivity::class.java)) }
        findViewById<View>(R.id.btnScores).setOnClickListener { open(Intent(this, HistoryActivity::class.java)) }
        findViewById<View>(R.id.btnSettings).setOnClickListener { Sfx.tap(); showSettings(this) }
        val v = packageManager.getPackageInfo(packageName, 0).versionName
        findViewById<TextView>(R.id.version).text = "v$v"
    }

    private fun open(i: Intent) {
        Sfx.tap()
        startActivity(i)
    }

    /** Logo: four crumpled paper chits (same art as the app icon). Tap to shuffle them. */
    private fun buildLogo() {
        val box = findViewById<FrameLayout>(R.id.logoChits)
        val size = (170 * dp).toInt()
        val img = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.logo_chits)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.app_name)
            scaleX = 0.6f; scaleY = 0.6f; alpha = 0f
        }
        box.addView(img, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        img.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(100).setDuration(550)
            .setInterpolator(OvershootInterpolator()).start()
        box.setOnClickListener {
            Sfx.flip()
            img.animate().rotationBy(360f).setDuration(600).setInterpolator(OvershootInterpolator(0.8f)).start()
        }
    }

    companion object {
        fun showSettings(activity: BaseActivity) {
            val dp = activity.dp
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
            }
            box.addView(activity.label("Your name • आपका नाम", 14f, activity.getColor(R.color.gold_light), bold = true))
            val name = EditText(activity).apply {
                setText(Prefs.playerName)
                hint = activity.getString(R.string.name_hint)
                setSingleLine()
                filters = arrayOf(android.text.InputFilter.LengthFilter(16))
            }
            box.addView(name)
            val sound = MaterialSwitch(activity).apply {
                text = biSpan("Sound effects\nआवाज़")
                isChecked = Prefs.sound
            }
            val vibe = MaterialSwitch(activity).apply {
                text = biSpan("Vibration\nकंपन")
                isChecked = Prefs.vibration
            }
            box.addView(sound)
            box.addView(vibe)
            MaterialAlertDialogBuilder(activity)
                .setTitle("Settings • सेटिंग्स")
                .setView(box)
                .setPositiveButton("Save • सहेजें") { _, _ ->
                    Prefs.playerName = name.text.toString()
                    Prefs.sound = sound.isChecked
                    Prefs.vibration = vibe.isChecked
                }
                .setNegativeButton("Cancel • रद्द करें", null)
                .show()
        }
    }
}
