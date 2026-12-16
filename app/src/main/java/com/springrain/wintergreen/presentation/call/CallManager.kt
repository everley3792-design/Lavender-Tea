package com.springrain.wintergreen.presentation.call

import android.content.Context
import android.media.AudioManager
import com.springrain.wintergreen.domain.model.AppSettings
import com.springrain.wintergreen.domain.model.CallStatus
import com.springrain.wintergreen.domain.model.Identity
import com.springrain.wintergreen.domain.model.MessageType
import com.springrain.wintergreen.domain.repository.MessageRepository
import com.springrain.wintergreen.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import org.webrtc.*
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class CallPhase { IDLE, UNCONFIGURED, CONNECTING_SIGNAL, CALLING, RINGING, CONNECTING_MEDIA, CONNECTED, ENDED, FAILED }

data class CallUiState(
    val phase: CallPhase = CallPhase.IDLE,
    val peerId: String = "rainne",
    val isIncoming: Boolean = false,
    val isLoopback: Boolean = false,
    val muted: Boolean = false,
    val speaker: Boolean = false,
    val connectedAt: Long? = null,
    val signalStatus: SignalingClient.Status = SignalingClient.Status.DISCONNECTED,
    val iceState: String = "NEW",
    val message: String = ""
)

/**
 * 跨界靈脈語音通話（WebRTC 音訊管線）：
 * PeerConnectionFactory → AudioSource/AudioTrack → PeerConnection（Unified Plan）→ SDP offer/answer 與 ICE candidate 經 WebSocket 交換。
 * 計時器只在 ICE 真正連線（CONNECTED/COMPLETED）後才開始，絕不以假計時冒充連線。
 * 另提供「本機迴路測試」：在同一台裝置建立兩個 PeerConnection 直接互換 SDP/ICE，驗證麥克風與音訊管線。
 */
