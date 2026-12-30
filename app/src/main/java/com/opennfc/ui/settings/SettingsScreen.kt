package com.opennfc.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.BuildConfig
import com.opennfc.R
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.KeyValueRow
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun SettingsScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val vm: SettingsViewModel = viewModel(
        factory = containerFactory(container) { SettingsViewModel(it.dispatchers, it.strings, it.customKeyStore, it.apkInstaller, it.appLock) },
    )
    val context = LocalContext.current
    val updateState by vm.update.collectAsState()
    val lockEnabled by vm.lockEnabled.collectAsState()
    val biometricReady = remember {
        androidx.biometric.BiometricManager.from(context).canAuthenticate(
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        ) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
    }
    val rootSupported by vm.rootSupported.collectAsState()
    val log by vm.log.collectAsState()
    val busy by vm.busy.collectAsState()
    val customKeyCount by vm.customKeyCount.collectAsState()
    val keyMessage by vm.keyMessage.collectAsState()
    var uid by remember { mutableStateOf("") }

    val importKeys = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uriValue ->
        if (uriValue != null) {
            val text = context.contentResolver.openInputStream(uriValue)?.use { it.readBytes().decodeToString() }
            if (text != null) vm.importKeys(text)
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(stringResource(R.string.app_name)) {
            KeyValueRow(stringResource(R.string.label_version), BuildConfig.VERSION_NAME)
            Text(stringResource(R.string.about_desc), style = MaterialTheme.typography.bodySmall)
        }

        SectionCard(stringResource(R.string.section_update)) {
            when (val s = updateState) {
                is SettingsViewModel.UpdateState.Checking -> Text(stringResource(R.string.update_checking))
                is SettingsViewModel.UpdateState.UpToDate -> Text(stringResource(R.string.update_uptodate))
                is SettingsViewModel.UpdateState.Available -> {
                    Text(stringResource(R.string.update_available, s.info.version), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { vm.install(s.info) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_download_install)) }
                }
                is SettingsViewModel.UpdateState.Downloading ->
                    Text(stringResource(R.string.update_downloading, s.percent))
                is SettingsViewModel.UpdateState.NeedsPermission -> {
                    Text(stringResource(R.string.update_needs_permission), color = MaterialTheme.colorScheme.error)
                    Button(onClick = { vm.grantInstallPermission() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_grant_install)) }
                }
                is SettingsViewModel.UpdateState.Failed ->
                    Text(stringResource(R.string.update_failed, s.message), color = MaterialTheme.colorScheme.error)
                else -> Unit
            }
            if (updateState !is SettingsViewModel.UpdateState.Downloading) {
                OutlinedButton(onClick = { vm.checkUpdate() }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.btn_check_update))
                }
            }
        }

        SectionCard(stringResource(R.string.section_lock)) {
            if (!biometricReady) {
                Text(stringResource(R.string.lock_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.lock_toggle), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = lockEnabled, onCheckedChange = { vm.setLock(it) }, enabled = biometricReady)
            }
        }

        SectionCard(stringResource(R.string.section_keystore)) {
            Text(stringResource(R.string.keystore_desc), style = MaterialTheme.typography.bodySmall)
            KeyValueRow(stringResource(R.string.keystore_builtin), vm.builtinKeyCount.toString())
            KeyValueRow(stringResource(R.string.keystore_count), customKeyCount.toString())
            Button(onClick = { importKeys.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = !busy) {
                Text(stringResource(R.string.btn_import_keys))
            }
            OutlinedButton(onClick = { vm.clearKeys() }, Modifier.fillMaxWidth(), enabled = customKeyCount > 0) {
                Text(stringResource(R.string.btn_clear_keys))
            }
            keyMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }

        SectionCard(stringResource(R.string.section_root)) {
            StatusBanner(stringResource(R.string.root_warning), isError = true)
            Button(onClick = { vm.checkRoot() }, Modifier.fillMaxWidth(), enabled = !busy) {
                Text(stringResource(R.string.btn_check_root))
            }
            rootSupported?.let {
                KeyValueRow(stringResource(R.string.label_support), stringResource(if (it) R.string.yes else R.string.no))
            }
            OutlinedTextField(
                value = uid, onValueChange = { uid = it },
                label = { Text(stringResource(R.string.field_target_uid)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Button(onClick = { vm.applyUid(uid) }, Modifier.fillMaxWidth(), enabled = !busy && uid.isNotBlank()) {
                Text(stringResource(R.string.btn_apply_uid))
            }
            OutlinedButton(onClick = { vm.restore() }, Modifier.fillMaxWidth(), enabled = !busy) {
                Text(stringResource(R.string.btn_restore_config))
            }
            log?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
        }
    }
}
