package com.opennfc.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.AppDispatchers
import com.opennfc.core.Hex
import com.opennfc.core.StringResolver
import com.opennfc.nfc.root.UidSpoofModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val dispatchers: AppDispatchers,
    private val strings: StringResolver,
) : ViewModel() {

    private val _rootSupported = MutableStateFlow<Boolean?>(null)
    val rootSupported = _rootSupported.asStateFlow()

    private val _log = MutableStateFlow<String?>(null)
    val log = _log.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun checkRoot() = viewModelScope.launch {
        _busy.value = true
        _rootSupported.value = withContext(dispatchers.io) { UidSpoofModule.isSupported() }
        _busy.value = false
    }

    fun applyUid(uidHex: String) = viewModelScope.launch {
        _busy.value = true
        _log.value = withContext(dispatchers.io) {
            val uid = runCatching { Hex.toBytes(uidHex) }.getOrNull()
                ?: return@withContext strings.get(R.string.root_invalid_uid)
            render(UidSpoofModule.applyUid(uid))
        }
        _busy.value = false
    }

    fun restore() = viewModelScope.launch {
        _busy.value = true
        _log.value = withContext(dispatchers.io) {
            UidSpoofModule.restore()?.let { strings.get(R.string.root_restored, it.exitCode, it.stdout + it.stderr) }
                ?: strings.get(R.string.root_no_restore)
        }
        _busy.value = false
    }

    private fun render(outcome: UidSpoofModule.Outcome): String = when (outcome) {
        is UidSpoofModule.Outcome.NoRoot -> strings.get(R.string.root_no_root)
        is UidSpoofModule.Outcome.NoConfig -> strings.get(R.string.root_no_config)
        is UidSpoofModule.Outcome.Applied -> strings.get(R.string.root_applied, outcome.configPath, outcome.log)
        is UidSpoofModule.Outcome.Failed -> strings.get(R.string.root_failed, outcome.reason, outcome.log)
    }
}
