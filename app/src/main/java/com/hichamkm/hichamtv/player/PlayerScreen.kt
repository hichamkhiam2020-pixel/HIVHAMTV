@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.hichamkm.hichamtv.player

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.hichamkm.hichamtv.MainActivity
import com.hichamkm.hichamtv.R
import com.hichamkm.hichamtv.data.Repository
import com.hichamkm.hichamtv.ui.PlayItem
import com.hichamkm.hichamtv.ui.PlayRequest
import com.hichamkm.hichamtv.ui.tvFocus

private fun ExoPlayer.start(context: android.content.Context, item: PlayItem, forceHls: Boolean) {
    val http = DefaultHttpDataSource.Factory()
        .setUserAgent(item.userAgent ?: Repository.USER_AGENT)
        .setAllowCrossProtocolRedirects(true)
    item.referrer?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }
    val media = MediaItem.Builder().setUri(item.url)
    if (forceHls) media.setMimeType(MimeTypes.APPLICATION_M3U8)
    setMediaSource(DefaultMediaSourceFactory(context).setDataSourceFactory(http).createMediaSource(media.build()))
    prepare()
    play()
}

@Composable
fun PlayerScreen(request: PlayRequest, onIndexChange: (Int) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = context as MainActivity
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val item = request.items.getOrNull(request.index) ?: return

    val exo = remember { ExoPlayer.Builder(context).build() }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var triedHls by remember { mutableStateOf(false) }
    val currentItem by rememberUpdatedState(item)
    val currentRequest by rememberUpdatedState(request)

    fun zap(step: Int) {
        val size = currentRequest.items.size
        if (size > 1) onIndexChange((currentRequest.index + step + size) % size)
    }

    BackHandler(onBack = onClose)

    LaunchedEffect(item.url, attempt) {
        failed = false
        triedHls = false
        exo.start(context, item, forceHls = false)
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                when {
                    // HLS links without an .m3u8 extension are not detected automatically.
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && !triedHls -> {
                        triedHls = true
                        exo.start(context, currentItem, forceHls = true)
                    }
                    error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                        exo.seekToDefaultPosition()
                        exo.prepare()
                    }
                    else -> failed = true
                }
            }
        }
        exo.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) exo.pause()
        }
        lifecycle.addObserver(observer)

        val window = activity.window
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            activity.keyHandler = null
            lifecycle.removeObserver(observer)
            exo.removeListener(listener)
            exo.release()
            insets.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(playerView) {
        activity.keyHandler = handler@{ event ->
            val view = playerView ?: return@handler false
            val down = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
            val hidden = !view.isControllerFullyVisible
            when (event.keyCode) {
                KeyEvent.KEYCODE_BACK -> false
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    if (down) zap(1)
                    true
                }
                KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    if (down) zap(-1)
                    true
                }
                // While the retry button is shown, the remote must be able to reach it.
                else -> if (failed) false else when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> if (hidden) { if (down) zap(1); true } else view.dispatchKeyEvent(event)
                KeyEvent.KEYCODE_DPAD_DOWN -> if (hidden) { if (down) zap(-1); true } else view.dispatchKeyEvent(event)
                else -> view.dispatchKeyEvent(event)
                }
            }
        }
        onDispose { activity.keyHandler = null }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                (LayoutInflater.from(viewContext).inflate(R.layout.player_view, null) as PlayerView).apply {
                    player = exo
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { controlsVisible = it == View.VISIBLE },
                    )
                    playerView = this
                }
            },
            onRelease = { it.player = null },
        )
        if (controlsVisible || failed) {
            Row(
                modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(item.title, Modifier.weight(1f), color = Color.White, maxLines = 1)
                TextButton(onClick = { zap(-1) }, modifier = Modifier.tvFocus()) {
                    Text(stringResource(R.string.previous))
                }
                TextButton(onClick = { zap(1) }, modifier = Modifier.tvFocus()) { Text(stringResource(R.string.next)) }
                TextButton(onClick = onClose, modifier = Modifier.tvFocus()) { Text(stringResource(R.string.close)) }
            }
        }
        if (failed) {
            TextButton(onClick = { attempt++ }, modifier = Modifier.align(Alignment.Center).tvFocus()) {
                Text(stringResource(R.string.playback_error), color = Color.White)
            }
        }
    }
}
