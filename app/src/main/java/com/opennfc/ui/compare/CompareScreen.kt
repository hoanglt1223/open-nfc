package com.opennfc.ui.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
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
import com.opennfc.data.CardEntity
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun CompareScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val vm: CompareViewModel = viewModel(
        factory = containerFactory(container) { CompareViewModel(it.cardRepository) },
    )
    val cards by vm.cards.collectAsState()
    val a by vm.a.collectAsState()
    val b by vm.b.collectAsState()
    val result by vm.result.collectAsState()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.compare_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.compare_pick_hint), style = MaterialTheme.typography.bodySmall)

        CardPicker(stringResource(R.string.compare_pick_a), a, cards, vm::pickA)
        CardPicker(stringResource(R.string.compare_pick_b), b, cards, vm::pickB)

        result?.let { r ->
            if (r.identical) {
                StatusBanner(stringResource(R.string.compare_identical))
            } else {
                StatusBanner(stringResource(R.string.compare_summary, r.changedBlocks, r.changedBytes), isError = true)
                r.diffs.forEach { d ->
                    SectionCard(stringResource(R.string.compare_block, d.block)) {
                        Text("A: ${d.old?.let { Hex.toHex(it, " ") } ?: "--"}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        Text("B: ${d.new?.let { Hex.toHex(it, " ") } ?: "--"}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        if (d.changedBytes.isNotEmpty()) {
                            Text("Δ byte: ${d.changedBytes.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardPicker(label: String, selected: CardEntity?, cards: List<CardEntity>, onPick: (CardEntity) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.let { "${it.label} (${it.uidHex})" } ?: "", onValueChange = {}, readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            cards.forEach { c ->
                DropdownMenuItem(text = { Text("${c.label} (${c.uidHex})") }, onClick = { onPick(c); expanded = false })
            }
        }
    }
}
