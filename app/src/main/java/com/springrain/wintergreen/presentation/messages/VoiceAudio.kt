package com.springrain.wintergreen.presentation.messages

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sqrt

/** 真實錄音：MediaRecorder（AAC/M4A）＋ 每 80ms 取樣振幅產生波形。 */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var job: Job? = null
    private var startedAt = 0L
    private val samples = mutableListOf<Float>()

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level
    private val _elapsed = MutableStateFlow(0L)
    val elapsed: StateFlow<Long> = _elapsed

    data class Result(val file: File, val durationMs: Long, val waveform: List<Float>)

    fun start(target: File, scope: CoroutineScope): Boolean {
        stopInternal()
        samples.clear()
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(target.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = target
            startedAt = System.currentTimeMillis()
            job = scope.launch(Dispatchers.Default) {
                while (isActive) {
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val norm = sqrt(amp / 32767f).coerceIn(0f, 1f)
                    samples += norm
                    _level.value = norm
                    _elapsed.value = System.currentTimeMillis() - startedAt
                    delay(80)
                }
            }
            true
        }.getOrElse { r.release(); false }
    }

    fun stop(): Result? {
        val f = file ?: return null
        val dur = System.currentTimeMillis() - startedAt
        val ok = stopInternal()
        if (!ok || dur < 600) { f.delete(); return null }
        return Result(f, dur, downsample(samples, 40))
    }

    fun cancel() { stopInternal(); file?.delete(); file = null }

    private fun stopInternal(): Boolean {
        job?.cancel(); job = null
        val r = recorder ?: return false
        recorder = null
        _level.value = 0f
        return runCatching { r.stop(); true }.getOrDefault(false).also { r.release() }
    }

    private fun downsample(src: List<Float>, n: Int): List<Float> {
        if (src.isEmpty()) return List(n) { 0.1f }
        return List(n) { i ->
            val from = i * src.size / n
            val to = ((i + 1) * src.size / n).coerceAtLeast(from + 1).coerceAtMost(src.size)
            src.subList(from, to).maxOrNull()?.coerceAtLeast(0.08f) ?: 0.08f
        }
    }
}

/** 語音訊息播放器：同一時間只播放一則，提供進度給波形動畫。 */
class VoicePlayer(private val context: Context, private val scope: CoroutineScope) {
    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    val playingId = MutableStateFlow<Long?>(null)
    val progress = MutableStateFlow(0f)

    fun toggle(id: Long, uri: String) {
        if (playingId.value == id) { stop(); return }
        stop()
        val mp = MediaPlayer()
        runCatching {
            mp.setDataSource(context, Uri.parse(uri))
            mp.setOnCompletionListener { stop() }
            mp.prepare()
            mp.start()
            player = mp
            playingId.value = id
            ticker = scope.launch {
                while (isActive) {
                    val p = player ?: break
                    progress.value = runCatching { p.currentPosition.toFloat() / p.duration.coerceAtLeast(1) }.getOrDefault(0f)
                    delay(60)
                }
            }
        }.onFailure { mp.release() }
    }

    fun stop() {
        ticker?.cancel()
        player?.run { runCatching { stop() }; release() }
        player = null
        playingId.value = null
        progress.value = 0f
    }
}
