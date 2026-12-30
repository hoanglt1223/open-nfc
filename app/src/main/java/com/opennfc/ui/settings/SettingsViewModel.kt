package com.opennfc.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.BuildConfig
import com.opennfc.core.AppDispatchers
import com.opennfc.core.Hex
import com.opennfc.core.StringResolver
import com.opennfc.data.ApkInstaller
import com.opennfc.data.AppLock
import com.opennfc.data.UpdateChecker
import com.opennfc.nfc.CustomKeyStore
import com.opennfc.nfc.KeyDictionary
import com.opennfc.nfc.root.UidSpoofModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val dispatchers: AppDispatchers,
    private val strings: StringResolver,
    private val keyStore: CustomKeyStore,
    private val installer: ApkInstaller,
    private val appLock: AppLock,
) : ViewModel() {

    val appVersion = BuildConfig.VERSION_NAME

    private val _lockEnabled = MutableStateFlow(appLock.enabled)
    val lockEnabled = _lockEnabled.asStateFlow()

    fun setLock(enabled: Boolean) {
        appLock.enabled = enabled
        _lockEnabled.value = enabled
    }
    val builtinKeyCount = KeyDictionary.DEFAULT.size

    sealed interface UpdateState {
        data object Idle : UpdateState
        data object Checking : UpdateState
        data object UpToDate : UpdateState
        data class Available(val info: UpdateChecker.UpdateInfo) : UpdateState
        data class Downloading(val percent: Int) : UpdateState
        data object NeedsPermission : UpdateState
        data class Failed(val message: String) : UpdateState
    }

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update = _update.asStateFlow()

    fun checkUpdate() = viewModelScope.launch {
        _update.value = UpdateState.Checking
        val info = withContext(dispatchers.io) { UpdateChecker.latest(appVersion) }
        _update.value = info?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
    }

    fun install(info: UpdateChecker.UpdateInfo) = viewModelScope.launch {
        if (!installer.canInstall()) { _update.value = UpdateState.NeedsPermission; return@launch }
        _update.value = UpdateState.Downloading(0)
        val outcome = withContext(dispatchers.io) {
            installer.downloadAndInstall(info.apkUrl) { pct -> _update.value = UpdateState.Downloading(pct) }
        }
        _update.value = when (outcome) {
            is ApkInstaller.Outcome.NeedsPermission -> UpdateState.NeedsPermission
            is ApkInstaller.Outcome.Installing -> UpdateState.Idle
            is ApkInstaller.Outcome.Failed -> UpdateState.Failed(outcome.message)
        }
    }

    fun grantInstallPermission() = installer.openInstallPermissionSettings()

    private val _customKeyCount = MutableStateFlow(keyStore.count())
    val customKeyCount = _customKeyCount.asStateFlow()

    private val _keyMessage = MutableStateFlow<String?>(null)
    val keyMessage = _keyMessage.asStateFlow()

    fun importKeys(text: String) = viewModelScope.launch {
        val added = withContext(dispatchers.default) { keyStore.import(text) }
        _customKeyCount.value = keyStore.count()
        _keyMessage.value = strings.get(R.string.keystore_imported, added)
    }

    fun clearKeys() {
        keyStore.clear()
        _customKeyCount.value = 0
        _keyMessage.value = strings.get(R.string.keystore_cleared)
    }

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
