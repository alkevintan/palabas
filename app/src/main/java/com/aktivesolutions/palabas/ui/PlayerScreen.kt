package com.aktivesolutions.palabas.ui

import android.content.Context
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aktivesolutions.palabas.Showing
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
private fun buildPlayer(context: Context, http: OkHttpClient): ExoPlayer =
    ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(http)))
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
                .setTargetBufferBytes(80 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build(),
        )
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            /* handleAudioFocus = */ true,
        )
        .build()

/** Longer holds move faster: a two-hour film is a long way at ten seconds a press. */
private fun seekStep(repeat: Int) = when {
    repeat < 8 -> 10_000L
    repeat < 24 -> 30_000L
    else -> 120_000L
}

private fun explain(e: PlaybackException) = when (e.errorCode) {
    in 2000..2999 -> "The connection to Google Drive dropped."
    in 3000..3999 -> "This file's format can't be played here."
    in 4000..4999 -> "This TV can't play this video's format."
    else -> "Something went wrong (${e.errorCodeName})."
}

private fun unsupported(tracks: Tracks, type: Int) = tracks.containsType(type) && !tracks.isTypeSupported(type)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(http: OkHttpClient, showing: Showing, next: Showing?, onDone: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val done by rememberUpdatedState(onDone)
    val upNext by rememberUpdatedState(next)
    val player = remember { buildPlayer(context, http) }
    val focus = remember { FocusRequester() }

    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seekTarget by remember { mutableStateOf<Long?>(null) }
    var playing by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var warning by remember { mutableStateOf<String?>(null) }
    var hudTick by remember { mutableIntStateOf(0) }
    var hudVisible by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (player.duration != C.TIME_UNSET && player.duration > 0) duration = player.duration
                if (playbackState == Player.STATE_ENDED) done()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onTracksChanged(tracks: Tracks) {
                warning = when {
                    unsupported(tracks, C.TRACK_TYPE_VIDEO) -> "This TV can't show this video's picture format."
                    unsupported(tracks, C.TRACK_TYPE_AUDIO) -> "This TV can't play this video's sound format."
                    else -> null
                }
            }

            override fun onPlayerError(e: PlaybackException) {
                error = explain(e)
            }
        }
        player.addListener(listener)
        player.setMediaItem(MediaItem.fromUri(showing.video.url))
        player.prepare()
        player.playWhenReady = true

        // Home button or screensaver: stop downloading, and come back paused at the same place.
        var stopped = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                player.playWhenReady = false
                player.stop()
                stopped = true
            } else if (event == Lifecycle.Event.ON_START && stopped) {
                stopped = false
                if (error == null) player.prepare()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focus.requestFocus() }
        while (true) {
            position = player.currentPosition
            delay(500)
        }
    }

    // Also shown when the queue changes, so the person who added a video sees it land.
    LaunchedEffect(hudTick, next?.id) {
        hudVisible = true
        delay(4_000)
        hudVisible = false
    }

    fun retry() {
        error = null
        player.prepare()
        player.play()
    }

    fun onKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val pressed = down && event.repeatCount == 0
        val direction = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> -1
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> 1
            else -> 0
        }
        when {
            // The target moves while the key is held; the download restarts once, on release.
            direction != 0 -> if (down) {
                val to = (seekTarget ?: player.currentPosition) + direction * seekStep(event.repeatCount)
                seekTarget = to.coerceIn(0L, if (duration > 0) duration else Long.MAX_VALUE)
            } else {
                seekTarget?.let { player.seekTo(it); position = it }
                seekTarget = null
            }
            event.keyCode in listOf(
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            ) -> if (pressed) {
                if (error != null) retry() else if (player.playWhenReady) player.pause() else player.play()
            }
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY -> if (pressed) { if (error != null) retry() else player.play() }
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE -> if (pressed) player.pause()
            event.keyCode == KeyEvent.KEYCODE_MEDIA_NEXT -> if (pressed && upNext != null) done()
            event.keyCode == KeyEvent.KEYCODE_DPAD_UP || event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> Unit
            else -> return false
        }
        hudTick++
        return true
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { onKey(it.nativeKeyEvent) },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    useController = false
                    isFocusable = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    this.player = player
                }
            },
            // A paused picture lets the TV's screensaver run.
            update = { it.keepScreenOn = (playing || buffering) && error == null },
        )

        error?.let {
            Column(Modifier.align(Alignment.Center).background(Curtain).padding(32.dp)) {
                Text(it, style = MaterialTheme.typography.titleLarge)
                Text("Press OK to try again, or Back to leave.", style = MaterialTheme.typography.bodyLarge, color = Soft)
            }
        }
        if ((hudVisible || !playing || warning != null) && error == null) {
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000))))
                    .padding(start = Gutter, end = Gutter, top = 48.dp, bottom = 27.dp),
            ) {
                warning?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Bulb, modifier = Modifier.padding(bottom = 8.dp)) }
                val shown = seekTarget ?: position
                Text(showing.video.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val status = when {
                    buffering -> ", loading"
                    playing -> ""
                    else -> ", paused"
                }
                Text(
                    "${clock(shown)} of ${if (duration > 0) clock(duration) else "--:--"}$status",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp),
                )
                Box(Modifier.fillMaxWidth().height(6.dp).background(Color(0x66FFF6E0))) {
                    val fraction = if (duration > 0) (shown.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Bulb))
                }
                next?.let {
                    Text(
                        "Up next: ${it.video.title}", style = MaterialTheme.typography.bodyMedium, color = Soft,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
