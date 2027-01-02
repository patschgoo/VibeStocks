package com.vibestocks.app

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.runtime.mutableIntStateOf
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.vibestocks.app.ui.Undo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.StackedLineChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Surface
import com.vibestocks.app.ui.BrokerFeesScreen
import com.vibestocks.app.ui.HelpScreen
import com.vibestocks.app.ui.LocalOpenWord
import com.vibestocks.app.ui.Word
import com.vibestocks.app.ui.WordAsk
import com.vibestocks.app.ui.WordSheet
import com.vibestocks.app.ui.WordsScreen
import androidx.compose.runtime.CompositionLocalProvider
import com.vibestocks.app.ui.WelcomeScreen
import com.vibestocks.app.ui.CompareScreen
import com.vibestocks.app.ui.HomeScreen
import com.vibestocks.app.ui.PlanScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibestocks.app.ui.DetailScreen
import com.vibestocks.app.ui.DetailExtras
import com.vibestocks.core.AssetType
import com.vibestocks.app.ui.RankingScreen
import com.vibestocks.app.ui.SettingsDialog
import com.vibestocks.app.ui.RankingViewModel
import com.vibestocks.app.ui.Preset
import com.vibestocks.app.ui.SortKey
import com.vibestocks.app.ui.TypeFilter
import com.vibestocks.app.ui.VibeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.vibestocks.core.Lang.german = resources.configuration.locales[0].language == "de"
        enableEdgeToEdge()
        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
        com.vibestocks.app.widget.WidgetStore.themeOverride = intent.getStringExtra("theme")
        intent.getStringExtra("widgetbg")?.let { com.vibestocks.app.widget.WidgetStore.setTransparent(this, it == "clear") }
        // Placed widgets refresh once a day; make sure that is scheduled (does nothing without widgets).
        com.vibestocks.app.widget.WidgetWork.ensureDaily(this)
        // Bets reminders and the morning note run once a day while one of their switches is on.
        com.vibestocks.app.data.BetsWork.ensureDaily(this)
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
            var classic by remember { mutableStateOf(prefs.getString("list", null) == "classic") }
            VibeTheme(dark) {
                val vm: RankingViewModel = viewModel()
                val betsVm: com.vibestocks.app.ui.BetsViewModel = viewModel()
                // Bets notifications need Android 13's permission; asked once, on the first visit to the tab.
                val notifyPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                ) { betsVm.startDaily() }
                val state by vm.state.collectAsStateWithLifecycle()
                // Optional launch extras (used by CI to take README screenshots):
                // --es symbol MSFT, --es type ETF, --es broker TR, --es theme dark,
                // --es tab COMPARE, --es compare EUNL.DE,MSFT,V, --es fees 1, --es help 1, --es welcome 1, --es explain MAX_DROP,
                // --es words 1, --es word DIST
                var selected by rememberSaveable { mutableStateOf(intent.getStringExtra("symbol")) }
                // The broker fee comparison, drawn over whichever screen opened it (--es fees 1 for CI).
                var showFees by rememberSaveable { mutableStateOf(intent.getStringExtra("fees") != null) }
                // Help (--es help 1 for CI), and the welcome pages on the very first start (--es welcome 1 for CI).
                // People updating from an older version already know the app: they have a saved "version".
                var showHelp by rememberSaveable { mutableStateOf(intent.getStringExtra("help") != null) }
                var showSettings by rememberSaveable { mutableStateOf(intent.getStringExtra("settings") != null) }
                // The word list (--es words 1 for CI) and one word's sheet (--es word DIST for CI).
                var showWords by rememberSaveable { mutableStateOf(intent.getStringExtra("words") != null) }
                // The home screen widgets drawn in the app, for the README (--es widgets 1 or 2, --es widgetbg clear).
                var galleryPage by rememberSaveable { mutableStateOf(intent.getStringExtra("widgets")?.toIntOrNull()) }
                var wordAsk by remember {
                    mutableStateOf(intent.getStringExtra("word")?.let { w -> Word.entries.firstOrNull { it.name == w } }?.let { WordAsk(it) })
                }
                var showWelcome by rememberSaveable {
                    val firstStart = prefs.getString("version", null) == null && !prefs.getBoolean("welcomed", false)
                    mutableStateOf(intent.getStringExtra("welcome") != null || (firstStart && CI_EXTRAS.none(intent::hasExtra)))
                }
                var tab by rememberSaveable {
                    val asked = intent.getStringExtra("tab")?.let { t -> Tab.entries.firstOrNull { it.name == t } }
                    val filtered = intent.hasExtra("type") || intent.hasExtra("broker") || intent.hasExtra("maxprice") || intent.hasExtra("pricesheet") || intent.hasExtra("query") || intent.hasExtra("oneper") || intent.hasExtra("collection")
                    mutableStateOf(asked ?: if (filtered) Tab.RANKING else Tab.HOME)
                }
                LaunchedEffect(Unit) {
                    // First: opening a collection resets the other filters.
                    intent.getStringExtra("collection")?.let { k -> Preset.entries.firstOrNull { it.name == k }?.let(vm::setCollection) }
                    intent.getStringExtra("type")?.let { t -> TypeFilter.entries.firstOrNull { it.name == t }?.let(vm::setType) }
                    intent.getStringExtra("broker")?.let(vm::setBroker)
                    intent.getStringExtra("sort")?.let { k -> SortKey.entries.firstOrNull { it.name == k }?.let(vm::setSort) }
                    intent.getStringExtra("maxprice")?.toDoubleOrNull()?.let(vm::setMaxPrice)
                    intent.getStringExtra("query")?.let(vm::setQuery)
                    if (intent.getStringExtra("oneper") != null) vm.setOnePerIndex(true)
                    intent.getStringExtra("compare")?.let { vm.setCompare(it.split(',').map { sym -> sym.trim() }.filter { sym -> sym.isNotEmpty() }) }
                }
                // "Added …" / "Removed …" with Undo, over whichever screen is showing.
                val snackbar = remember { SnackbarHostState() }
                val notice = state.notice
                LaunchedEffect(notice?.id) {
                    if (notice == null) return@LaunchedEffect
                    val result = snackbar.showSnackbar(notice.text, actionLabel = tx("Undo"), duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) {
                        if (notice.undo is Undo.Added && selected == (notice.undo as Undo.Added).symbol) selected = null
                        vm.undo(notice)
                    } else {
                        vm.clearNotice(notice)
                    }
                }
                // After an in-app update Android restarts the app without a word: say what happened.
                LaunchedEffect(Unit) {
                    val now = state.appVersion
                    val before = prefs.getString("version", null)
                    prefs.edit().putString("version", now).apply()
                    if (before != null && before != now && now.isNotEmpty()) snackbar.showSnackbar(txf("Updated to {0}", now))
                }
                // Keeps each screen's saved state (scroll position, Plan inputs, Compare switch) while it is
                // off screen: behind a detail page, or on another tab.
                val screens = rememberSaveableStateHolder()
                CompositionLocalProvider(LocalOpenWord provides { wordAsk = it }) {
                Box(Modifier.fillMaxSize()) {
                // A big-list asset loads its full price history when its page opens.
                LaunchedEffect(selected, state.rankingBuilt) { selected?.let(vm::ensureFull) }
                val row = selected?.let { s -> state.rows.firstOrNull { it.asset.symbol == s } }
                val insights by vm.insights.collectAsStateWithLifecycle()
                val news by vm.news.collectAsStateWithLifecycle()
                val newsGerman by vm.newsGerman.collectAsStateWithLifecycle()
                val yahooDeclined by vm.yahooDeclined.collectAsStateWithLifecycle()
                val buzz by vm.buzz.collectAsStateWithLifecycle()
                // Analysts, earnings and headlines load when a page opens (saved for a day, headlines for an hour).
                LaunchedEffect(row?.asset?.symbol, newsGerman) {
                    row?.asset?.let { a ->
                        if (a.type == AssetType.STOCK || a.type == AssetType.ETF) vm.loadInsights(a.symbol)
                        vm.loadNews(a)
                        vm.loadBuzz(a)
                    }
                }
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
                        benchmark = state.rows.firstOrNull { it.asset.symbol == "EUNL.DE" && it.history != null },
                        startInCrash = intent.getStringExtra("crash") != null && intent.getStringExtra("symbol") == row.asset.symbol,
                        startExplain = intent.getStringExtra("explain")?.takeIf { intent.getStringExtra("symbol") == row.asset.symbol },
                        feesChecked = state.feesChecked,
                        onOpenFees = { showFees = true },
                        extras = DetailExtras(
                            insights = insights[row.asset.symbol],
                            news = news[row.asset.symbol],
                            german = newsGerman,
                            onGerman = { vm.setNewsGerman(it, row.asset) },
                            onRetryInsights = { vm.loadInsights(row.asset.symbol, force = true) },
                            onRetryNews = { vm.loadNews(row.asset, force = true) },
                            consentDeclined = yahooDeclined,
                            onConsent = { ok -> vm.answerYahooConsent(ok, row.asset.symbol) },
                            buzz = buzz[row.asset.symbol],
                            buzzDone = row.asset.symbol in buzz,
                        ),
                        startInside = intent.getStringExtra("inside") != null && intent.getStringExtra("symbol") == row.asset.symbol,
                        startSection = intent.getStringExtra("section")?.takeIf { intent.getStringExtra("symbol") == row.asset.symbol },
                    )
                } else screens.SaveableStateProvider("tabs") {
                    val tabScreens = rememberSaveableStateHolder()
                    var rankingTop by rememberSaveable { mutableIntStateOf(0) }
                    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }
                    Scaffold(
                        bottomBar = {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                                Tab.entries.forEach { t ->
                                    NavigationBarItem(
                                        selected = tab == t,
                                        // Tapping the Ranking tab while it is open jumps back to the top.
                                        onClick = { if (t == Tab.RANKING && tab == Tab.RANKING) rankingTop++; tab = t },
                                        icon = { Icon(t.icon, null) },
                                        // Never break a name mid-word ("Compar / e") at a large font: shrink it instead.
                                        label = { com.vibestocks.app.ui.FitText(t.label, minScale = 0.55f) },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    )
                                }
                            }
                        },
                    ) { pad ->
                        // Only the bottom bar's space is taken here; each tab draws its own top bar.
                        Box(Modifier.padding(bottom = pad.calculateBottomPadding()).consumeWindowInsets(PaddingValues(bottom = pad.calculateBottomPadding()))) {
                            tabScreens.SaveableStateProvider(tab.name) {
                            when (tab) {
                                Tab.HOME -> HomeScreen(
                                    state = state,
                                    onOpen = { selected = it },
                                    onCollection = { vm.setCollection(it); tab = Tab.RANKING },
                                    onRetry = vm::retry,
                                    onUpdate = vm::installUpdate,
                                    onHelp = { showHelp = true },
                                    onSettings = { showSettings = true },
                                    onBrowser = vm::downloadUpdateInBrowser,
                                )
                                Tab.RANKING -> RankingScreen(
                                    state = state,
                                    vm = vm,
                                    dark = dark,
                                    onToggleTheme = toggleTheme,
                                    classic = classic,
                                    onSetClassic = { classic = it; prefs.edit().putString("list", if (it) "classic" else "cards").apply() },
                                    onOpen = { selected = it },
                                    onOpenFees = { showFees = true },
                                    startWithPriceSheet = intent.getStringExtra("pricesheet") != null,
                                    onOpenHelp = { showHelp = true },
                                    onOpenSettings = { showSettings = true },
                                    scrollToTop = rankingTop,
                                )
                                Tab.COMPARE -> CompareScreen(state = state, vm = vm, onOpen = { selected = it })
                                Tab.PLAN -> PlanScreen(
                                    state = state,
                                    startInSavings = intent.getStringExtra("plan") == "savings",
                                    startWithAdvice = intent.getStringExtra("advice") != null,
                                    skipAdvice = CI_EXTRAS.any(intent::hasExtra),
                                    startStyle = intent.getStringExtra("style"),
                                    onBets = { tab = Tab.BETS },
                                )
                                Tab.BETS -> com.vibestocks.app.ui.BetsScreen(
                                    vm = betsVm,
                                    onOpenStock = { selected = it },
                                    onHelp = { showHelp = true },
                                    onAskPermission = {
                                        if (android.os.Build.VERSION.SDK_INT >= 33 && CI_EXTRAS.none(intent::hasExtra)) notifyPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    // CI: --es bets more, --es bet RESULTS:MU (or first), --es betsheet 1, --es betgate 1
                                    startSide = if (intent.getStringExtra("bets") == "more") com.vibestocks.core.BetSide.MORE else null,
                                    startBet = intent.getStringExtra("bet"),
                                    startSheet = intent.getStringExtra("betsheet") != null,
                                    startGate = intent.getStringExtra("betgate") != null,
                                )
                            }
                            }
                        }
                    }
                }
                if (showSettings) SettingsDialog(
                    state = state,
                    onUpdate = vm::installUpdate,
                    onCheck = vm::checkForUpdate,
                    onBrowser = vm::downloadUpdateInBrowser,
                    classic = classic,
                    onSetClassic = { classic = it; prefs.edit().putString("list", if (it) "classic" else "cards").apply() },
                    onShowInfo = { showSettings = false; showHelp = true },
                    onOpenFees = { showSettings = false; showFees = true },
                    onDismiss = { showSettings = false },
                )
                if (showFees) {
                    BackHandler { showFees = false }
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        BrokerFeesScreen(
                            brokers = state.brokers,
                            checked = state.feesChecked,
                            highlight = state.broker,
                            onBack = { showFees = false },
                        )
                    }
                }
                if (showHelp) {
                    BackHandler { showHelp = false }
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        HelpScreen(onBack = { showHelp = false }, onWords = { showWords = true })
                    }
                }
                if (showWords) {
                    BackHandler { showWords = false }
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        WordsScreen(onBack = { showWords = false })
                    }
                }
                if (galleryPage != null) {
                    BackHandler { galleryPage = null }
                    com.vibestocks.app.widget.WidgetGallery(galleryPage!!, onBack = { galleryPage = null })
                }
                wordAsk?.let { ask ->
                    WordSheet(ask, onAll = { wordAsk = null; showWords = true }, onDismiss = { wordAsk = null })
                }
                if (showWelcome) {
                    val done = {
                        showWelcome = false
                        prefs.edit().putBoolean("welcomed", true).apply()
                    }
                    BackHandler(onBack = done)
                    WelcomeScreen(onDone = done)
                }
                SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (row == null) 80.dp else 8.dp),
                )
                }
                }
            }
        }
    }
}

/** Launch extras that CI uses for screenshots: a launch with any of them never shows the welcome pages. */
private val CI_EXTRAS = listOf("tab", "symbol", "type", "broker", "theme", "sort", "compare", "fees", "crash", "help", "explain", "maxprice", "pricesheet", "words", "word", "inside", "query", "oneper", "section", "collection", "widgets", "settings", "plan", "advice", "style", "bets", "bet", "betsheet", "betgate")

/** The bottom tabs. */
enum class Tab(val label: String, val icon: ImageVector) {
    HOME(tx("Home"), Icons.Default.Home),
    RANKING(tx("Ranking"), Icons.Default.Leaderboard),
    COMPARE(tx("Compare"), Icons.Default.StackedLineChart),
    PLAN(tx("Plan"), Icons.Default.Savings),
    BETS(tx("Bets"), com.vibestocks.app.ui.BetsIcon),
}
