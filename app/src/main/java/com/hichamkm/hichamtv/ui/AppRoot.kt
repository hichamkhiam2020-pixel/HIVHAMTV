package com.hichamkm.hichamtv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hichamkm.hichamtv.player.PlayerScreen

@Composable
fun AppRoot(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val visible by viewModel.visible.collectAsStateWithLifecycle()

    Surface(Modifier.fillMaxSize()) {
        val playing = state.playing
        if (playing != null) {
            PlayerScreen(playing, viewModel::setPlayingIndex, viewModel::closePlayer)
        } else {
            BackHandler(enabled = state.screen != Screen.HOME && state.activeId != null) {
                if (state.screen == Screen.EPISODES) viewModel.cancelLoading()
                viewModel.go(Screen.HOME)
            }
            // About must also be closable before any account exists.
            BackHandler(enabled = state.screen == Screen.ABOUT && state.activeId == null) {
                viewModel.go(Screen.ACCOUNTS)
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                when (state.screen) {
                    Screen.HOME -> HomeScreen(state, visible, viewModel)
                    Screen.ACCOUNTS -> AccountsScreen(state, viewModel)
                    Screen.SETTINGS -> SettingsScreen(state, viewModel)
                    Screen.ABOUT -> AboutScreen {
                        viewModel.go(if (state.activeId != null) Screen.HOME else Screen.ACCOUNTS)
                    }
                    Screen.EPISODES -> EpisodesScreen(state, viewModel)
                }
            }
        }
    }
}
