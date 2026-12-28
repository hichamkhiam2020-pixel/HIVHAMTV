package com.hichamkm.hichamtv.ui

import android.content.Intent
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.hichamkm.hichamtv.BuildConfig
import com.hichamkm.hichamtv.MainViewModel
import com.hichamkm.hichamtv.R
import com.hichamkm.hichamtv.data.Category
import com.hichamkm.hichamtv.data.Channel
import com.hichamkm.hichamtv.data.SOURCES
import com.hichamkm.hichamtv.player.PlayerActivity
import java.util.Locale

private enum class Page(val title: Int) {
    HOME(R.string.home), LIVE(R.string.live), COUNTRIES(R.string.countries),
    CATEGORIES(R.string.categories), FAVORITES(R.string.favorites),
    SEARCH(R.string.search), SETTINGS(R.string.settings), ABOUT(R.string.about)
}

private val tabs = listOf(
    Page.HOME to Icons.Filled.Home, Page.LIVE to Icons.Filled.PlayArrow,
    Page.COUNTRIES to Icons.Filled.LocationOn, Page.CATEGORIES to Icons.AutoMirrored.Filled.List,
    Page.FAVORITES to Icons.Filled.Favorite
)

private fun label(category: Category) = when (category) {
    Category.SPORTS -> R.string.sports
    Category.MOVIES -> R.string.movies
    Category.NEWS -> R.string.news
    Category.KIDS -> R.string.kids
    Category.DOCUMENTARY -> R.string.documentary
    Category.MUSIC -> R.string.music
    Category.ENTERTAINMENT -> R.string.entertainment
}

@Composable
private fun countryName(code: String): String {
    val locale = LocalContext.current.resources.configuration.locales[0]
    return Locale("", code).getDisplayCountry(locale)
}

private fun flag(code: String) = code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HichamApp(model: MainViewModel, onLanguage: (String) -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    var country by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    fun go(target: Page) { page = target; country = null; category = null }

    val inGroup = country != null || category != null
    BackHandler(inGroup || page != Page.HOME) {
        if (inGroup) { country = null; category = null } else go(Page.HOME)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        country?.let { countryName(it) } ?: category?.let { stringResource(label(it)) }
                            ?: if (page == Page.HOME) "HICHAMTV" else stringResource(page.title),
                        fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (inGroup || page != Page.HOME) IconButton({ if (inGroup) { country = null; category = null } else go(Page.HOME) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton({ go(Page.SEARCH) }) { Icon(Icons.Filled.Search, stringResource(R.string.search)) }
                    IconButton({ go(Page.SETTINGS) }) { Icon(Icons.Filled.Settings, stringResource(R.string.settings)) }
                    IconButton({ go(Page.ABOUT) }) { Icon(Icons.Filled.Info, stringResource(R.string.about)) }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEach { (target, icon) ->
                    NavigationBarItem(
                        selected = page == target, onClick = { go(target) },
                        icon = { Icon(icon, null) },
                        label = { Text(stringResource(target.title), maxLines = 1, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (model.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (model.errors.isNotEmpty()) Text(
                stringResource(R.string.sources_failed, model.errors.size),
                Modifier.fillMaxWidth().background(Color(0xFF4A1014)).clickable { go(Page.SETTINGS) }.padding(10.dp)
            )
            if (!model.loading && model.channels.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.no_channels), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button({ model.refresh() }) { Text(stringResource(R.string.retry)) }
                }
            }
            Crossfade(Triple(page, country, category), label = "page") { (current, code, group) ->
                when {
                    code != null -> ChannelGrid(model, remember(model.channels, code) { model.channels.filter { it.country == code } })
                    group != null -> ChannelGrid(model, remember(model.channels, group) { model.channels.filter { group in it.categories } })
                    current == Page.HOME -> Home(model, ::go) { category = it; page = Page.CATEGORIES }
                    current == Page.LIVE -> ChannelGrid(model, model.channels)
                    current == Page.COUNTRIES -> Countries(model) { country = it }
                    current == Page.CATEGORIES -> Categories(model) { category = it }
                    current == Page.FAVORITES -> {
                        val list = model.channels.filter { it.id in model.favorites }
                        if (list.isEmpty()) Message(stringResource(R.string.no_favorites)) else ChannelGrid(model, list)
                    }
                    current == Page.SEARCH -> Search(model)
                    current == Page.SETTINGS -> Settings(model, onLanguage)
                    else -> About()
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) = Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
    Text(text, textAlign = TextAlign.Center)
}

@Composable
private fun ChannelCard(model: MainViewModel, channel: Channel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = modifier.clickable {
        context.startActivity(Intent(context, PlayerActivity::class.java)
            .putExtra("name", channel.name)
            .putExtra("urls", channel.streams.map { it.url }.toTypedArray())
            .putExtra("agents", channel.streams.map { it.userAgent }.toTypedArray())
            .putExtra("referrers", channel.streams.map { it.referrer }.toTypedArray()))
    }) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // The channel's own logo, or its initial when there is none.
            val initial: @Composable () -> Unit = {
                Box(Modifier.fillMaxSize().background(RedGradient), Alignment.Center) {
                    Text(channel.name.take(1).uppercase(), fontSize = 28.sp, fontWeight = FontWeight.Black)
                }
            }
            Box(Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(10.dp))) {
                SubcomposeAsyncImage(
                    model = channel.logo.ifEmpty { null }, contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(if (channel.logo.isEmpty()) 0.dp else 6.dp),
                    loading = { initial() }, error = { initial() }
                )
                val favorite = channel.id in model.favorites
                IconButton({ model.toggleFavorite(channel.id) }, Modifier.align(Alignment.TopEnd).size(36.dp)) {
                    Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        stringResource(R.string.favorites), tint = if (favorite) Red else Color.White)
                }
            }
            Text(channel.name, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ChannelGrid(model: MainViewModel, channels: List<Channel>) {
    LazyVerticalGrid(GridCells.Adaptive(110.dp), contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(channels, key = { it.id }) { ChannelCard(model, it) }
    }
}

@Composable
private fun Home(model: MainViewModel, go: (Page) -> Unit, open: (Category) -> Unit) {
    val rows = remember(model.channels) {
        listOf(R.string.morocco to model.channels.filter { it.country == "MA" }) to
            listOf(Category.SPORTS, Category.NEWS, Category.MOVIES).map { c ->
                c to model.channels.filter { c in it.categories }.take(30)
            }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Column(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(RedGradient).padding(22.dp)) {
                Text("HICHAMTV", fontSize = 32.sp, fontWeight = FontWeight.Black)
                Text(stringResource(R.string.channel_count, model.channels.size))
                Spacer(Modifier.height(14.dp))
                Button({ go(Page.LIVE) }, colors = ButtonDefaults.buttonColors(Color.White, Color.Black)) {
                    Text(stringResource(R.string.watch))
                }
            }
        }
        item { Row(model, stringResource(R.string.morocco), rows.first.first().second, null) }
        items(rows.second) { (category, list) -> Row(model, stringResource(label(category)), list) { open(category) } }
    }
}

@Composable
private fun Row(model: MainViewModel, title: String, channels: List<Channel>, onMore: (() -> Unit)?) {
    if (channels.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (onMore != null) TextButton(onMore) { Text(stringResource(R.string.all)) }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(channels, key = { it.id }) { ChannelCard(model, it, Modifier.width(120.dp)) }
    }
}

@Composable
private fun GroupRow(title: String, count: Int, onClick: () -> Unit) =
    Surface(color = Card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(18.dp), Arrangement.SpaceBetween) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("$count", color = Red)
        }
    }

@Composable
private fun Countries(model: MainViewModel, open: (String) -> Unit) {
    val counts = remember(model.channels) {
        model.channels.filter { it.country.length == 2 && it.country.all { c -> c in 'A'..'Z' } }
            .groupingBy { it.country }.eachCount().toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.first == "MA" }.thenByDescending { it.second })
    }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(counts, key = { it.first }) { (code, count) ->
            GroupRow(flag(code) + "  " + countryName(code), count) { open(code) }
        }
    }
}

