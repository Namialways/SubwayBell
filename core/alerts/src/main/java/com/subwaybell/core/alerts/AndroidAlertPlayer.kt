package com.subwaybell.core.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.subwaybell.core.domain.model.AlertMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidAlertPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) : AlertPlayer {
    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }
    private var ringtone: Ringtone? = null

    override fun playTransferAlert(mode: AlertMode) {
        play(mode, AlertPatterns.transfer())
    }

    override fun playDestinationAlert(mode: AlertMode) {
        play(mode, AlertPatterns.destination())
    }

    override fun stop() {
        vibrator.cancel()
        ringtone?.stop()
        ringtone = null
    }

    private fun play(mode: AlertMode, pattern: AlertPattern) {
        stop()
        when (mode) {
            AlertMode.Vibrate -> vibrate(pattern)
            AlertMode.Sound -> playSound()
        }
    }

    private fun vibrate(pattern: AlertPattern) {
        val timings = pattern.timings.toLongArray()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            vibrator.vibrate(
                VibrationEffect.createWaveform(timings, pattern.repeatIndex),
                attributes,
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, pattern.repeatIndex)
        }
    }

    private fun playSound() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        ringtone = RingtoneManager.getRingtone(context, uri)?.also { tone ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                tone.isLooping = false
            }
            tone.play()
        }
    }
}
