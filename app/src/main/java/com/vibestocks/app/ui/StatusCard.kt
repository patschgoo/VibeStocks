package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import com.vibestocks.app.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Loading progress, or what went wrong with the last download and how old the prices on show are.
 * Hidden when everything loaded fine.
 */
@Composable
fun StatusCard(state: UiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val total = state.rows.size
    when {
        state.refreshing && total > 0 -> Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = c.surfaceContainer) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                val done = total - state.loadingCount
                Text(txf("Loading prices · {0} of {1}", done, total), style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    progress = { done.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
        state.failedCount > 0 -> Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = c.surfaceContainer) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(txf("{0} of {1} couldn't load", state.failedCount, total), style = MaterialTheme.typography.titleSmall)
                val names = state.failedNames
                if (names.size <= 3) {
                    Text(names.joinToString(", "), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                }
                val since = state.savedSince?.let {
                    tx(" Showing saved prices from ") + DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale).format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) + "."
                }.orEmpty()
                Text(
                    txf("Yahoo Finance is busy or you're offline.{0}", since),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp).height(36.dp)) { Text(tx("Retry")) }
            }
        }
    }
}

/** Full screen for a first start without internet: nothing saved yet, nothing could be loaded. */
@Composable
fun NoConnection(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF3DDC97), modifier = Modifier.size(84.dp)) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(10.dp))
            Text(tx("No connection"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                tx("VibeStocks needs the internet once to load prices. After that it works offline with the saved prices."),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = onRetry) { Text(tx("Try again")) }
        }
    }
}

/**
 * "Version 0.1.20 is ready" with an Update button; shown on Home when a newer release exists.
 * When the in-app install fails it says why in plain words and offers the browser download.
 */
@Composable
fun UpdateCard(state: UiState, onUpdate: () -> Unit, onBrowser: () -> Unit, modifier: Modifier = Modifier) {
    val release = state.newVersion ?: return
    val c = MaterialTheme.colorScheme
    val failed = state.updateError != null && !state.updating
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = c.surfaceContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (state.updating) txf("Installing version {0}…", release.name) else txf("Version {0} is ready", release.name)) + sizeText(release.size),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        state.updateError ?: tx("Installs in a few seconds; the app restarts."),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.updateError != null) c.error else c.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (!state.updating && !failed) Button(onClick = onUpdate, modifier = Modifier.padding(start = 12.dp).height(36.dp)) { Text(tx("Update")) }
            }
            if (failed) androidx.compose.foundation.layout.Row(Modifier.padding(top = 10.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Button(onClick = onBrowser, modifier = Modifier.height(36.dp)) { Text(tx("Download in browser")) }
                androidx.compose.material3.OutlinedButton(onClick = onUpdate, modifier = Modifier.height(36.dp)) { Text(tx("Try again")) }
            }
            if (state.updating) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}
