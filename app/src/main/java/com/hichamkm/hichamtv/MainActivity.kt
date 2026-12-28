package com.hichamkm.hichamtv

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.hichamkm.hichamtv.ui.HichamApp
import com.hichamkm.hichamtv.ui.HichamTheme
import java.util.Locale

/** Applies the language chosen in Settings (empty means the phone language). */
fun Context.localized(): Context {
    val language = (applicationContext as? App)?.repository?.language.orEmpty()
    if (language.isEmpty()) return this
    val config = Configuration(resources.configuration)
    config.setLocale(Locale(language))
    return createConfigurationContext(config)
}

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            HichamTheme {
                HichamApp(model, onLanguage = { code ->
                    (application as App).repository.language = code
                    recreate()
                })
            }
        }
    }
}
