package com.vibestocks.app.ui

import com.vibestocks.core.tx
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibestocks.app.data.BetsStore
import com.vibestocks.app.data.BetsWork
import com.vibestocks.core.Bet
import com.vibestocks.core.BetKind
import com.vibestocks.core.BetSide
import com.vibestocks.core.BetsFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BetsUi(
    val file: BetsFile? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val side: BetSide = BetSide.STAKE,
    /** Kind chip, or null for All. */
    val kind: BetKind? = null,
    val starred: Set<String> = emptySet(),
    val hidden: Set<BetKind> = emptySet(),
    val gateAccepted: Boolean = false,
    val remindStarred: Boolean = true,
    val morningNote: Boolean = true,
) {
    private val shown: List<Bet> get() = file?.bets.orEmpty().filter { it.betKind != null && it.betKind !in hidden }

    fun count(side: BetSide) = shown.count { it.side == side }

    /** Kinds that have bets on the current side, for the chips. */
    val kinds: List<BetKind> get() = BetKind.entries.filter { k -> k.side == side && shown.any { it.betKind == k } }

    /**
     * The list on show: starred first, then the strongest, taking turns between kinds so one busy kind
     * doesn't fill the whole screen, then the nearest date.
     */
    val visible: List<Bet>
        get() {
            val list = shown.filter { it.side == side && (kind == null || it.betKind == kind) }
            val turn = list.groupBy { it.kind }.values.flatMap { l ->
                l.sortedWith(compareByDescending<Bet> { it.strength }.thenBy { it.date ?: Long.MAX_VALUE }).mapIndexed { i, b -> b.id to i }
            }.toMap()
            return list.sortedWith(compareByDescending<Bet> { it.id in starred }.thenBy { turn[it.id] ?: 0 }.thenByDescending { it.strength }.thenBy { it.date ?: Long.MAX_VALUE })
        }
}

class BetsViewModel(app: Application) : AndroidViewModel(app) {
    private val store = BetsStore(app)
    private val _state = MutableStateFlow(
        BetsUi(starred = store.starred(), hidden = store.hiddenKinds(), gateAccepted = store.gateAccepted(),
            remindStarred = store.remindStarred(), morningNote = store.morningNote()),
    )
    val state: StateFlow<BetsUi> = _state

    init {
        viewModelScope.launch {
            store.saved()?.let { f -> _state.update { it.copy(file = f) } }
            refresh(force = false)
        }
    }

    fun refresh(force: Boolean = true) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { store.download(if (force) 0 else 3 * 60 * 60 * 1000L) }
                .onSuccess { f -> _state.update { it.copy(file = f ?: it.file, loading = false) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: tx("Download failed")) } }
        }
    }

    fun setSide(side: BetSide) = _state.update { it.copy(side = side, kind = null) }
    fun setKind(kind: BetKind?) = _state.update { it.copy(kind = kind) }

    fun toggleStar(bet: Bet) {
        val on = bet.id !in _state.value.starred
        store.setStarred(bet.id, on)
        _state.update { it.copy(starred = store.starred()) }
        if (on) BetsWork.ensureDaily(getApplication())
    }

    fun setKindShown(kind: BetKind, shown: Boolean) {
        store.setKindShown(kind, shown)
        _state.update { it.copy(hidden = store.hiddenKinds(), kind = if (!shown && it.kind == kind) null else it.kind) }
    }

    fun acceptGate() { store.acceptGate(); _state.update { it.copy(gateAccepted = true) } }

    fun setRemindStarred(on: Boolean) { store.setRemindStarred(on); _state.update { it.copy(remindStarred = on) }; schedule() }
    fun setMorningNote(on: Boolean) { store.setMorningNote(on); _state.update { it.copy(morningNote = on) }; schedule() }

    /** First visit: ask once for the notification permission (Android 13+), if a switch is on. */
    fun shouldAskPermission(): Boolean = !store.permissionAsked() && (store.remindStarred() || store.morningNote()) && !BetsWork.canNotify(getApplication())
    fun permissionAsked() = store.setPermissionAsked()

    private fun schedule() {
        val s = _state.value
        if (s.remindStarred || s.morningNote) BetsWork.ensureDaily(getApplication()) else BetsWork.cancel(getApplication())
    }

    fun startDaily() = schedule()
}
