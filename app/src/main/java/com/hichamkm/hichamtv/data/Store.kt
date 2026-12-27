package com.hichamkm.hichamtv.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts small strings with an AES-256-GCM key that never leaves the Android Keystore. */
private class Crypto {
    private val alias = "hichamtv_accounts"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(data, Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String {
        val data = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        return String(cipher.doFinal(data, 12, data.size - 12), Charsets.UTF_8)
    }
}

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("hichamtv", Context.MODE_PRIVATE)
    private val crypto = Crypto()

    fun accounts(): List<Account> {
        val encrypted = prefs.getString("accounts", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(crypto.decrypt(encrypted))
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                Account(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    type = SourceType.valueOf(o.getString("type")),
                    url = o.getString("url"),
                    username = o.optString("username"),
                    password = o.optString("password"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveAccounts(accounts: List<Account>) {
        val array = JSONArray()
        accounts.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("type", it.type.name)
                    .put("url", it.url)
                    .put("username", it.username)
                    .put("password", it.password),
            )
        }
        prefs.edit().putString("accounts", crypto.encrypt(array.toString())).apply()
    }

    var activeId: String?
        get() = prefs.getString("active", null)
        set(value) = prefs.edit().putString("active", value).apply()

    var hlsStreams: Boolean
        get() = prefs.getBoolean("hls", true)
        set(value) = prefs.edit().putBoolean("hls", value).apply()

    /** Favorites are stored as hashes because stream URLs can contain credentials. */
    fun favoriteKey(channelId: String): String =
        MessageDigest.getInstance("SHA-256").digest(channelId.toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun favorites(accountId: String): Set<String> =
        prefs.getStringSet("fav_$accountId", emptySet()).orEmpty().toSet()

    fun saveFavorites(accountId: String, keys: Set<String>) =
        prefs.edit().putStringSet("fav_$accountId", keys).apply()

    fun removeFavorites(accountId: String) = prefs.edit().remove("fav_$accountId").apply()
}
