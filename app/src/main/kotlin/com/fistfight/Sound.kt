package com.fistfight

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool

/**
 * Sesler app/src/main/assets/snd/ papkasynda. Faýl ady = ses ady (mp3, ogg ýa-da wav).
 * Öz sesiňi goýmak üçin şol ady bilen faýly çalyş: mysal üçin snd/punch.mp3
 */
object Snd {
    private val names = listOf(
        "swing", "punch", "kick", "strong", "block", "jump", "land", "fall", "getup",
        "round", "fight", "ko", "win", "lose", "timeup", "click", "start"
    )
    // sesiň güýji (0..1)
    private val gain = mapOf(
        "swing" to 0.7f, "punch" to 1f, "kick" to 1f, "strong" to 1f, "block" to 0.9f,
        "jump" to 0.6f, "land" to 0.6f, "fall" to 0.9f, "getup" to 0.5f, "round" to 0.9f,
        "fight" to 0.9f, "ko" to 1f, "win" to 0.9f, "lose" to 0.8f, "timeup" to 0.8f,
        "click" to 0.7f, "start" to 0.8f
    )
    private val musicGain = mapOf("menu_music" to 0.45f, "fight_music" to 0.30f)

    private var ctx: Context? = null
    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private var mp: MediaPlayer? = null
    private var cur = ""
    @Volatile var enabled = true

    private fun files(c: Context): List<String> = c.assets.list("snd")?.toList() ?: emptyList()
    private fun pick(all: List<String>, base: String): String? =
        all.firstOrNull { it == "$base.mp3" } ?: all.firstOrNull { it.startsWith("$base.") }

    fun init(c: Context) {
        if (pool != null) return
        ctx = c.applicationContext
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val sp = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build()
        val all = files(c)
        for (n in names) {
            val f = pick(all, n) ?: continue
            try {
                c.assets.openFd("snd/$f").use { ids[n] = sp.load(it, 1) }
            } catch (_: Exception) { }
        }
        pool = sp
    }

    fun play(name: String) {
        if (!enabled) return
        val id = ids[name] ?: return
        val g = gain[name] ?: 1f
        pool?.play(id, g, g, 1, 0, 1f)
    }

    fun music(name: String) {
        if (name == cur) return
        stopMusic()
        cur = name
        val c = ctx ?: return
        val f = pick(files(c), name) ?: return
        try {
            c.assets.openFd("snd/$f").use { fd ->
                val m = MediaPlayer()
                m.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                )
                m.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                m.isLooping = true
                val v = musicGain[name] ?: 0.4f
                m.setVolume(v, v)
                m.prepare()
                if (enabled) m.start()
                mp = m
            }
        } catch (_: Exception) {
            mp = null
        }
    }

    fun stopMusic() {
        mp?.release(); mp = null; cur = ""
    }

    fun pause() { mp?.let { if (it.isPlaying) it.pause() } }
    fun resume() { if (enabled) mp?.let { if (!it.isPlaying) it.start() } }
}
