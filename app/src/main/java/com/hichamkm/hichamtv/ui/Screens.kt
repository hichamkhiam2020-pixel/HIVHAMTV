@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hichamkm.hichamtv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.hichamkm.hichamtv.BuildConfig
import com.hichamkm.hichamtv.R
import com.hichamkm.hichamtv.data.Account
import com.hichamkm.hichamtv.data.SourceType
import java.text.DateFormat
import java.util.Date
import java.util.UUID

/** Lets the up and down keys of a remote leave a text field. */
fun Modifier.dpadNavigation(): Modifier = composed {
    val focus = LocalFocusManager.current
    onPreviewKeyEvent { event ->
        val direction = when (event.key) {
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) focus.moveFocus(direction)
        true
    }
}

@Composable
private fun Page(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

@Composable
fun AccountsScreen(state: UiState, viewModel: MainViewModel) {
    var type by rememberSaveable { mutableStateOf(SourceType.M3U) }
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    // Deliberately not saveable: the password must not be written to instance state.
    var password by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Account?>(null) }

    val trimmedUrl = url.trim()
    val valid = when (type) {
        SourceType.M3U -> trimmedUrl.startsWith("http://", true) || trimmedUrl.startsWith("https://", true)
        SourceType.XTREAM -> trimmedUrl.isNotEmpty() && username.isNotBlank() && password.isNotEmpty()
    }

    Column(Modifier.fillMaxSize()) {
        GradientBar(
            stringResource(R.string.accounts),
            onBack = if (state.activeId != null) ({ viewModel.go(Screen.HOME) }) else null,
        ) {
            TextButton(onClick = { viewModel.go(Screen.ABOUT) }, modifier = Modifier.tvFocus()) {
                Text(stringResource(R.string.about), color = androidx.compose.ui.graphics.Color.White)
            }
        }
        Page {
            state.accounts.forEach { account ->
                Card(shape = RoundedCornerShape(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.weight(1f).tvFocus(RoundedCornerShape(18.dp))
                                .clickable { viewModel.open(account) }.padding(16.dp),
                        ) {
                            Text(account.name, style = MaterialTheme.typography.titleMedium)
                            Text(account.type.name, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { toDelete = account }, modifier = Modifier.tvFocus()) {
                            Icon(Icons.Default.Delete, stringResource(R.string.delete))
                        }
                    }
                }
            }

            Text(stringResource(R.string.add_source), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.rights_notice), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SourceType.M3U to "M3U / M3U8", SourceType.XTREAM to "Xtream Codes").forEach { (value, label) ->
                    FilterChip(
                        selected = type == value,
                        onClick = { type = value },
                        label = { Text(label) },
                        modifier = Modifier.tvFocus(),
                    )
                }
            }
            Field(name, { name = it }, R.string.name)
            Field(url, { url = it }, if (type == SourceType.M3U) R.string.playlist_url else R.string.server_url, KeyboardType.Uri)
            if (type == SourceType.XTREAM) {
                Field(username, { username = it }, R.string.username)
                Field(password, { password = it }, R.string.password, KeyboardType.Password, secret = true)
            }
            if (state.loading) Loading(viewModel::cancelLoading)
            state.error?.let { ErrorText(it) }
            val defaultName = stringResource(R.string.default_source_name)
            Button(
                enabled = valid && !state.loading,
                onClick = {
                    val xtream = type == SourceType.XTREAM
                    viewModel.open(
                        Account(
                            id = UUID.randomUUID().toString(),
                            name = name.trim().ifEmpty { defaultName },
                            type = type,
                            url = trimmedUrl,
                            username = if (xtream) username.trim() else "",
                            password = if (xtream) password else "",
                        ),
                    )
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().tvFocus(),
            ) { Text(stringResource(R.string.sign_in)) }
        }
    }

    toDelete?.let { account ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.delete_confirm, account.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(account)
                    toDelete = null
                }, modifier = Modifier.tvFocus()) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }, modifier = Modifier.tvFocus()) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    keyboard: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            imeAction = if (secret) ImeAction.Done else ImeAction.Next,
        ),
        modifier = Modifier.fillMaxWidth().dpadNavigation(),
    )
}

@Composable
fun SettingsScreen(state: UiState, viewModel: MainViewModel) {
    Column(Modifier.fillMaxSize()) {
        GradientBar(stringResource(R.string.settings), onBack = { viewModel.go(Screen.HOME) })
        Page {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hls_setting), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.hls_setting_hint), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = state.hlsStreams, onCheckedChange = viewModel::setHls, modifier = Modifier.tvFocus())
            }
            state.info?.let { info ->
                Text(stringResource(R.string.account_status, info.status))
                info.expiresAtSeconds?.let {
                    val date = DateFormat.getDateInstance().format(Date(it * 1000))
                    Text(stringResource(R.string.account_expires, date))
                }
            }
            Button(onClick = { viewModel.go(Screen.ACCOUNTS) }, modifier = Modifier.fillMaxWidth().tvFocus()) {
                Text(stringResource(R.string.accounts))
            }
            Button(onClick = { viewModel.go(Screen.ABOUT) }, modifier = Modifier.fillMaxWidth().tvFocus()) {
                Text(stringResource(R.string.about))
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        GradientBar(stringResource(R.string.about), onBack = onBack)
        Page {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME))
            Text(stringResource(R.string.developer))
            Text(stringResource(R.string.rights_notice))
            Text(stringResource(R.string.licenses), style = MaterialTheme.typography.titleMedium)
            Text(
                "AndroidX · Jetpack Compose · Media3 ExoPlayer · Kotlin · kotlinx.coroutines · Coil · OkHttp · Okio\n" +
                    "Apache License 2.0\nhttps://www.apache.org/licenses/LICENSE-2.0",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun EpisodesScreen(state: UiState, viewModel: MainViewModel) {
    Column(Modifier.fillMaxSize()) {
        GradientBar(state.seriesTitle, onBack = {
            viewModel.cancelLoading()
            viewModel.go(Screen.HOME)
        })
        if (state.loading) Loading {
            viewModel.cancelLoading()
            viewModel.go(Screen.HOME)
        }
        state.error?.let { ErrorText(it) }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            itemsIndexed(state.episodes) { index, episode ->
                Text(
                    episode.title,
                    modifier = Modifier.fillMaxWidth().tvFocus(RoundedCornerShape(12.dp))
                        .clickable { viewModel.playEpisode(index) }.padding(16.dp),
                )
            }
        }
    }
}
