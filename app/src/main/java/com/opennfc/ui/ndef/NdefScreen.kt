package com.opennfc.ui.ndef

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.R
import com.opennfc.di.AppContainer
import com.opennfc.model.NdefRecordSpec
import com.opennfc.ui.components.KeyValueRow
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory
import kotlinx.coroutines.delay

private enum class Kind(val label: String) {
    URL("URL"), TEXT("Text"), TEL("Tel"), EMAIL("Email"),
    SMS("SMS"), WIFI("Wifi"), CONTACT("Contact"), APP("App")
}

@Composable
fun NdefScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val vm: NdefViewModel = viewModel(
        factory = containerFactory(container) { NdefViewModel(it.nfcCoordinator, it.strings) },
    )
    LaunchedEffect(Unit) { vm.activate() }
    val scan by vm.lastScan.collectAsState()
    val staged by vm.staged.collectAsState()
    val banner by vm.banner.collectAsState()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        banner?.let {
            StatusBanner(it.text, isError = it.isError)
            LaunchedEffect(it) { delay(3500); vm.clearBanner() }
        }

        SectionCard(stringResource(R.string.section_ndef_read)) {
            val records = scan?.ndefRecords.orEmpty()
            if (records.isEmpty()) Text(stringResource(R.string.ndef_none), style = MaterialTheme.typography.bodySmall)
            else records.forEach { KeyValueRow(it.kind, it.value) }
            Text(stringResource(R.string.ndef_read_hint), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }

        RecordComposer(onAdd = vm::addRecord)

        SectionCard(stringResource(R.string.ndef_staged, staged.size)) {
            staged.forEach { Text("• ${describe(it)}", style = MaterialTheme.typography.bodySmall) }
            Button(onClick = { vm.armWrite() }, Modifier.fillMaxWidth(), enabled = staged.isNotEmpty()) {
                Text(stringResource(R.string.ndef_write_btn))
            }
            OutlinedButton(onClick = { vm.clear() }, Modifier.fillMaxWidth(), enabled = staged.isNotEmpty()) {
                Text(stringResource(R.string.ndef_clear))
            }
        }

        NtagSection(onSetPassword = vm::armPassword, onReadOnly = vm::armReadOnly)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordComposer(onAdd: (NdefRecordSpec) -> Unit) {
    var kind by remember { mutableStateOf(Kind.URL) }
    var expanded by remember { mutableStateOf(false) }
    val f = remember { mutableMapOf<String, String>() }

    @Composable
    fun field(key: String, label: Int) {
        var v by remember(kind) { mutableStateOf("") }
        OutlinedTextField(
            value = v, onValueChange = { v = it; f[key] = it },
            label = { Text(stringResource(label)) }, modifier = Modifier.fillMaxWidth(), singleLine = key != "body" && key != "message",
        )
    }

    SectionCard(stringResource(R.string.ndef_write_title)) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = kind.label, onValueChange = {}, readOnly = true,
                label = { Text(stringResource(R.string.ndef_type)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                Kind.entries.forEach { k ->
                    DropdownMenuItem(text = { Text(k.label) }, onClick = { kind = k; expanded = false })
                }
            }
        }
        when (kind) {
            Kind.URL -> field("url", R.string.field_url)
            Kind.TEXT -> field("text", R.string.field_body)
            Kind.TEL -> field("phone", R.string.field_phone)
            Kind.EMAIL -> { field("email", R.string.field_email); field("subject", R.string.field_subject); field("body", R.string.field_body) }
            Kind.SMS -> { field("smsnum", R.string.field_sms_number); field("message", R.string.field_message) }
            Kind.WIFI -> { field("ssid", R.string.field_ssid); field("wifipass", R.string.field_wifi_pass) }
            Kind.CONTACT -> { field("name", R.string.field_contact_name); field("phone", R.string.field_phone); field("email", R.string.field_email) }
            Kind.APP -> field("pkg", R.string.field_app_pkg)
        }
        Button(onClick = {
            val spec = when (kind) {
                Kind.URL -> NdefRecordSpec.Url(f["url"].orEmpty())
                Kind.TEXT -> NdefRecordSpec.Text(f["text"].orEmpty())
                Kind.TEL -> NdefRecordSpec.Tel(f["phone"].orEmpty())
                Kind.EMAIL -> NdefRecordSpec.Email(f["email"].orEmpty(), f["subject"].orEmpty(), f["body"].orEmpty())
                Kind.SMS -> NdefRecordSpec.Sms(f["smsnum"].orEmpty(), f["message"].orEmpty())
                Kind.WIFI -> NdefRecordSpec.Wifi(f["ssid"].orEmpty(), f["wifipass"].orEmpty())
                Kind.CONTACT -> NdefRecordSpec.Contact(f["name"].orEmpty(), f["phone"].orEmpty(), f["email"].orEmpty())
                Kind.APP -> NdefRecordSpec.App(f["pkg"].orEmpty())
            }
            onAdd(spec)
        }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ndef_add)) }
    }
}

@Composable
private fun NtagSection(onSetPassword: (String, Boolean) -> Unit, onReadOnly: () -> Unit) {
    var pwd by remember { mutableStateOf("") }
    var readProtect by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.section_ntag)) {
        StatusBanner(stringResource(R.string.ntag_warn), isError = true)
        Text(stringResource(R.string.ntag_desc), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = pwd, onValueChange = { pwd = it },
            label = { Text(stringResource(R.string.field_ntag_pwd)) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.ntag_readprotect), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = readProtect, onCheckedChange = { readProtect = it })
        }
        Button(onClick = { onSetPassword(pwd, readProtect) }, Modifier.fillMaxWidth(), enabled = pwd.isNotBlank()) {
            Text(stringResource(R.string.ntag_set_pwd))
        }
        OutlinedButton(onClick = onReadOnly, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ntag_readonly)) }
    }
}

private fun describe(spec: NdefRecordSpec): String = when (spec) {
    is NdefRecordSpec.Url -> "URL: ${spec.uri}"
    is NdefRecordSpec.Text -> "Text: ${spec.text}"
    is NdefRecordSpec.Tel -> "Tel: ${spec.number}"
    is NdefRecordSpec.Email -> "Email: ${spec.address}"
    is NdefRecordSpec.Sms -> "SMS: ${spec.number}"
    is NdefRecordSpec.Wifi -> "Wifi: ${spec.ssid}"
    is NdefRecordSpec.Contact -> "Contact: ${spec.name}"
    is NdefRecordSpec.App -> "App: ${spec.packageName}"
}
