package com.springrain.wintergreen.presentation.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import com.springrain.wintergreen.domain.model.MediaType

/** 統一媒體顯示：真實圖片（Coil）、影片縮圖（Coil 影格解碼）或程序化插畫。 */
@Composable
fun MediaView(uri: String?, type: MediaType, illustrationKey: String?, modifier: Modifier = Modifier, animated: Boolean = false, showPlayBadge: Boolean = true) {
    when {
        uri != null && type == MediaType.IMAGE ->
            AsyncImage(uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
        uri != null && type == MediaType.VIDEO -> Box(modifier) {
            val ctx = LocalContext.current
            AsyncImage(
                ImageRequest.Builder(ctx).data(uri).decoderFactory { result, options, _ -> VideoFrameDecoder(result.source, options) }.build(),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
            if (showPlayBadge) Icon(Icons.Default.PlayArrow, null, tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(44.dp).clip(CircleShape).background(Color(0x66000000)).padding(8.dp))
        }
        else -> IllustrationArt(illustrationKey, modifier, animated)
    }
}

/** Media3 ExoPlayer 影片播放器（Reels 與聊天影片）。 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(uri: String, playing: Boolean, muted: Boolean, modifier: Modifier = Modifier, loop: Boolean = true, fill: Boolean = true) {
    val ctx = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(ExoMediaItem.fromUri(Uri.parse(uri)))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            prepare()
        }
    }
    LaunchedEffect(playing) { player.playWhenReady = playing }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    DisposableEffect(uri) { onDispose { player.release() } }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = false
                resizeMode = if (fill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = modifier
    )
}
