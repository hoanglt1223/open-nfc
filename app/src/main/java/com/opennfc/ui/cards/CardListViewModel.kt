package com.opennfc.ui.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.StringResolver
import com.opennfc.data.CardEntity
import com.opennfc.data.CardRepository
import com.opennfc.io.DumpFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardListViewModel(
    private val repository: CardRepository,
    private val strings: StringResolver,
) : ViewModel() {

    data class ExportRequest(val bytes: ByteArray, val filename: String, val mime: String)

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val cards = _query
        .flatMapLatest { repository.search(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) { _query.value = q }

    private val _export = MutableStateFlow<ExportRequest?>(null)
    val export = _export.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun delete(card: CardEntity) = viewModelScope.launch { repository.delete(card) }

    fun rename(card: CardEntity, label: String) = viewModelScope.launch { repository.rename(card.id, label) }

    fun prepareExport(card: CardEntity, format: DumpFormat) = viewModelScope.launch {
        val bytes = repository.export(card.id, format) ?: return@launch
        val safe = card.label.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { card.uidHex }
        _export.value = ExportRequest(bytes, "$safe.${format.extension}", format.mime)
    }

    fun exportConsumed() { _export.value = null }

    fun import(bytes: ByteArray, filename: String) = viewModelScope.launch {
        val format = DumpFormat.fromExtension(filename.substringAfterLast('.', ""))
            ?: DumpFormat.JSON
        val label = filename.substringBeforeLast('.').ifBlank { "imported" }
        val id = repository.import(bytes, format, label)
        _message.value = strings.get(R.string.import_msg, id, format.label)
    }

    fun clearMessage() { _message.value = null }
}
