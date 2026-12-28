package com.hichamkm.hichamtv

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hichamkm.hichamtv.data.Channel
import com.hichamkm.hichamtv.data.SOURCES
import com.hichamkm.hichamtv.data.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repository = app.repository

    var channels by mutableStateOf<List<Channel>>(emptyList()); private set
    var loading by mutableStateOf(true); private set
    var favorites by mutableStateOf(repository.favorites()); private set
    var autoRefresh by mutableStateOf(repository.autoRefresh); private set
    var lastUpdate by mutableStateOf(0L); private set
    val busy = mutableStateMapOf<String, Boolean>()
    val errors = mutableStateMapOf<String, String>()

    init {
        viewModelScope.launch {
            reload() // show the cache immediately
            val missing = SOURCES.filter { repository.updatedAt(it) == 0L }
            if (missing.isNotEmpty()) refresh(missing) else loading = false
        }
    }

    private suspend fun reload() {
        channels = repository.channels()
        lastUpdate = repository.lastUpdate()
        Log.i("HICHAMTV", "loaded ${channels.size} channels")
    }

    fun refresh(sources: List<Source> = SOURCES) {
        val targets = sources.filter { busy[it.id] != true }
        if (targets.isEmpty()) return
        loading = true
        targets.forEach { busy[it.id] = true; errors.remove(it.id) }
        viewModelScope.launch {
            targets.map { source ->
                async {
                    val error = repository.download(source)
                    if (error != null) {
                        errors[source.id] = error
                        Log.w("HICHAMTV", "${source.url}: $error")
                    }
                    busy.remove(source.id)
                }
            }.awaitAll()
            reload()
            loading = busy.isNotEmpty()
        }
    }

    fun toggleFavorite(id: String) {
        favorites = if (id in favorites) favorites - id else favorites + id
        repository.saveFavorites(favorites)
    }

    fun changeAutoRefresh(enabled: Boolean) {
        app.setAutoRefresh(enabled)
        autoRefresh = enabled
    }

    fun updatedAt(source: Source) = repository.updatedAt(source)
}
