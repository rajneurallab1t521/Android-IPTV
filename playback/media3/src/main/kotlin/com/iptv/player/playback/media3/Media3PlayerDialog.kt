package com.iptv.player.playback.media3

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.iptv.player.core.common.UrlValidator
import com.iptv.player.core.designsystem.theme.OttSpacing
import kotlin.math.roundToInt
import okhttp3.OkHttpClient

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(UnstableApi::class)
fun createIptvExoPlayer(
    context: Context,
    httpClient: OkHttpClient,
    seekIncrementSeconds: Int = 10,
): ExoPlayer {
    val httpFactory = OkHttpDataSource.Factory(httpClient)
    val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
    val mediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(dataSourceFactory)
    val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    val incrementMs = seekIncrementSeconds.coerceIn(5, 120) * 1000L

    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSourceFactory)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .setSeekBackIncrementMs(incrementMs)
        .setSeekForwardIncrementMs(incrementMs)
        .build()
}

@OptIn(UnstableApi::class)
@Composable
fun Media3PlayerDialog(
    title: String,
    streamUrl: String,
    httpClient: OkHttpClient,
    allowLocalFile: Boolean = false,
    seekIncrementSeconds: Int = 10,
    initialPositionMs: Long = 0L,
    onSaveProgress: ((positionMs: Long, durationMs: Long) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var retryCount by remember { mutableIntStateOf(0) }
    var playbackState by remember { mutableStateOf<PlaybackUiState>(PlaybackUiState.Buffering) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_ZOOM) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var accumulatedSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var currentBrightness by remember { mutableFloatStateOf(0.5f) }

    DisposableEffect(activity) {
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val prevCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && window != null) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            0
        }
        val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (prevBrightness > 0f) {
            currentBrightness = prevBrightness
        }

        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                window.attributes = window.attributes.apply {
                    screenBrightness = prevBrightness
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode = prevCutoutMode
                    }
                }
            }
            activity?.requestedOrientation = prevOrientation
        }
    }

    val player = remember(streamUrl, retryCount, seekIncrementSeconds) {
        createIptvExoPlayer(context, httpClient, seekIncrementSeconds)
    }

    DisposableEffect(player, streamUrl, retryCount) {
        val isAllowedUrl = UrlValidator.isSafeNetworkUrl(streamUrl) ||
            (allowLocalFile && (streamUrl.startsWith("file://") || streamUrl.startsWith("content://")))
        if (!isAllowedUrl) {
            playbackState = PlaybackUiState.Failed("Unsupported or unsafe stream URL.")
            onDispose { player.release() }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    playbackState = when (state) {
                        Player.STATE_IDLE -> PlaybackUiState.Idle
                        Player.STATE_BUFFERING -> PlaybackUiState.Buffering
                        Player.STATE_READY -> if (player.playWhenReady) PlaybackUiState.Playing else PlaybackUiState.Paused
                        Player.STATE_ENDED -> PlaybackUiState.Ended
                        else -> playbackState
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (player.playbackState == Player.STATE_READY) {
                        playbackState = if (isPlaying) PlaybackUiState.Playing else PlaybackUiState.Paused
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    playbackState = PlaybackUiState.Failed(PlaybackErrorClassifier.classify(error.errorCode))
                }
            }
            player.addListener(listener)
            player.setMediaItem(MediaItem.fromUri(streamUrl))
            if (initialPositionMs > 0L) {
                player.seekTo(initialPositionMs)
            }
            player.prepare()
            player.playWhenReady = true

            onDispose {
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.coerceAtLeast(0L)
                if (onSaveProgress != null && dur > 0L) {
                    onSaveProgress(pos, dur)
                }
                player.removeListener(listener)
                player.release()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { containerSize = it }
                .pointerInput(seekIncrementSeconds, containerSize) {
                    var dragStartX = 0f
                    var totalDx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragStartX = offset.x
                            totalDx = 0f
                            accumulatedSeekDeltaMs = 0L
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            totalDx += dragAmount
                            val width = containerSize.width.coerceAtLeast(1).toFloat()
                            val steps = (totalDx / (width * 0.12f)).toInt()
                            val deltaMs = steps * seekIncrementSeconds * 1000L
                            accumulatedSeekDeltaMs = deltaMs
                            val sign = if (deltaMs >= 0) "+" else ""
                            gestureHudText = "Seek $sign${deltaMs / 1000L}s"
                        },
                        onDragEnd = {
                            if (accumulatedSeekDeltaMs != 0L && player.isCurrentMediaItemSeekable) {
                                val target = (player.currentPosition + accumulatedSeekDeltaMs)
                                    .coerceIn(0L, player.duration.coerceAtLeast(0L))
                                player.seekTo(target)
                            }
                            accumulatedSeekDeltaMs = 0L
                            gestureHudText = null
                        },
                        onDragCancel = {
                            accumulatedSeekDeltaMs = 0L
                            gestureHudText = null
                        },
                    )
                }
                .pointerInput(containerSize) {
                    var startX = 0f
                    var startVolume = 0
                    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    var verticalAcc = 0f
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            startX = offset.x
                            verticalAcc = 0f
                            startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        },
                        onVerticalDrag = { _, dragAmount ->
                            verticalAcc -= dragAmount
                            val height = containerSize.height.coerceAtLeast(1).toFloat()
                            val fractionDelta = verticalAcc / (height * 0.6f)
                            val width = containerSize.width.coerceAtLeast(1).toFloat()

                            if (startX < width * 0.4f) {
                                val nextBrightness = (currentBrightness + fractionDelta * 0.1f).coerceIn(0.05f, 1.0f)
                                currentBrightness = nextBrightness
                                activity?.window?.let { w ->
                                    w.attributes = w.attributes.apply { screenBrightness = nextBrightness }
                                }
                                gestureHudText = "Brightness ${(nextBrightness * 100).roundToInt()}%"
                            } else if (startX > width * 0.6f) {
                                val targetVol = (startVolume + (fractionDelta * maxVolume).roundToInt())
                                    .coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                val pct = ((targetVol.toFloat() / maxVolume.toFloat()) * 100f).roundToInt()
                                gestureHudText = "Volume $pct%"
                            }
                        },
                        onDragEnd = { gestureHudText = null },
                        onDragCancel = { gestureHudText = null },
                    )
                },
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        useController = true
                        this.resizeMode = resizeMode
                        this.player = player
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = resizeMode
                },
                modifier = Modifier.fillMaxSize(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = OttSpacing.sm, vertical = OttSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Close player",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        resizeMode = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AspectRatio,
                        contentDescription = "Toggle aspect ratio",
                        tint = Color.White,
                    )
                }
            }

            gestureHudText?.let { hud ->
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                        .padding(horizontal = OttSpacing.lg, vertical = OttSpacing.md),
                ) {
                    Text(
                        text = hud,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }

            when (val st = playbackState) {
                is PlaybackUiState.Buffering -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                is PlaybackUiState.Failed -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                            .padding(OttSpacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(OttSpacing.md),
                    ) {
                        Text(
                            text = st.message,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (retryCount < 3) {
                            Button(onClick = { retryCount++ }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