@Composable
private fun Categories(model: MainViewModel, open: (Category) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Category.entries) { category ->
            GroupRow(stringResource(label(category)), remember(model.channels) {
                model.channels.count { category in it.categories }
            }) { open(category) }
        }
    }
}

@Composable
private fun Search(model: MainViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, model.channels) {
        if (query.isBlank()) emptyList() else model.channels.filter { it.name.contains(query.trim(), true) }
    }
    Column {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(12.dp), singleLine = true,
            label = { Text(stringResource(R.string.search)) }, leadingIcon = { Icon(Icons.Filled.Search, null) })
        if (query.isNotBlank() && results.isEmpty()) Message(stringResource(R.string.no_results))
        else ChannelGrid(model, results)
    }
}

@Composable
private fun Settings(model: MainViewModel, onLanguage: (String) -> Unit) {
    fun time(value: Long) = if (value == 0L) "—" else DateUtils.getRelativeTimeSpanString(value).toString()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.language), fontWeight = FontWeight.Bold) }
        item {
            FlowLanguages(onLanguage)
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_refresh), Modifier.weight(1f))
                Switch(model.autoRefresh, model::changeAutoRefresh)
            }
        }
        item { Text(stringResource(R.string.last_update, time(model.lastUpdate))) }
        item {
            Button({ model.refresh() }, Modifier.fillMaxWidth(), enabled = model.busy.isEmpty()) {
                Text(stringResource(R.string.refresh_all))
            }
        }
        items(SOURCES, key = { it.id }) { source ->
            Surface(color = Card, shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(source.id, fontWeight = FontWeight.Bold)
                        Text(time(model.updatedAt(source)), fontSize = 12.sp, color = Color.LightGray)
                        model.errors[source.id]?.let { Text(it, fontSize = 12.sp, color = Color(0xFFFF8A8A)) }
                    }
                    if (model.busy[source.id] == true) CircularProgressIndicator(Modifier.size(24.dp))
                    else IconButton({ model.refresh(listOf(source)) }) {
                        Icon(Icons.Filled.Refresh, stringResource(R.string.refresh_all))
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowLanguages(onLanguage: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("" to "Auto", "ar" to "العربية", "fr" to "Français", "en" to "English")) { (code, name) ->
            OutlinedButton({ onLanguage(code) }) { Text(name) }
        }
    }
}

@Composable
private fun About() {
    Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        androidx.compose.foundation.Image(painterResource(R.drawable.logo), "HICHAMTV",
            Modifier.size(150.dp).clip(RoundedCornerShape(32.dp)))
        Spacer(Modifier.height(18.dp))
        Text("HICHAMTV ${BuildConfig.VERSION_NAME}", fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text(stringResource(R.string.developer, "Hicham KM"))
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.disclaimer), textAlign = TextAlign.Center, color = Color.LightGray)
    }
}
