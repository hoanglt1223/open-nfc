package com.opennfc.ui.detail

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.R
import com.opennfc.core.Hex
import com.opennfc.core.MifareAccess
import com.opennfc.core.MifareApplicationDirectory
import com.opennfc.core.MifareLayout
import com.opennfc.core.TagIdentity
import com.opennfc.core.ValueBlock
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.HexDump
import com.opennfc.ui.components.KeyValueRow
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.containerFactory

@Composable
fun CardDetailScreen(container: AppContainer, cardId: Long, onEditDump: (Long) -> Unit, modifier: Modifier = Modifier) {
    val vm: CardDetailViewModel = viewModel(
        factory = containerFactory(container) { CardDetailViewModel(it.cardRepository, cardId) },
    )
    val entity by vm.card.collectAsState()
    val card = entity

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (card == null) {
            Text(stringResource(R.string.loading))
            return@Column
        }
        val scanned = card.toScannedCard()
        SectionCard(card.label) {
            KeyValueRow(stringResource(R.string.label_uid), scanned.uidFormatted)
            KeyValueRow(stringResource(R.string.label_type), card.type.label)
            KeyValueRow(stringResource(R.string.label_tech), card.technologies)
            card.sak?.let { KeyValueRow("SAK", "%02X".format(it)) }
            card.atqaHex?.let { KeyValueRow(stringResource(R.string.label_atqa), it) }
            TagIdentity.manufacturer(scanned.uid)?.let { KeyValueRow(stringResource(R.string.label_manufacturer), it) }
            TagIdentity.model(scanned.sak, scanned.atqa, null)?.let { KeyValueRow(stringResource(R.string.label_chip), it) }
            if (card.sectorCount > 0) KeyValueRow(stringResource(R.string.label_size), stringResource(R.string.size_value, card.sectorCount, card.sizeBytes))
        }

        var category by remember(card.id) { mutableStateOf(card.category) }
        var notes by remember(card.id) { mutableStateOf(card.notes) }
        SectionCard(stringResource(R.string.section_meta)) {
            OutlinedTextField(category, { category = it }, label = { Text(stringResource(R.string.field_category)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.field_notes)) }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { vm.saveMeta(category, notes) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_save_meta)) }
        }

        if (scanned.blocks.any { it != null }) {
            OutlinedButton(onClick = { onEditDump(card.id) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_edit_dump)) }
        }

        if (scanned.sectorKeys.isNotEmpty()) {
            SectionCard(stringResource(R.string.section_keys)) {
                scanned.sectorKeys.forEachIndexed { sector, (a, b) ->
                    KeyValueRow(
                        stringResource(R.string.sector_label, sector),
                        stringResource(R.string.sector_keys_value, a?.let { Hex.toHex(it) } ?: "?", b?.let { Hex.toHex(it) } ?: "?"),
                    )
                    val trailerBlock = MifareLayout.firstBlockOf(sector) + MifareLayout.blocksInSector(sector) - 1
                    scanned.blocks.getOrNull(trailerBlock)?.let { trailer ->
                        MifareAccess.decode(trailer)?.getOrNull(3)?.let { acc ->
                            Text("  trailer: ${acc.description}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        val mad = MifareApplicationDirectory.parse(scanned.blocks)
        if (mad != null && mad.available && mad.entries.any { it.aid != "0000" }) {
            SectionCard(stringResource(R.string.section_mad, mad.version)) {
                mad.entries.filter { it.aid != "0000" }.forEach { e ->
                    KeyValueRow(stringResource(R.string.mad_entry, e.sector), e.label?.let { "${e.aid} · $it" } ?: e.aid)
                }
            }
        }

        val valueBlocks = scanned.blocks.mapIndexedNotNull { i, b ->
            b?.let { ValueBlock.decode(it)?.let { v -> i to v } }
        }
        if (valueBlocks.isNotEmpty()) {
            SectionCard(stringResource(R.string.section_value_blocks)) {
                valueBlocks.forEach { (block, v) ->
                    KeyValueRow(stringResource(R.string.value_block_entry, block), stringResource(R.string.value_block_value, v.value, v.address))
                }
            }
        }

        if (scanned.blocks.any { it != null }) {
            SectionCard(stringResource(R.string.section_dump)) { HexDump(scanned.blocks, Modifier.padding(top = 4.dp)) }
        }
    }
}
