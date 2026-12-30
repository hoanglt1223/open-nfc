package com.opennfc.ui.cards

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.opennfc.R
import com.opennfc.data.CardEntity
import com.opennfc.di.AppContainer
import com.opennfc.io.DumpFormat
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun CardListScreen(
    container: AppContainer,
    onOpenDetail: (Long) -> Unit,
    onWrite: (Long) -> Unit,
    onCompare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: CardListViewModel = viewModel(
        factory = containerFactory(container) { CardListViewModel(it.cardRepository, it.strings) },
    )
    val context = LocalContext.current
    val cards by vm.cards.collectAsState()
    val query by vm.query.collectAsState()
    val export by vm.export.collectAsState()
    val message by vm.message.collectAsState()

    val createDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val data = export
        if (uri != null && data != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(data.bytes) }
        }
        vm.exportConsumed()
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "import.json"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) vm.import(bytes, name)
        }
    }

    androidx.compose.runtime.LaunchedEffect(export) { export?.let { createDoc.launch(it.filename) } }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.cards_title, cards.size), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (cards.size >= 2) OutlinedButton(onClick = onCompare) { Text(stringResource(R.string.btn_compare)) }
                OutlinedButton(onClick = { openDoc.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.btn_import)) }
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { vm.setQuery(it) },
            label = { Text(stringResource(R.string.search_hint)) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        message?.let { StatusBanner(it); androidx.compose.runtime.LaunchedEffect(it) { vm.clearMessage() } }

        if (cards.isEmpty()) {
            SectionCard(stringResource(R.string.cards_empty_title)) { Text(stringResource(R.string.cards_empty_body)) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cards, key = { it.id }) { card ->
                    CardRow(
                        card = card,
                        onDetail = { onOpenDetail(card.id) },
                        onWrite = { onWrite(card.id) },
                        onExport = { vm.prepareExport(card, it) },
                        onDelete = { vm.delete(card) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CardRow(
    card: CardEntity,
    onDetail: () -> Unit,
    onWrite: () -> Unit,
    onExport: (DumpFormat) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    SectionCard(if (card.category.isBlank()) card.label else "${card.label}  ·  ${card.category}") {
        Text("${card.type.label}  •  ${card.uidHex}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onDetail) { Text(stringResource(R.string.btn_detail)) }
            TextButton(onClick = onWrite) { Text(stringResource(R.string.btn_write_clone)) }
            TextButton(onClick = { menu = true }) { Text(stringResource(R.string.btn_export)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DumpFormat.entries.forEach { fmt ->
                    DropdownMenuItem(text = { Text(fmt.label) }, onClick = { menu = false; onExport(fmt) })
                }
            }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.btn_delete)) }
        }
    }
}
