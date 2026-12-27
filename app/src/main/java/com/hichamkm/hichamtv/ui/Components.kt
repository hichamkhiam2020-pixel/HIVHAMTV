package com.hichamkm.hichamtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hichamkm.hichamtv.R

@Composable
fun GradientBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .background(RedGradient, RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            BarButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
        }
        Text(
            title,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
        )
        actions()
    }
}

@Composable
fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.tvFocus()) {
        Icon(icon, contentDescription = label, tint = Color.White)
    }
}

@Composable
fun Loading(onCancel: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.loading))
        TextButton(onClick = onCancel, modifier = Modifier.tvFocus()) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
fun ErrorText(error: ErrorMessage) {
    val text = if (error.code != null) stringResource(error.text, error.code) else stringResource(error.text)
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = RedBright)
    }
}

/** A list dialog; works with touch and D-pad, unlike a long drop-down menu. */
@Composable
fun <T> PickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    onPick: (T?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                item { PickerRow(stringResource(R.string.all)) { onPick(null) } }
                items(options) { (value, label) -> PickerRow(label) { onPick(value) } }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocus()) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun PickerRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocus(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    )
}
