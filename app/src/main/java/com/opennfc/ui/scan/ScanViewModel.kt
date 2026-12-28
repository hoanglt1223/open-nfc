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

    val lastScan = coordinator.lastScan

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun activate() = coordinator.setMode(NfcCoordinator.Mode.Scan)

    fun save(card: ScannedCard, label: String) {
        viewModelScope.launch {
            val id = repository.save(card, label)
            _message.value = strings.get(R.string.saved_msg, id)
        }
    }

    fun clearMessage() { _message.value = null }
}
