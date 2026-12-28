package com.opennfc.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.R
import com.opennfc.core.Hex
import com.opennfc.core.MifareAccess
import com.opennfc.core.MifareLayout
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.HexDump
import com.opennfc.ui.components.KeyValueRow
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.containerFactory

@Composable
fun CardDetailScreen(container: AppContainer, cardId: Long, modifier: Modifier = Modifier) {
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
            if (card.sectorCount > 0) KeyValueRow(stringResource(R.string.label_size), stringResource(R.string.size_value, card.sectorCount, card.sizeBytes))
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

        if (scanned.blocks.any { it != null }) {
            SectionCard(stringResource(R.string.section_dump)) { HexDump(scanned.blocks, Modifier.padding(top = 4.dp)) }
        }
    }
}
