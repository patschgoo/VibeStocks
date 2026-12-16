package com.vibestocks.app.widget

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibestocks.app.data.Repository
import com.vibestocks.app.ui.ScoreChip
import com.vibestocks.app.ui.VibeTheme
import com.vibestocks.core.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Asks which asset a newly placed (or reconfigured) single-asset widget shows. */
class WidgetConfigActivity : ComponentActivity() {
    private class Choice(val symbol: String, val name: String, val score: Int?, val watched: Boolean)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out leaves no widget behind (Android removes it on CANCELED).
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        enableEdgeToEdge()

        val dark = when (WidgetStore.theme(this)) { "dark" -> true; "light" -> false; else -> null }
        setContent {
            VibeTheme(dark ?: isSystemInDarkTheme()) {
                var all by remember { mutableStateOf<List<Choice>>(emptyList()) }
                var query by remember { mutableStateOf("") }
                LaunchedEffect(Unit) {
                    all = withContext(Dispatchers.IO) {
                        val repo = Repository(this@WidgetConfigActivity)
                        val watched = repo.watchlist()
                        val today = LocalDate.now()
                        val ranked = repo.savedRanking()?.assets.orEmpty().map { r ->
                            val w = Widgets.item(r, today)
                            Choice(r.symbol, r.name, w.score, r.symbol in watched)
                        }
                        val have = ranked.map { it.symbol }.toSet()
                        val own = watched.filter { it !in have }.map { Choice(it, repo.savedHistory(it)?.name ?: it, null, true) }
                        (own + ranked).sortedWith(compareByDescending<Choice> { it.watched }.thenByDescending { it.score ?: -1 })
                    }
                }
                val q = query.trim().lowercase()
                val shown = remember(all, q) {
                    if (q.isEmpty()) all.filter { it.watched }.ifEmpty { all.take(50) }
                    else all.filter { it.name.lowercase().contains(q) || it.symbol.lowercase().contains(q) }.take(80)
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.safeDrawingPadding().padding(16.dp)) {
                        Text(tx("Which asset should the widget show?"), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (q.isEmpty()) tx("Your watchlist. Type to search all assets.") else txf("{0} found", shown.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                        )
                        OutlinedTextField(query, { query = it }, label = { Text(tx("Name or symbol")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (all.isEmpty()) Text(tx("Loading…"), modifier = Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyColumn(Modifier.padding(top = 8.dp)) {
                            items(shown, key = { it.symbol }) { c ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { choose(widgetId, c.symbol) }.padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            c.symbol + if (c.watched) tx(" · on your watchlist") else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    c.score?.let { ScoreChip(it.toDouble()) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun choose(widgetId: Int, symbol: String) {
        WidgetStore.setAssetFor(this, widgetId, symbol)
        WidgetWork.rebuildSoon(this, force = true)
        WidgetWork.ensureDaily(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
