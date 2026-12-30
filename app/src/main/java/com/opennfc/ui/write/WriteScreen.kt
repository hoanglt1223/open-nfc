package com.opennfc.ui.write

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.opennfc.di.AppContainer
import com.opennfc.ui.components.SectionCard
import com.opennfc.ui.components.StatusBanner
import com.opennfc.ui.containerFactory

@Composable
fun WriteScreen(container: AppContainer, cardId: Long, modifier: Modifier = Modifier) {
    val vm: WriteViewModel = viewModel(
        factory = containerFactory(container) { WriteViewModel(it.cardRepository, it.nfcCoordinator, it.strings, cardId) },
    )
    val card by vm.card.collectAsState()
    val status by vm.status.collectAsState()

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(card?.label ?: stringResource(R.string.loading)) {
            card?.let {
                Text("${it.type.label}  •  ${it.uidHex}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        }

        SectionCard(stringResource(R.string.section_write_tag)) {
            Text(stringResource(R.string.write_tag_desc), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { vm.armWrite() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_prepare_write)) }
        }

        SectionCard(stringResource(R.string.section_clone)) {
            Text(stringResource(R.string.clone_desc), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { vm.armClone() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_prepare_clone)) }
        }

        SectionCard(stringResource(R.string.section_verify)) {
            Text(stringResource(R.string.verify_desc), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { vm.armVerify() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_verify)) }
        }

        status?.let { StatusBanner(it.text, isError = it.isError) }
    }
}
