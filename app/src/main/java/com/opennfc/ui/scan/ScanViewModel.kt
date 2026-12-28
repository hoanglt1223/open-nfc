package com.opennfc.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.StringResolver
import com.opennfc.data.CardRepository
import com.opennfc.model.ScannedCard
import com.opennfc.nfc.NfcCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ScanViewModel(
    private val repository: CardRepository,
    private val coordinator: NfcCoordinator,
    private val strings: StringResolver,
) : ViewModel() {

    data class Banner(val text: String, val isError: Boolean = false)

    val lastScan = coordinator.lastScan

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
