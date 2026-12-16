package com.springrain.wintergreen.presentation.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.springrain.wintergreen.domain.model.AmbientSound
import com.springrain.wintergreen.domain.model.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * 療癒音效引擎：
 * - SoundPool 播放短提示音（首次啟動時於 cacheDir/sfx 合成 WAV 並載入）。
 * - AudioTrack（MODE_STATIC + loop points）播放無縫循環環境音。
 * - 總開關、獨立音量、環境音選擇與一鍵靜音皆由 DataStore 設定驅動。
 */
class SoundEffectsManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
    private val ids = mutableMapOf<SoundSynth.Sfx, Int>()

    @Volatile private var enabled = true
    @Volatile private var volume = 0.7f
    private var ambientTrack: AudioTrack? = null
    private var ambientKind: AmbientSound = AmbientSound.NONE
    private var ambientVolume = 0.4f
    private var ambientAllowed = true
    private val ambientLock = Mutex()

    init {
        scope.launch {
            val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
            SoundSynth.Sfx.entries.forEach { sfx ->
                val f = File(dir, "${sfx.name.lowercase()}_v1.wav")
                if (!f.exists()) f.writeBytes(SoundSynth.toWav(SoundSynth.render(sfx)))
                ids[sfx] = pool.load(f.absolutePath, 1)
            }
        }
    }

    fun apply(settings: AppSettings) {
        enabled = settings.soundEnabled
        volume = settings.soundVolume
        ambientVolume = settings.ambientVolume
        val wanted = if (settings.soundEnabled) settings.ambient else AmbientSound.NONE
        scope.launch { setAmbient(wanted) }
    }

    fun play(sfx: SoundSynth.Sfx, rate: Float = 1f) {
        if (!enabled || volume <= 0f) return
        val id = ids[sfx] ?: return
        pool.play(id, volume, volume, 1, 0, rate)
    }

    fun tap() = play(SoundSynth.Sfx.TAP)
    fun pop() = play(SoundSynth.Sfx.POP)
    fun bubble() = play(SoundSynth.Sfx.BUBBLE)
    fun send() = play(SoundSynth.Sfx.SEND)
    fun chime() = play(SoundSynth.Sfx.CHIME)
    fun crystal() = play(SoundSynth.Sfx.CRYSTAL)
    fun shutter() = play(SoundSynth.Sfx.SHUTTER)

    /** App 進入背景時暫停環境音，回到前景再恢復。 */
    fun setForeground(foreground: Boolean) {
        ambientAllowed = foreground
        scope.launch {
            ambientLock.withLock {
                ambientTrack?.let { if (foreground) it.play() else it.pause() }
            }
        }
    }

    private suspend fun setAmbient(kind: AmbientSound) = ambientLock.withLock {
        if (kind == ambientKind && ambientTrack != null) {
            ambientTrack?.setVolume(ambientVolume)
            return@withLock
        }
        ambientTrack?.run { runCatching { stop() }; release() }
        ambientTrack = null
        ambientKind = kind
        val pcm = SoundSynth.ambient(kind) ?: return@withLock
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SoundSynth.AMBIENT_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        track.setLoopPoints(0, pcm.size, -1)
        track.setVolume(ambientVolume)
        if (ambientAllowed) track.play()
        ambientTrack = track
    }

    fun release() {
        pool.release()
        ambientTrack?.release()
    }
}
