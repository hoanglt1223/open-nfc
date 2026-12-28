package com.opennfc.ui.ndef

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.Hex
import com.opennfc.core.StringResolver
import com.opennfc.model.NdefRecordSpec
import com.opennfc.nfc.NdefBuilder
import com.opennfc.nfc.NfcCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NdefViewModel(
    private val coordinator: NfcCoordinator,
    private val strings: StringResolver,
) : ViewModel() {

    data class Banner(val text: String, val isError: Boolean = false)

    val lastScan = coordinator.lastScan

    private val _staged = MutableStateFlow<List<NdefRecordSpec>>(emptyList())
    val staged = _staged.asStateFlow()

    private val _banner = MutableStateFlow<Banner?>(null)
    val banner = _banner.asStateFlow()

    init {
        viewModelScope.launch {
            coordinator.events.collect { e ->
                when (e) {
                    is NfcCoordinator.Event.NdefWritten -> _banner.value = Banner(e.result.message, !e.result.success)
                    is NfcCoordinator.Event.Protected -> _banner.value = Banner(e.result.message, !e.result.success)
                    is NfcCoordinator.Event.Error -> _banner.value = Banner(strings.get(R.string.error_prefix, e.message), true)
                    else -> Unit
                }
            }
        }
    }

    /** Reading mode: tapping a tag fills [lastScan] with its NDEF records. */
    fun activate() = coordinator.setMode(NfcCoordinator.Mode.Scan)

    fun addRecord(spec: NdefRecordSpec) { _staged.value = _staged.value + spec }
    fun clear() { _staged.value = emptyList() }

    fun armWrite() {
        if (_staged.value.isEmpty()) return
        coordinator.setMode(NfcCoordinator.Mode.WriteNdef(NdefBuilder.build(_staged.value)))
        _banner.value = Banner(strings.get(R.string.ndef_tap))
    }

    fun armPassword(passwordHex: String, readProtect: Boolean) {
        val pwd = runCatching { Hex.toBytes(passwordHex) }.getOrNull()
        if (pwd == null || pwd.size != 4) { _banner.value = Banner(strings.get(R.string.field_ntag_pwd), true); return }
        coordinator.setMode(NfcCoordinator.Mode.SetPassword(pwd, byteArrayOf(0, 0), readProtect))
        _banner.value = Banner(strings.get(R.string.ntag_tap))
    }

    fun armReadOnly() {
        coordinator.setMode(NfcCoordinator.Mode.MakeReadOnly)
        _banner.value = Banner(strings.get(R.string.ntag_tap))
    }

    fun clearBanner() { _banner.value = null }
}
