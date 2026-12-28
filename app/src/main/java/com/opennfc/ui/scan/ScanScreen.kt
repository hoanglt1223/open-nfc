package com.opennfc.ui.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.opennfc.core.Hex
import com.opennfc.di.AppContainer
import com.opennfc.model.ScannedCard
import com.opennfc.ui.components.HexDump
import com.opennfc.ui.components.KeyValueRow
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun ScanScreen(container: AppContainer, nfcAvailable: Boolean, modifier: Modifier = Modifier) {
    val vm: ScanViewModel = viewModel(
        factory = containerFactory(container) { ScanViewModel(it.cardRepository, it.nfcCoordinator, it.strings) },
    )
    LaunchedEffect(Unit) { vm.activate() }

    val card by vm.lastScan.collectAsState()
    val message by vm.message.collectAsState()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!nfcAvailable) StatusBanner(stringResource(R.string.no_nfc), isError = true)
        else Text(stringResource(R.string.scan_hint), style = MaterialTheme.typography.bodyMedium)

        message?.let { StatusBanner(it); LaunchedEffect(it) { vm.clearMessage() } }

        card?.let { ScanResult(it, onSave = { label -> vm.save(it, label) }) }
            ?: SectionCard(stringResource(R.string.scan_empty_title)) { Text(stringResource(R.string.scan_empty_body)) }
    }
}

@Composable
private fun ScanResult(card: ScannedCard, onSave: (String) -> Unit) {
    var label by remember(card.scannedAt) { mutableStateOf("") }
    var showDump by remember(card.scannedAt) { mutableStateOf(false) }

    SectionCard(card.cardType.label) {
        KeyValueRow(stringResource(R.string.label_uid), card.uidFormatted)
        KeyValueRow(stringResource(R.string.label_tech), card.technologies.joinToString(", "))
        card.sak?.let {
            KeyValueRow(stringResource(R.string.label_sak_atqa), "%02X / %s".format(it, card.atqa?.let { a -> Hex.toHex(a) } ?: "-"))
        }
        if (card.sectorCount > 0) {
            val opened = card.sectorKeys.count { it.first != null || it.second != null }
            KeyValueRow(stringResource(R.string.label_sectors_opened), stringResource(R.string.sectors_value, opened, card.sectorCount, card.sizeBytes))
        }
        OutlinedTextField(
            value = label, onValueChange = { label = it },
            label = { Text(stringResource(R.string.field_card_name)) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        Button(onClick = { onSave(label) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_save)) }
        if (card.blocks.any { it != null }) {
            OutlinedButton(onClick = { showDump = !showDump }, Modifier.fillMaxWidth()) {
                Text(stringResource(if (showDump) R.string.btn_hide_dump else R.string.btn_show_dump))
            }
            if (showDump) HexDump(card.blocks)
        }
    }
}
