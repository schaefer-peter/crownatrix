package de.schaefer.crownatrix

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import de.schaefer.crownatrix.engine.GameEvent
import kotlin.random.Random

/** The raw resource for [event] in the chosen [theme]. */
fun soundRes(theme: SoundTheme, event: GameEvent): Int = when (theme) {
    SoundTheme.SOFT -> when (event) {
        GameEvent.MARK -> R.raw.sfx_soft_mark
        GameEvent.QUEEN -> R.raw.sfx_soft_place
        GameEvent.CONFLICT, GameEvent.MISTAKE, GameEvent.LOST -> R.raw.sfx_soft_error
        GameEvent.WON -> R.raw.sfx_soft_win
    }
    SoundTheme.BRIGHT -> when (event) {
        GameEvent.MARK -> R.raw.sfx_bright_mark
        GameEvent.QUEEN -> R.raw.sfx_bright_place
        GameEvent.CONFLICT, GameEvent.MISTAKE, GameEvent.LOST -> R.raw.sfx_bright_error
        GameEvent.WON -> R.raw.sfx_bright_win
    }
    SoundTheme.MINIMAL -> when (event) {
        GameEvent.MARK -> R.raw.sfx_minimal_mark
        GameEvent.QUEEN -> R.raw.sfx_minimal_place
        GameEvent.CONFLICT, GameEvent.MISTAKE, GameEvent.LOST -> R.raw.sfx_minimal_error
        GameEvent.WON -> R.raw.sfx_minimal_win
    }
}

/** Plays the short sound effects. Loading is asynchronous, so an early call may be silent. */
class SoundPlayer(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = HashMap<Int, Int>()

    init {
        for (res in allSounds) ids[res] = pool.load(context.applicationContext, res, 1)
    }

    /** [varyPitch] slightly randomises the pitch so repeated sounds do not feel mechanical. */
    fun play(res: Int, varyPitch: Boolean = false) {
        val id = ids[res] ?: return
        val rate = if (varyPitch) 1f + (Random.nextFloat() - 0.5f) * 0.06f else 1f
        pool.play(id, 1f, 1f, 1, 0, rate)
    }

    fun release() = pool.release()

    private companion object {
        val allSounds = listOf(
            R.raw.sfx_soft_place, R.raw.sfx_soft_mark, R.raw.sfx_soft_error, R.raw.sfx_soft_win,
            R.raw.sfx_bright_place, R.raw.sfx_bright_mark, R.raw.sfx_bright_error, R.raw.sfx_bright_win,
            R.raw.sfx_minimal_place, R.raw.sfx_minimal_mark, R.raw.sfx_minimal_error, R.raw.sfx_minimal_win,
        )
    }
}
