package com.hichamkm.hichamtv.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hichamkm.hichamtv.R
import com.hichamkm.hichamtv.core.Channel
import com.hichamkm.hichamtv.core.ContentKind
import com.hichamkm.hichamtv.core.Filter
import com.hichamkm.hichamtv.core.applyFilter
import com.hichamkm.hichamtv.data.Account
import com.hichamkm.hichamtv.data.AccountInfo
import com.hichamkm.hichamtv.data.AuthException
import com.hichamkm.hichamtv.data.Episode
import com.hichamkm.hichamtv.data.HttpException
import com.hichamkm.hichamtv.data.Repository
import com.hichamkm.hichamtv.data.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

enum class Screen { HOME, ACCOUNTS, SETTINGS, ABOUT, EPISODES }

data class ErrorMessage(@StringRes val text: Int, val code: Int? = null)

data class PlayItem(val title: String, val url: String, val userAgent: String? = null, val referrer: String? = null)

data class PlayRequest(val items: List<PlayItem>, val index: Int)

data class UiState(
    val screen: Screen = Screen.HOME,
    val accounts: List<Account> = emptyList(),
    val activeId: String? = null,
    val channels: List<Channel> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val filter: Filter = Filter(),
    val loading: Boolean = false,
    val error: ErrorMessage? = null,
    val info: AccountInfo? = null,
    val hlsStreams: Boolean = true,
    val seriesTitle: String = "",
    val episodes: List<Episode> = emptyList(),
    val playing: PlayRequest? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = Store(application)
    private val repository = Repository()
    private var job: Job? = null

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    /** Filtering runs off the main thread so that large playlists stay smooth. */
    val visible = _state
        .map { Triple(it.channels, it.filter, it.favorites) }
        .distinctUntilChanged()
        .map { (channels, filter, favorites) ->
            channels.applyFilter(filter) { store.favoriteKey(it.id) in favorites }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        val accounts = store.accounts()
        val active = accounts.firstOrNull { it.id == store.activeId } ?: accounts.firstOrNull()
        _state.value = UiState(
            screen = if (active == null) Screen.ACCOUNTS else Screen.HOME,
            accounts = accounts,
            activeId = active?.id,
            favorites = active?.let { store.favorites(it.id) }.orEmpty(),
            hlsStreams = store.hlsStreams,
        )
        active?.let { open(it) }
    }

    private fun activeAccount() = _state.value.let { s -> s.accounts.firstOrNull { it.id == s.activeId } }

    fun go(screen: Screen) = _state.update { it.copy(screen = screen, error = null) }

    fun setFilter(filter: Filter) = _state.update { it.copy(filter = filter) }

    /** Loads a source. A new source is saved only after it has loaded successfully. */
    fun open(account: Account) {
        job?.cancel()
        // The current list stays in place until the new source has loaded.
        _state.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            try {
                val result = repository.load(account, _state.value.hlsStreams)
                if (result.channels.isEmpty()) {
                    _state.update { it.copy(loading = false, error = ErrorMessage(R.string.error_empty)) }
                    return@launch
                }
                val old = _state.value.accounts
                val accounts = if (old.any { it.id == account.id }) old else old + account
                store.saveAccounts(accounts)
                store.activeId = account.id
                _state.update {
                    it.copy(
                        screen = if (it.screen == Screen.ACCOUNTS) Screen.HOME else it.screen,
                        accounts = accounts,
                        activeId = account.id,
                        channels = result.channels,
                        info = result.info,
                        favorites = store.favorites(account.id),
                        filter = if (it.activeId == account.id) it.filter else Filter(),
                        loading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = describe(e)) }
            }
        }
    }

    // Exception messages are never shown: they can contain URLs with passwords.
    private fun describe(e: Exception) = when (e) {
        is AuthException -> ErrorMessage(R.string.error_auth)
        is HttpException -> ErrorMessage(R.string.error_http, e.code)
        is IOException -> ErrorMessage(R.string.error_network)
        else -> ErrorMessage(R.string.error_format)
    }

    fun refresh() {
        activeAccount()?.let { open(it) }
    }

    fun cancelLoading() {
        job?.cancel()
        _state.update { it.copy(loading = false) }
    }

    fun delete(account: Account) {
        cancelLoading()
        val accounts = _state.value.accounts - account
        store.saveAccounts(accounts)
        store.removeFavorites(account.id)
        if (_state.value.activeId == account.id) {
            store.activeId = null
            _state.update {
                it.copy(accounts = accounts, activeId = null, channels = emptyList(), info = null, favorites = emptySet())
            }
        } else {
            _state.update { it.copy(accounts = accounts) }
        }
    }

    fun setHls(value: Boolean) {
        store.hlsStreams = value
        _state.update { it.copy(hlsStreams = value) }
        if (activeAccount() != null) refresh()
    }

    fun isFavorite(channel: Channel, favorites: Set<String>) = store.favoriteKey(channel.id) in favorites

    fun toggleFavorite(channel: Channel) {
        val accountId = _state.value.activeId ?: return
        val key = store.favoriteKey(channel.id)
        val favorites = _state.value.favorites.let { if (key in it) it - key else it + key }
        store.saveFavorites(accountId, favorites)
        _state.update { it.copy(favorites = favorites) }
    }

    fun select(channel: Channel, list: List<Channel>) {
        if (channel.kind == ContentKind.SERIES && channel.url.isEmpty()) {
            openSeries(channel)
            return
        }
        val playable = list.filter { it.url.isNotEmpty() }
        val items = playable.map { PlayItem(it.name, it.url, it.userAgent, it.referrer) }
        val index = playable.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
        _state.update { it.copy(playing = PlayRequest(items, index)) }
    }

    private fun openSeries(channel: Channel) {
        val account = activeAccount() ?: return
        job?.cancel()
        _state.update {
            it.copy(screen = Screen.EPISODES, seriesTitle = channel.name, episodes = emptyList(), loading = true, error = null)
        }
        job = viewModelScope.launch {
            try {
                val episodes = repository.episodes(account, channel.id)
                _state.update {
                    it.copy(
                        episodes = episodes,
                        loading = false,
                        error = if (episodes.isEmpty()) ErrorMessage(R.string.error_empty) else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = describe(e)) }
            }
        }
    }

    fun playEpisode(index: Int) = _state.update { s ->
        s.copy(playing = PlayRequest(s.episodes.map { PlayItem(it.title, it.url) }, index))
    }

    fun setPlayingIndex(index: Int) = _state.update { s ->
        s.copy(playing = s.playing?.copy(index = index))
    }

    fun closePlayer() = _state.update { it.copy(playing = null) }
}
