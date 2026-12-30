package com.opennfc.ui.scan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.R
import com.opennfc.core.Hex
import com.opennfc.core.SecurityAudit
import com.opennfc.di.AppContainer
import com.opennfc.model.ScannedCard
import com.opennfc.ui.components.HexDump
import com.opennfc.ui.components.KeyValueRow
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory
import kotlinx.coroutines.delay

@Composable
fun ScanScreen(container: AppContainer, nfcAvailable: Boolean, modifier: Modifier = Modifier) {
    val vm: ScanViewModel = viewModel(
        factory = containerFactory(container) { ScanViewModel(it.cardRepository, it.nfcCoordinator, it.strings) },
    )
    LaunchedEffect(Unit) { vm.activate() }

    val card by vm.lastScan.collectAsState()
    val banner by vm.banner.collectAsState()
    val savedMatch by vm.savedMatch.collectAsState()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!nfcAvailable) StatusBanner(stringResource(R.string.no_nfc), isError = true)

        banner?.let {
            StatusBanner(it.text, isError = it.isError)
            LaunchedEffect(it) { delay(3000); vm.clearBanner() }
        }

        if (card == null) {
            ScanPrompt(nfcAvailable)
        } else {
            AnimatedVisibility(visible = true, enter = fadeIn() + expandVertically()) {
                ScanResult(card!!, savedMatch, onSave = { label -> vm.save(card!!, label) })
            }
        }
    }
}

@Composable
private fun ScanPrompt(nfcAvailable: Boolean) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val a by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "alpha",
    )
    val s by pulse.animateFloat(
        initialValue = 0.9f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "scale",
    )
    Column(
        Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(96.dp).alpha(if (nfcAvailable) a else 0.3f).scale(if (nfcAvailable) s else 1f)) {
            Icon(
                Icons.Filled.Contactless, contentDescription = null,
                modifier = Modifier.fillMaxSize(), tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            stringResource(if (nfcAvailable) R.string.scan_hint else R.string.no_nfc),
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScanResult(card: ScannedCard, savedMatch: ScanViewModel.SavedMatch?, onSave: (String) -> Unit) {
    var label by remember(card.scannedAt) { mutableStateOf("") }
    var showDump by remember(card.scannedAt) { mutableStateOf(false) }
    val report = remember(card.scannedAt) { SecurityAudit.audit(card) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionCard(card.cardType.label) {
        savedMatch?.let {
            val suffix = if (it.identical) " " + stringResource(R.string.match_identical) else ""
            KeyValueRow(stringResource(R.string.match_saved), it.label + suffix)
        }
        KeyValueRow(stringResource(R.string.label_uid), card.uidFormatted)
        KeyValueRow(stringResource(R.string.label_tech), card.technologies.joinToString(", "))
        card.sak?.let {
            KeyValueRow(stringResource(R.string.label_sak_atqa), "%02X / %s".format(it, card.atqa?.let { a -> Hex.toHex(a) } ?: "-"))
        }
        if (card.sectorCount > 0) {
            val opened = card.sectorKeys.count { it.first != null || it.second != null }
            KeyValueRow(stringResource(R.string.label_sectors_opened), stringResource(R.string.sectors_value, opened, card.sectorCount, card.sizeBytes))
        }
        card.manufacturer?.let { KeyValueRow(stringResource(R.string.label_manufacturer), it) }
        card.chipModel?.let { KeyValueRow(stringResource(R.string.label_chip), it) }
        card.ndefWritable?.let { w ->
            val label = stringResource(if (w) R.string.writable_yes else R.string.writable_no)
            KeyValueRow(stringResource(R.string.label_ndef), stringResource(R.string.ndef_capacity, card.ndefCurrentSize, card.ndefMaxSize, label))
        }
        card.ndefRecords.forEach { KeyValueRow(it.kind, it.value) }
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

        if (card.desfireVersion != null || card.desfireApplications.isNotEmpty()) {
            SectionCard(stringResource(R.string.sec_desfire_title)) {
                card.desfireVersion?.let { KeyValueRow(stringResource(R.string.sec_desfire_version), it) }
                if (card.desfireApplications.isEmpty()) {
                    KeyValueRow(stringResource(R.string.sec_desfire_apps), stringResource(R.string.sec_desfire_none))
                } else {
                    card.desfireApplications.forEach { KeyValueRow(stringResource(R.string.sec_desfire_app), it) }
                }
            }
        }

        SectionCard(stringResource(R.string.sec_security_title)) {
            report.findings.forEach { FindingRow(it) }
        }
    }
}

@Composable
private fun FindingRow(finding: SecurityAudit.Finding) {
    val color = when (finding.level) {
        SecurityAudit.Level.BAD -> MaterialTheme.colorScheme.error
        SecurityAudit.Level.WARN -> Color(0xFFFFA000)
        SecurityAudit.Level.GOOD -> MaterialTheme.colorScheme.primary
    }
    Text(finding.message, style = MaterialTheme.typography.bodyMedium, color = color)
}
