package com.blackjack.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Haptics through the view, so the system "touch feedback" setting is respected. No permission needed. */
object Haptics {
    fun play(view: View, event: GameEvent) {
        val constant = when (event) {
            GameEvent.CARD, GameEvent.FLIP -> HapticFeedbackConstants.CLOCK_TICK
            GameEvent.CHIP -> HapticFeedbackConstants.KEYBOARD_TAP
            GameEvent.WIN, GameEvent.BLACKJACK ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
            GameEvent.LOSE ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            GameEvent.PUSH, GameEvent.SHUFFLE -> return
        }
        view.performHapticFeedback(constant)
    }
}

/**
 * Small synthesized sound effects (no audio assets). Each effect is rendered once into a static
 * [AudioTrack]; [release] frees them.
 */
class SoundEffects {
    private val rate = 44_100
    private val tracks = mutableMapOf<GameEvent, AudioTrack>()

    fun play(event: GameEvent) {
        val track = tracks.getOrPut(event) { build(render(event)) }
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    fun release() {
        tracks.values.forEach { runCatching { it.release() } }
        tracks.clear()
    }

    private fun build(pcm: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        return track
    }

    private fun render(event: GameEvent): ShortArray = when (event) {
        GameEvent.CARD -> noise(0.045, decay = 90.0, gain = 0.35)
        GameEvent.FLIP -> noise(0.06, decay = 60.0, gain = 0.3)
        GameEvent.SHUFFLE -> riffle()
        GameEvent.CHIP -> mix(tone(2600.0, 0.05, 70.0, 0.25), tone(3400.0, 0.05, 90.0, 0.18))
        GameEvent.WIN -> concat(tone(659.0, 0.09, 18.0, 0.3), tone(988.0, 0.16, 12.0, 0.3))
        GameEvent.BLACKJACK -> concat(tone(659.0, 0.08, 18.0, 0.3), tone(831.0, 0.08, 18.0, 0.3), tone(1319.0, 0.2, 10.0, 0.3))
        GameEvent.LOSE -> concat(tone(392.0, 0.12, 12.0, 0.28), tone(294.0, 0.2, 9.0, 0.28))
        GameEvent.PUSH -> tone(523.0, 0.12, 16.0, 0.22)
    }

    private fun samples(seconds: Double) = (seconds * rate).toInt()

    private fun tone(freq: Double, seconds: Double, decay: Double, gain: Double): ShortArray =
        ShortArray(samples(seconds)) { i ->
            val t = i.toDouble() / rate
            val attack = (i / (rate * 0.004)).coerceAtMost(1.0)
            (sin(2 * PI * freq * t) * exp(-decay * t) * attack * gain * Short.MAX_VALUE).toInt().toShort()
        }

    private fun noise(seconds: Double, decay: Double, gain: Double, seed: Int = 1): ShortArray {
        val rnd = Random(seed)
        var last = 0.0
        return ShortArray(samples(seconds)) { i ->
            val t = i.toDouble() / rate
            last = last * 0.55 + (rnd.nextDouble() * 2 - 1) * 0.45 // gentle low-pass
            (last * exp(-decay * t) * gain * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun riffle(): ShortArray = concat(*Array(9) { noise(0.03, 120.0, 0.25, seed = it + 3) })

    private fun concat(vararg parts: ShortArray): ShortArray {
        val out = ShortArray(parts.sumOf { it.size })
        var at = 0
        for (p in parts) { p.copyInto(out, at); at += p.size }
        return out
    }

    private fun mix(a: ShortArray, b: ShortArray): ShortArray =
        ShortArray(maxOf(a.size, b.size)) { i ->
            ((a.getOrElse(i) { 0 } + b.getOrElse(i) { 0 }).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())).toShort()
        }
}
