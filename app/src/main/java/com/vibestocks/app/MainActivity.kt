package com.vibestocks.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibestocks.app.ui.DetailScreen
import com.vibestocks.app.ui.RankingScreen
import com.vibestocks.app.ui.RankingViewModel
import com.vibestocks.app.ui.TypeFilter
import com.vibestocks.app.ui.VibeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
        setContent {
            // "dark" or "light" once the user has chosen; until then the phone's setting decides.
            // CI can force it for screenshots with --es theme dark.
            var themeMode by remember { mutableStateOf(intent.getStringExtra("theme") ?: prefs.getString("theme", null)) }
            val dark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            // Keep the status and navigation bar icons readable on the chosen theme.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val toggleTheme = {
                val next = if (dark) "light" else "dark"
                themeMode = next
                prefs.edit().putString("theme", next).apply()
            }
            VibeTheme(dark) {
                val vm: RankingViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                // Optional launch extras (used by CI to take README screenshots):
                // --es symbol MSFT, --es type ETF, --es broker TR, --es theme dark
                var selected by rememberSaveable { mutableStateOf(intent.getStringExtra("symbol")) }
                LaunchedEffect(Unit) {
                    intent.getStringExtra("type")?.let { t -> TypeFilter.entries.firstOrNull { it.name == t }?.let(vm::setType) }
                    intent.getStringExtra("broker")?.let(vm::setBroker)
                }
                val row = selected?.let { s -> state.rows.firstOrNull { it.asset.symbol == s } }
                if (row != null) {
                    BackHandler { selected = null }
                    DetailScreen(
                        row = row,
                        brokers = state.brokers,
                        rank = state.visible.indexOfFirst { it.asset.symbol == row.asset.symbol }.takeIf { it >= 0 }?.plus(1),
                        lastUpdated = vm.lastUpdated(row.asset.symbol),
                        watched = row.asset.symbol in state.watchlist,
                        onToggleWatch = { vm.toggleWatch(row.asset.symbol) },
                        onBack = { selected = null },
                        onRemove = { vm.removeAsset(row.asset.symbol); selected = null },
                    )
                } else {
                    RankingScreen(state = state, vm = vm, dark = dark, onToggleTheme = toggleTheme, onOpen = { selected = it })
                }
            }
        }
    }
}
