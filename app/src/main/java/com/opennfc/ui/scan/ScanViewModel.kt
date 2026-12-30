package com.opennfc.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.CardMatcher
import com.opennfc.core.StringResolver
import com.opennfc.data.CardRepository
import com.opennfc.model.ScannedCard
import com.opennfc.nfc.NfcCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScanViewModel(
    private val repository: CardRepository,
    private val coordinator: NfcCoordinator,
    private val strings: StringResolver,
) : ViewModel() {

    data class Banner(val text: String, val isError: Boolean = false)

    data class SavedMatch(val label: String, val identical: Boolean)

    val lastScan = coordinator.lastScan

    val savedMatch = combine(coordinator.lastScan, repository.observeAll()) { scan, saved ->
        scan ?: return@combine null
        val candidates = saved.map { CardMatcher.Candidate(it.uidHex, it.toScannedCard().blocks) }
        CardMatcher.match(scan.uidHex, scan.blocks, candidates)?.let {
            SavedMatch(saved[it.index].label, it.dumpIdentical)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _banner = MutableStateFlow<Banner?>(null)
    val banner = _banner.asStateFlow()

    init {
        viewModelScope.launch {
            coordinator.events.collect { event ->
                if (event is NfcCoordinator.Event.Error) {
                    _banner.value = Banner(strings.get(R.string.error_prefix, event.message), isError = true)
                }
            }
        }
    }

    fun activate() = coordinator.setMode(NfcCoordinator.Mode.Scan)

    fun save(card: ScannedCard, label: String) {
        viewModelScope.launch {
            val id = repository.save(card, label)
            _banner.value = Banner(strings.get(R.string.saved_msg, id))
        }
    }

    fun clearBanner() { _banner.value = null }
}
