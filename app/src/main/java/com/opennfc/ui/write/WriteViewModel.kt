package com.opennfc.ui.write

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.StringResolver
import com.opennfc.data.CardEntity
import com.opennfc.data.CardRepository
import com.opennfc.nfc.NfcCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WriteViewModel(
    private val repository: CardRepository,
    private val coordinator: NfcCoordinator,
    private val strings: StringResolver,
    private val cardId: Long,
) : ViewModel() {

    private val _card = MutableStateFlow<CardEntity?>(null)
    val card = _card.asStateFlow()

    data class Status(val text: String, val isError: Boolean = false)

    private val _status = MutableStateFlow<Status?>(null)
    val status = _status.asStateFlow()

    init {
        viewModelScope.launch { _card.value = repository.get(cardId) }
        viewModelScope.launch {
            coordinator.events.collect { event ->
                when (event) {
                    is NfcCoordinator.Event.Written -> _status.value = Status(with(event.result) {
                        strings.get(R.string.write_result, written, skipped, failed) +
                            messages.takeIf { it.isNotEmpty() }?.joinToString("\n", prefix = "\n").orEmpty()
                    }, isError = event.result.failed > 0)
                    is NfcCoordinator.Event.Cloned -> _status.value = with(event.result) {
                        val state = strings.get(if (success) R.string.clone_ok else R.string.clone_not_yet)
                        Status(strings.get(R.string.clone_result, method, state, message), isError = !success)
                    }
                    is NfcCoordinator.Event.Verified -> _status.value = with(event) {
                        if (diff.identical && uidMatch) Status(strings.get(R.string.verify_match))
                        else {
                            val uid = strings.get(if (uidMatch) R.string.verify_uid_match else R.string.verify_uid_diff)
                            Status(strings.get(R.string.verify_mismatch, diff.changedBlocks, uid), isError = true)
                        }
                    }
                    is NfcCoordinator.Event.Error -> _status.value = Status(strings.get(R.string.error_prefix, event.message), isError = true)
                    else -> Unit
                }
            }
        }
    }

    fun armWrite() {
        _status.value = Status(strings.get(R.string.msg_tap_writable))
        coordinator.setMode(NfcCoordinator.Mode.WriteTag(cardId))
    }

    fun armClone() {
        _status.value = Status(strings.get(R.string.msg_tap_magic))
        coordinator.setMode(NfcCoordinator.Mode.CloneMagic(cardId))
    }

    fun armVerify() {
        _status.value = Status(strings.get(R.string.msg_tap_verify))
        coordinator.setMode(NfcCoordinator.Mode.Verify(cardId))
    }

    override fun onCleared() {
        coordinator.setMode(NfcCoordinator.Mode.Scan)
    }
}
