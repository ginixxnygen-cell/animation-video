package com.example.mediaengine

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.core.RenderSnapshot
import com.example.core.ExportAspectRatio
import com.example.core.ImageFitMode
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared real-time ExoPlayer video surface executing AnimationRendererGlEffect —
 * the exact same shader pipeline executed by Transformer during MP4 export.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewSurface(
    videoUri: String,
    snapshotRef: AtomicReference<RenderSnapshot>,
    playbackSpeed: Float = 1f,
    volume: Float = 1f,
    muted: Boolean = false,
    seekRequestMs: Long? = null,
    isPlayingRequested: Boolean = false,
    onPositionChanged: (Long) -> Unit = {},
    onIsPlayingChanged: (Boolean) -> Unit = {},
    onSeekConsumed: () -> Unit = {},
    sourceWidth: Int = 1280,
    sourceHeight: Int = 720,
    outputAspectRatio: ExportAspectRatio = ExportAspectRatio.ORIGINAL,
    imageFitMode: ImageFitMode = ImageFitMode.FIT,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val player = remember(videoUri, snapshotRef, sourceWidth, sourceHeight, outputAspectRatio, imageFitMode) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            setVideoEffects(
                listOf(
                    AnimationRendererGlEffect(snapshotRef),
                    createPreviewPresentation(sourceWidth, sourceHeight, outputAspectRatio, imageFitMode),
                ),
            )
            if (videoUri.isNotBlank()) {
                setMediaItem(MediaItem.fromUri(videoUri))
                prepare()
            }
        }
    }

    LaunchedEffect(playbackSpeed) {
        player.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.25f, 3f))
    }

    LaunchedEffect(volume, muted) {
        player.volume = if (muted) 0f else volume.coerceIn(0f, 1f)
    }

    LaunchedEffect(isPlayingRequested) {
        if (isPlayingRequested && !player.isPlaying) {
            player.play()
        } else if (!isPlayingRequested && player.isPlaying) {
            player.pause()
        }
    }

    LaunchedEffect(seekRequestMs) {
        if (seekRequestMs != null) {
            player.seekTo(seekRequestMs.coerceAtLeast(0L))
            onSeekConsumed()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            onPositionChanged(player.currentPosition.coerceAtLeast(0L))
            delay(80L)
        }
    }

    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onIsPlayingChanged(isPlaying)
            }
        }
        player.addListener(listener)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
