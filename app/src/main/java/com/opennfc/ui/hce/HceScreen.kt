package com.opennfc.ui.hce

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.R
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun HceScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val vm: HceViewModel = viewModel(
        factory = containerFactory(container) { HceViewModel(it.hcePayloadStore) },
    )
    val enabled by vm.enabled.collectAsState()
    val label by vm.label.collectAsState()
    var text by remember { mutableStateOf("") }
    var uri by remember { mutableStateOf("") }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatusBanner(stringResource(R.string.hce_warning), isError = false)

        SectionCard(stringResource(R.string.section_emulate)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.switch_enable), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = enabled, onCheckedChange = { vm.setEnabled(it) })
            }
            Text(stringResource(R.string.playing_fmt, label), style = MaterialTheme.typography.bodySmall)
        }

        SectionCard(stringResource(R.string.section_ndef)) {
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.field_text)) }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { vm.setText(text) }, Modifier.fillMaxWidth(), enabled = text.isNotBlank()) { Text(stringResource(R.string.btn_set_text)) }
            OutlinedTextField(value = uri, onValueChange = { uri = it }, label = { Text(stringResource(R.string.field_uri)) }, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { vm.setUri(uri) }, Modifier.fillMaxWidth(), enabled = uri.isNotBlank()) { Text(stringResource(R.string.btn_set_uri)) }
        }
    }
}
