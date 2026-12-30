package com.opennfc.ui.hexeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.opennfc.R
import com.opennfc.core.MifareLayout
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun HexEditorScreen(container: AppContainer, cardId: Long, modifier: Modifier = Modifier) {
    val vm: HexEditorViewModel = viewModel(
        factory = containerFactory(container) { HexEditorViewModel(it.cardRepository, it.strings, cardId) },
    )
    val label by vm.label.collectAsState()
    val blocks by vm.blocks.collectAsState()
    val message by vm.message.collectAsState()

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.hex_title, label), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.hex_hint), style = MaterialTheme.typography.bodySmall)
        message?.let {
            StatusBanner(it.text, isError = it.isError)
            LaunchedEffect(it) { kotlinx.coroutines.delay(2500); vm.clearMessage() }
        }
        Button(onClick = { vm.save() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.hex_save)) }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(blocks) { index, hex ->
                val trailer = runCatching { MifareLayout.isTrailer(index) }.getOrDefault(false)
                OutlinedTextField(
                    value = hex,
                    onValueChange = { vm.edit(index, it) },
                    label = { Text(stringResource(R.string.hex_block, index) + if (trailer) " · trailer" else "") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = hex.isNotEmpty() && hex.length != 32,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                )
            }
        }
    }
}
