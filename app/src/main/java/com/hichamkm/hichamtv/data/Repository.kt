package com.hichamkm.hichamtv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Downloads playlists into a local cache; a failed source keeps its previous copy. */
class Repository(context: Context) {
    private val dir = File(context.filesDir, "playlists").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("hichamtv", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()
    private val downloads = Semaphore(3)

    private fun file(source: Source) = File(dir, SOURCES.indexOf(source).toString() + ".m3u")

    fun updatedAt(source: Source): Long = file(source).let { if (it.exists()) it.lastModified() else 0L }
    fun lastUpdate(): Long = SOURCES.maxOf { updatedAt(it) }

    /** Returns null on success, otherwise a short error description. */
    suspend fun download(source: Source): String? = downloads.withPermit {
        withContext(Dispatchers.IO) {
            val temp = File(dir, file(source).name + ".tmp")
            try {
                client.newCall(Request.Builder().url(source.url).build()).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    temp.outputStream().use { response.body!!.byteStream().copyTo(it) }
                }
                if (temp.bufferedReader().use { it.readLine() }?.contains("#EXTM3U") != true) {
                    throw IOException("Not an M3U file")
                }
                if (!temp.renameTo(file(source))) throw IOException("Cannot save")
                null
            } catch (e: IOException) {
                e.message ?: "Network error"
            } finally {
                temp.delete()
            }
        }
    }

    private val parsing = Mutex()

    suspend fun channels(): List<Channel> = parsing.withLock {
        withContext(Dispatchers.Default) {
            M3u.merge(SOURCES.filter { file(it).exists() }.map { source ->
                file(source).useLines { M3u.parse(it, source.country) }
            })
        }
    }

    fun favorites(): Set<String> = prefs.getStringSet("favorites", emptySet())!!.toSet()
    fun saveFavorites(ids: Set<String>) = prefs.edit().putStringSet("favorites", ids).apply()

    var autoRefresh: Boolean
        get() = prefs.getBoolean("auto", false)
        set(value) = prefs.edit().putBoolean("auto", value).apply()
    var language: String
        get() = prefs.getString("language", "")!!
        set(value) { prefs.edit().putString("language", value).commit() }
}
