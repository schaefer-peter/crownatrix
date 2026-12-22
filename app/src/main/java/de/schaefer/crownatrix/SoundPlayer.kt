package de.schaefer.crownatrix

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/** Plays short sound effects. Loading is asynchronous, so an early call may be silent. */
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
    private val loaded = HashMap<Int, Int>()

    init {
        for (id in listOf(R.raw.sfx_place, R.raw.sfx_mark, R.raw.sfx_error, R.raw.sfx_win)) {
            loaded[id] = pool.load(context.applicationContext, id, 1)
        }
    }

    fun play(resId: Int, volume: Float = 1f) {
        loaded[resId]?.let { pool.play(it, volume, volume, 1, 0, 1f) }
    }

    fun release() = pool.release()
}
