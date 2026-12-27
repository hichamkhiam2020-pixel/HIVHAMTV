@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hichamkm.hichamtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.hichamkm.hichamtv.R
import com.hichamkm.hichamtv.core.Channel
import com.hichamkm.hichamtv.core.ContentKind
import com.hichamkm.hichamtv.core.Filter
import com.hichamkm.hichamtv.core.Genre
import java.util.Locale

fun countryName(code: String): String = Locale("", code).displayCountry

fun genreLabel(genre: Genre): Int = when (genre) {
    Genre.NEWS -> R.string.genre_news
    Genre.SPORT -> R.string.genre_sport
    Genre.DOCUMENTARY -> R.string.genre_documentary
    Genre.MOVIES -> R.string.genre_movies
    Genre.SERIES -> R.string.genre_series
    Genre.KIDS -> R.string.genre_kids
    Genre.MUSIC -> R.string.genre_music
    Genre.RELIGIOUS -> R.string.genre_religious
    Genre.GENERAL -> R.string.genre_general
}

private enum class Picker { COUNTRY, GENRE, GROUP }

@Composable
fun HomeScreen(state: UiState, visible: List<Channel>, viewModel: MainViewModel) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var picker by remember { mutableStateOf<Picker?>(null) }
    val filter = state.filter

    Column(Modifier.fillMaxSize()) {
        GradientBar(stringResource(R.string.app_name)) {
            BarButton(
                if (searching) Icons.Default.Close else Icons.Default.Search,
                stringResource(R.string.search),
            ) {
                if (searching) viewModel.setFilter(filter.copy(query = ""))
                searching = !searching
            }
            BarButton(Icons.Default.Refresh, stringResource(R.string.refresh), viewModel::refresh)
            BarButton(Icons.Default.AccountCircle, stringResource(R.string.accounts)) { viewModel.go(Screen.ACCOUNTS) }
            BarButton(Icons.Default.Settings, stringResource(R.string.settings)) { viewModel.go(Screen.SETTINGS) }
        }

        if (searching) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { viewModel.setFilter(filter.copy(query = it)) },
                placeholder = { Text(stringResource(R.string.search)) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).dpadNavigation(),
            )
        }

        ChipRow {
            listOf(
                ContentKind.LIVE to R.string.live,
                ContentKind.MOVIE to R.string.genre_movies,
                ContentKind.SERIES to R.string.genre_series,
            ).forEach { (kind, label) ->
                Chip(stringResource(label), !filter.favoritesOnly && filter.kind == kind) {
                    viewModel.setFilter(Filter(kind = kind, query = filter.query))
                }
            }
            Chip(stringResource(R.string.favorites), filter.favoritesOnly) {
                viewModel.setFilter(Filter(kind = filter.kind, query = filter.query, favoritesOnly = !filter.favoritesOnly))
            }
        }
        ChipRow {
            Chip(filter.country?.let(::countryName) ?: stringResource(R.string.country), filter.country != null) {
                picker = Picker.COUNTRY
            }
            Chip(filter.genre?.let { stringResource(genreLabel(it)) } ?: stringResource(R.string.type), filter.genre != null) {
                picker = Picker.GENRE
            }
            Chip(filter.group ?: stringResource(R.string.group), filter.group != null) { picker = Picker.GROUP }
        }

        if (state.loading) Loading(viewModel::cancelLoading)
        state.error?.let { ErrorText(it) }

        if (visible.isEmpty() && !state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.nothing_found), textAlign = TextAlign.Center)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visible, key = { it.id }) { channel ->
                    ChannelCard(
                        channel = channel,
                        favorite = viewModel.isFavorite(channel, state.favorites),
                        onOpen = { viewModel.select(channel, visible) },
                        onFavorite = { viewModel.toggleFavorite(channel) },
                    )
                }
            }
        }
    }

    val dismiss = { picker = null }
    val ofKind = { state.channels.filter { filter.favoritesOnly || it.kind == filter.kind } }
    when (picker) {
        Picker.COUNTRY -> {
            val options = remember(state.channels, filter.kind, filter.favoritesOnly) {
                ofKind().mapNotNull { it.country }.distinct().map { it to countryName(it) }
                    // Morocco first, then alphabetical.
                    .sortedWith(compareBy<Pair<String, String>> { it.first != "MA" }.thenBy { it.second })
            }
            PickerDialog(stringResource(R.string.country), options, {
                viewModel.setFilter(filter.copy(country = it))
                dismiss()
            }, dismiss)
        }
        Picker.GENRE -> PickerDialog(
            stringResource(R.string.type),
            Genre.entries.map { it to stringResource(genreLabel(it)) },
            {
                viewModel.setFilter(filter.copy(genre = it))
                dismiss()
            },
            dismiss,
        )
        Picker.GROUP -> {
            val options = remember(state.channels, filter.kind, filter.favoritesOnly) {
                ofKind().map { it.group }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
            }
            PickerDialog(stringResource(R.string.group), options, {
                viewModel.setFilter(filter.copy(group = it))
                dismiss()
            }, dismiss)
        }
        null -> Unit
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        shape = RoundedCornerShape(50),
        modifier = Modifier.tvFocus(),
    )
}

@Composable
private fun ChannelCard(channel: Channel, favorite: Boolean, onOpen: () -> Unit, onFavorite: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Card(shape = shape) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .tvFocus(shape)
                    .clickable(onClick = onOpen)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                // The icon stays visible behind channels without a usable logo.
                Icon(Icons.Default.PlayArrow, null, Modifier.size(40.dp), tint = Red)
                channel.logo?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    channel.name,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
                IconButton(onClick = onFavorite, modifier = Modifier.tvFocus()) {
                    Icon(
                        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(R.string.favorites),
                        tint = RedBright,
                    )
                }
            }
        }
    }
}
