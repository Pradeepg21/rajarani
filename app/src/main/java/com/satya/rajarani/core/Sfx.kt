package com.satya.rajarani.core

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.satya.rajarani.R

/** Small sound effects and haptics, both switchable in settings. */
object Sfx {
    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Int, Int>()
    private var vibrator: Vibrator? = null

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            ).build()
        for (res in listOf(R.raw.flip, R.raw.shuffle, R.raw.correct, R.raw.wrong, R.raw.win, R.raw.tap)) {
            ids[res] = p.load(context, res, 1)
        }
        pool = p
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun play(res: Int, volume: Float = 1f) {
        if (!Prefs.sound) return
        val id = ids[res] ?: return
        pool?.play(id, volume, volume, 1, 0, 1f)
    }

    fun flip() = play(R.raw.flip)
    fun shuffle() = play(R.raw.shuffle)
    fun correct() = play(R.raw.correct)
    fun wrong() = play(R.raw.wrong)
    fun win() = play(R.raw.win)
    fun tap() = play(R.raw.tap, 0.6f)

    fun buzz(ms: Long = 30) {
        if (!Prefs.vibration) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
