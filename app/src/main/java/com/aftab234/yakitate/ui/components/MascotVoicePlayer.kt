package com.aftab234.yakitate.ui.components

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import com.aftab234.yakitate.R

enum class MascotVoiceClip {
    STREAK,
    MILESTONE,
    HELLO,
    GOAL
}

object MascotVoicePlayer {
    private var activePlayer: MediaPlayer? = null

    fun play(
        context: Context,
        clip: MascotVoiceClip,
        isItalian: Boolean,
        ignoreSilentMode: Boolean = false
    ) {
        if (!ignoreSilentMode) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return
            }
        }

        val resId = resolveRawRes(clip, isItalian)
        stop()
        runCatching {
            val mp = MediaPlayer.create(context.applicationContext, resId) ?: return
            activePlayer = mp
            mp.setOnCompletionListener { player ->
                runCatching { player.release() }
                if (activePlayer === player) activePlayer = null
            }
            mp.setOnErrorListener { player, _, _ ->
                runCatching { player.release() }
                if (activePlayer === player) activePlayer = null
                true
            }
            mp.start()
        }
    }

    fun stop() {
        val current = activePlayer ?: return
        activePlayer = null
        runCatching {
            if (current.isPlaying) current.stop()
        }
        runCatching { current.release() }
    }

    private fun resolveRawRes(clip: MascotVoiceClip, isItalian: Boolean): Int = if (isItalian) {
        when (clip) {
            MascotVoiceClip.STREAK -> R.raw.voice_cheer_it_streak
            MascotVoiceClip.MILESTONE -> R.raw.voice_cheer_it_milestone
            MascotVoiceClip.HELLO -> R.raw.voice_cheer_it_hello
            MascotVoiceClip.GOAL -> R.raw.voice_cheer_it_goal
        }
    } else {
        when (clip) {
            MascotVoiceClip.STREAK -> R.raw.voice_cheer_en_streak
            MascotVoiceClip.MILESTONE -> R.raw.voice_cheer_en_milestone
            MascotVoiceClip.HELLO -> R.raw.voice_cheer_en_hello
            MascotVoiceClip.GOAL -> R.raw.voice_cheer_en_goal
        }
    }
}
