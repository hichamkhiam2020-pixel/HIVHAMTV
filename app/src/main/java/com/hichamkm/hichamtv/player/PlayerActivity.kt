package com.hichamkm.hichamtv.player

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.hichamkm.hichamtv.R
import com.hichamkm.hichamtv.localized
import com.hichamkm.hichamtv.ui.HichamTheme

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var urls = emptyArray<String>()
    private var agents = emptyArray<String>()
    private var referrers = emptyArray<String>()
    private var index = 0
    private var failed by mutableStateOf(false)
    private var buffering by mutableStateOf(true)
    private var controls by mutableStateOf(true)
    private var volume by mutableFloatStateOf(1f)
    private var zoom by mutableStateOf(false)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        urls = intent.getStringArrayExtra("urls") ?: emptyArray()
        agents = intent.getStringArrayExtra("agents") ?: emptyArray()
        referrers = intent.getStringArrayExtra("referrers") ?: emptyArray()
        if (urls.isEmpty()) { finish(); return }
        val name = intent.getStringExtra("name").orEmpty()

        setContent {
            HichamTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    var view by remember { mutableStateOf<PlayerView?>(null) }
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).also {
                                it.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v ->
                                    controls = v == View.VISIBLE
                                })
                                view = it
                            }
                        },
                        update = {
                            it.player = if (buffering || !failed) player else player
                            it.resizeMode = if (zoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (controls || failed) {
                        Row(Modifier.fillMaxWidth().background(Color(0x99000000)).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ finish() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
                            }
                            Text(name, Modifier.weight(1f), color = Color.White, maxLines = 1)
                            Text(stringResource(R.string.volume), color = Color.White)
                            Slider(volume, { volume = it; player?.volume = it }, Modifier.width(140.dp).padding(horizontal = 8.dp))
                            TextButton({ zoom = !zoom }) { Text(stringResource(R.string.zoom)) }
                        }
                    }
                    if (buffering && !failed) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    if (failed) Surface(Modifier.align(Alignment.Center).padding(32.dp), RoundedCornerShape(16.dp), Color(0xEE1A1A1F)) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.stream_error), color = Color.White, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button({ index = 0; start(); view?.player = player }) { Text(stringResource(R.string.retry)) }
                                OutlinedButton({ finish() }) { Text(stringResource(R.string.back)) }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Plays the current address; on failure tries the channel's other addresses. */
    private fun start(asHls: Boolean = false) {
        player?.release()
        failed = false
        buffering = true
        val url = urls[index]
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(agents.getOrNull(index).orEmpty().ifEmpty { "HICHAMTV/1.0" })
            .setAllowCrossProtocolRedirects(true)
        referrers.getOrNull(index)?.takeIf { it.isNotEmpty() }?.let {
            http.setDefaultRequestProperties(mapOf("Referer" to it))
        }
        val item = MediaItem.Builder().setUri(url)
        if (asHls || url.contains(".m3u", true)) item.setMimeType(MimeTypes.APPLICATION_M3U8)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(http))
            .build().apply {
                volume = this@PlayerActivity.volume
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) { buffering = state == Player.STATE_BUFFERING }
                    override fun onPlayerError(error: PlaybackException) {
                        when {
                            error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> { seekToDefaultPosition(); prepare() }
                            !asHls && error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> retry(true)
                            index < urls.lastIndex -> { index++; retry(false) }
                            else -> { failed = true; buffering = false }
                        }
                    }
                })
                setMediaItem(item.build())
                playWhenReady = true
                prepare()
            }
    }

    private fun retry(asHls: Boolean) = window.decorView.post {
        if (!isDestroyed && player != null) start(asHls)
    }.let { }

    override fun onStart() {
        super.onStart()
        if (urls.isNotEmpty()) start()
    }

    override fun onStop() {
        player?.release()
        player = null
        super.onStop()
    }
}
