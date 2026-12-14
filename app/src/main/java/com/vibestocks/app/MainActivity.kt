package com.vibestocks.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
        setContent {
            VibeTheme {
                val vm: RankingViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                // Optional launch extras (used by CI to take README screenshots):
                // --es symbol MSFT, --es type ETF, --es broker TR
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
                    RankingScreen(state = state, vm = vm, onOpen = { selected = it })
                }
            }
        }
    }
}