class CallManager(
    private val context: Context,
    private val settings: SettingsRepository,
    private val messages: MessageRepository,
    http: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val signaling = SignalingClient(http)
    private val _state = MutableStateFlow(CallUiState())
    val state: StateFlow<CallUiState> = _state.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var pc: PeerConnection? = null
    private var loopbackPeer: PeerConnection? = null
    private var pendingOffer: String? = null
    private val pendingCandidates = mutableListOf<IceCandidate>()
    private var callLogId: Long? = null
    private var myId = Identity.EVERLEY.userId
    private var peerId = Identity.RAINNE.userId
    private var listenJob: Job? = null
    private var timeoutJob: Job? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    init {
        scope.launch { signaling.statusFlow.collect { s -> _state.update { it.copy(signalStatus = s) } } }
        scope.launch { signaling.incoming.collect { handleSignal(it) } }
    }

    private fun ensureFactory(): PeerConnectionFactory = factory ?: run {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions())
        val adm = JavaAudioDeviceModule.builder(context)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        PeerConnectionFactory.builder().setAudioDeviceModule(adm).createPeerConnectionFactory().also { factory = it }
    }

    private fun iceServers(s: AppSettings): List<PeerConnection.IceServer> = buildList {
        if (s.stunUrl.isNotBlank()) add(PeerConnection.IceServer.builder(s.stunUrl).createIceServer())
        if (s.turnUrl.isNotBlank()) add(
            PeerConnection.IceServer.builder(s.turnUrl).setUsername(s.turnUsername).setPassword(s.turnPassword).createIceServer()
        )
    }

    private fun room(s: AppSettings) = s.syncSpaceId.ifBlank { "spring-rain-wintergreen" }

    /** 進入前景時保持訊號連線，才能接聽來電。未設定訊號伺服器時不做任何事。 */
    fun startListening() {
        if (listenJob?.isActive == true) return
        listenJob = scope.launch {
            val s = settings.current()
            myId = s.identity.userId
            peerId = s.identity.counterpart.userId
            if (s.signalingUrl.isBlank()) return@launch
            if (signaling.status.value != SignalingClient.Status.CONNECTED) signaling.connect(s.signalingUrl, room(s), myId, s.backendToken)
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        if (_state.value.phase in listOf(CallPhase.IDLE, CallPhase.ENDED, CallPhase.FAILED, CallPhase.UNCONFIGURED)) signaling.disconnect()
    }

    fun startOutgoing() = scope.launch {
        val s = settings.current()
        myId = s.identity.userId
        peerId = s.identity.counterpart.userId
        if (s.signalingUrl.isBlank()) {
            _state.value = CallUiState(phase = CallPhase.UNCONFIGURED, peerId = peerId,
                message = "帷幕訊號未連接（請於設定配置訊號伺服器，或切換本機迴路語音測試）")
            return@launch
        }
        _state.value = CallUiState(phase = CallPhase.CONNECTING_SIGNAL, peerId = peerId, message = "正在連接訊號伺服器…")
        if (signaling.status.value != SignalingClient.Status.CONNECTED) {
            signaling.connect(s.signalingUrl, room(s), myId, s.backendToken)
            var waited = 0
            while (signaling.status.value == SignalingClient.Status.CONNECTING && waited < 8000) { delay(100); waited += 100 }
        }
        if (signaling.status.value != SignalingClient.Status.CONNECTED) {
            _state.update { it.copy(phase = CallPhase.FAILED, message = "帷幕訊號未連接：${signaling.lastError.value ?: "無法連線訊號伺服器"}") }
            logCall(myId, peerId, CallStatus.FAILED)
            return@launch
        }
        callLogId = messages.startCall(myId, peerId, CallStatus.MISSED)
        runCatching {
            val peer = createPeer(s, onCandidate = { c -> signaling.send(SignalMessage("candidate", myId, peerId, sdpMid = c.sdpMid, sdpMLineIndex = c.sdpMLineIndex, candidate = c.sdp)) })
            val offer = peer.createSdp(offer = true)
            peer.setLocal(offer)
            signaling.send(SignalMessage("offer", myId, peerId, sdp = offer.description))
            _state.update { it.copy(phase = CallPhase.CALLING, message = "正在穿越帷幕呼叫對方…") }
            timeoutJob = scope.launch {
                delay(45_000)
                if (_state.value.phase == CallPhase.CALLING) endCall(CallStatus.MISSED, "對方沒有回應（可能不在線上）")
            }
        }.onFailure { fail("建立通話失敗：${it.message}") }
    }

    fun accept() = scope.launch {
        val offer = pendingOffer ?: return@launch
        val s = settings.current()
        _state.update { it.copy(phase = CallPhase.CONNECTING_MEDIA, message = "正在建立音訊通道…") }
        callLogId = messages.startCall(peerId, myId, CallStatus.MISSED)
        runCatching {
            val peer = createPeer(s, onCandidate = { c -> signaling.send(SignalMessage("candidate", myId, peerId, sdpMid = c.sdpMid, sdpMLineIndex = c.sdpMLineIndex, candidate = c.sdp)) })
            peer.setRemote(SessionDescription(SessionDescription.Type.OFFER, offer))
            drainCandidates()
            val answer = peer.createSdp(offer = false)
            peer.setLocal(answer)
            signaling.send(SignalMessage("answer", myId, peerId, sdp = answer.description))
        }.onFailure { fail("接聽失敗：${it.message}") }
    }

    fun decline() = scope.launch {
        signaling.send(SignalMessage("decline", myId, peerId))
        messages.startCall(peerId, myId, CallStatus.DECLINED).let { messages.finishCall(it, CallStatus.DECLINED) }
        cleanup()
        _state.update { it.copy(phase = CallPhase.ENDED, message = "已拒絕來電") }
    }

    fun hangUp() = scope.launch {
        if (!_state.value.isLoopback) signaling.send(SignalMessage("hangup", myId, peerId))
        val connected = _state.value.connectedAt != null
        endCall(
            when {
                _state.value.isLoopback -> CallStatus.LOCAL_TEST
                connected -> CallStatus.CONNECTED
                else -> CallStatus.MISSED
            }, "通話結束"
        )
    }

    /** 本機迴路測試：兩個 PeerConnection 在同一程序內交換 SDP/ICE，麥克風聲音會經 WebRTC 管線回放（建議戴耳機）。 */
    fun startLoopbackTest() = scope.launch {
        val s = settings.current()
        myId = s.identity.userId
        peerId = s.identity.counterpart.userId
        cleanup()
        _state.value = CallUiState(phase = CallPhase.CONNECTING_MEDIA, peerId = peerId, isLoopback = true, message = "本機迴路測試：建立兩端 PeerConnection…")
        callLogId = messages.startCall(myId, myId, CallStatus.LOCAL_TEST)
        runCatching {
            val f = ensureFactory()
            val config = PeerConnection.RTCConfiguration(emptyList()).apply { sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN }
            lateinit var a: PeerConnection
            lateinit var b: PeerConnection
            b = f.createPeerConnection(config, observer(onCandidate = { c -> a.addIceCandidate(c) }, track = false))!!
            a = createPeer(s, onCandidate = { c -> b.addIceCandidate(c) }, useIce = false)
            loopbackPeer = b
            val offer = a.createSdp(true)
            a.setLocal(offer)
            b.setRemote(offer)
            val answer = b.createSdp(false)
            b.setLocal(answer)
            a.setRemote(answer)
        }.onFailure { fail("本機迴路測試失敗：${it.message}") }
    }

    fun toggleMute() {
        val muted = !_state.value.muted
        audioTrack?.setEnabled(!muted)
        _state.update { it.copy(muted = muted) }
    }

    @Suppress("DEPRECATION")
    fun toggleSpeaker() {
        val on = !_state.value.speaker
        audioManager.isSpeakerphoneOn = on
        _state.update { it.copy(speaker = on) }
    }

    fun reset() {
        if (_state.value.phase in listOf(CallPhase.ENDED, CallPhase.FAILED, CallPhase.UNCONFIGURED)) _state.value = CallUiState(signalStatus = signaling.status.value)
    }

    // ---------------- internal ----------------

    private suspend fun handleSignal(msg: SignalMessage) {
        if (msg.to != null && msg.to != myId) return
        when (msg.type) {
            "offer" -> {
                if (_state.value.phase in listOf(CallPhase.CALLING, CallPhase.CONNECTED, CallPhase.CONNECTING_MEDIA)) {
                    signaling.send(SignalMessage("busy", myId, msg.from)); return
                }
                pendingOffer = msg.sdp
                peerId = msg.from ?: peerId
                pendingCandidates.clear()
                _state.value = CallUiState(phase = CallPhase.RINGING, peerId = peerId, isIncoming = true, signalStatus = signaling.status.value,
                    message = "帷幕另一端來電")
            }
            "answer" -> {
                timeoutJob?.cancel()
                val sdp = msg.sdp ?: return
                _state.update { it.copy(phase = CallPhase.CONNECTING_MEDIA, message = "對方已接聽，建立音訊通道…") }
                runCatching { pc?.setRemote(SessionDescription(SessionDescription.Type.ANSWER, sdp)); drainCandidates() }
                    .onFailure { fail("設定遠端描述失敗：${it.message}") }
            }
            "candidate" -> {
                val c = IceCandidate(msg.sdpMid ?: "", msg.sdpMLineIndex ?: 0, msg.candidate ?: return)
                val peer = pc
                if (peer?.remoteDescription == null) pendingCandidates += c else peer.addIceCandidate(c)
            }
            "hangup" -> endCall(if (_state.value.connectedAt != null) CallStatus.CONNECTED else CallStatus.MISSED, "對方已掛斷")
            "decline" -> endCall(CallStatus.DECLINED, "對方拒絕了通話")
            "busy" -> endCall(CallStatus.MISSED, "對方正在通話中")
            "peer-left" -> if (_state.value.phase in listOf(CallPhase.CONNECTED, CallPhase.CALLING, CallPhase.CONNECTING_MEDIA))
                endCall(if (_state.value.connectedAt != null) CallStatus.CONNECTED else CallStatus.MISSED, "對方已離線")
            "error" -> fail("訊號伺服器錯誤：${msg.reason}")
        }
    }

    private fun drainCandidates() {
        val peer = pc ?: return
        pendingCandidates.forEach { peer.addIceCandidate(it) }
        pendingCandidates.clear()
    }

    @Suppress("DEPRECATION")
    private fun createPeer(s: AppSettings, onCandidate: (IceCandidate) -> Unit, useIce: Boolean = true): PeerConnection {
        val f = ensureFactory()
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = _state.value.speaker
        val config = PeerConnection.RTCConfiguration(if (useIce) iceServers(s) else emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val peer = f.createPeerConnection(config, observer(onCandidate, track = true)) ?: error("無法建立 PeerConnection")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
        }
        val source = f.createAudioSource(constraints).also { audioSource = it }
        val track = f.createAudioTrack("veil-audio", source).also { audioTrack = it }
        track.setEnabled(!_state.value.muted)
        peer.addTrack(track, listOf("veil-stream"))
        pc = peer
        return peer
    }

    private fun observer(onCandidate: (IceCandidate) -> Unit, track: Boolean) = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) = onCandidate(candidate)
        override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {
            if (!track) return
            _state.update { it.copy(iceState = newState.name) }
            when (newState) {
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                    if (_state.value.connectedAt == null) {
                        _state.update { it.copy(phase = CallPhase.CONNECTED, connectedAt = System.currentTimeMillis(),
                            message = if (it.isLoopback) "本機迴路已連線：你應該能聽到自己的聲音" else "靈脈共鳴中") }
                    }
                }
                PeerConnection.IceConnectionState.FAILED -> scope.launch { fail("ICE 連線失敗（可能需要設定 TURN 伺服器）") }
                PeerConnection.IceConnectionState.DISCONNECTED -> _state.update { it.copy(message = "訊號不穩，嘗試重新連線…") }
                else -> Unit
            }
        }
        override fun onSignalingChange(newState: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(dataChannel: DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
        override fun onAddTrack(receiver: RtpReceiver, mediaStreams: Array<out MediaStream>) = Unit
    }

    private suspend fun endCall(status: CallStatus, reason: String) {
        timeoutJob?.cancel()
        logFinish(status)
        cleanup()
        _state.update { it.copy(phase = CallPhase.ENDED, message = reason) }
    }

    private suspend fun fail(reason: String) {
        logFinish(if (_state.value.isLoopback) CallStatus.LOCAL_TEST else CallStatus.FAILED)
        cleanup()
        _state.update { it.copy(phase = CallPhase.FAILED, message = reason) }
    }

    private suspend fun logFinish(status: CallStatus) {
        val id = callLogId ?: return
        callLogId = null
        messages.finishCall(id, status)
        val dur = _state.value.connectedAt?.let { (System.currentTimeMillis() - it) / 1000 } ?: 0
        if (!_state.value.isLoopback) {
            val text = when (status) {
                CallStatus.CONNECTED -> "靈脈語音通話 ${dur / 60}:${"%02d".format(dur % 60)}"
                CallStatus.MISSED -> "未接通的靈脈通話"
                CallStatus.DECLINED -> "已拒絕的通話"
                else -> "通話失敗"
            }
            messages.send(myId, peerId, MessageType.CALL, text, durationMs = dur * 1000)
        }
    }

    private suspend fun logCall(from: String, to: String, status: CallStatus) {
        val id = messages.startCall(from, to, status)
        messages.finishCall(id, status)
    }

    @Suppress("DEPRECATION")
    private fun cleanup() {
        runCatching { pc?.close() }
        runCatching { loopbackPeer?.close() }
        runCatching { audioTrack?.dispose() }
        runCatching { audioSource?.dispose() }
        pc = null; loopbackPeer = null; audioTrack = null; audioSource = null
        pendingOffer = null
        pendingCandidates.clear()
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false
    }

    // ---- coroutine wrappers over SdpObserver ----

    private suspend fun PeerConnection.createSdp(offer: Boolean): SessionDescription = suspendCancellableCoroutine { cont ->
        val obs = object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) = cont.resume(sdp)
            override fun onCreateFailure(error: String?) = cont.resumeWithException(IllegalStateException(error))
            override fun onSetSuccess() = Unit
            override fun onSetFailure(error: String?) = Unit
        }
        val c = MediaConstraints().apply { mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true")) }
        if (offer) createOffer(obs, c) else createAnswer(obs, c)
    }

    private suspend fun PeerConnection.setLocal(sdp: SessionDescription) = suspendCancellableCoroutine { cont ->
        setLocalDescription(setObserver(cont), sdp)
    }

    private suspend fun PeerConnection.setRemote(sdp: SessionDescription) = suspendCancellableCoroutine { cont ->
        setRemoteDescription(setObserver(cont), sdp)
    }

    private fun setObserver(cont: kotlinx.coroutines.CancellableContinuation<Unit>) = object : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetSuccess() = cont.resume(Unit)
        override fun onSetFailure(error: String?) = cont.resumeWithException(IllegalStateException(error))
    }
}
