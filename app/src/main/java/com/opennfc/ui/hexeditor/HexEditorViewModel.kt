package com.opennfc.ui.hexeditor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.R
import com.opennfc.core.Hex
import com.opennfc.core.StringResolver
import com.opennfc.data.CardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Edits the raw block dump of a saved card, then writes it back to the library. */
class HexEditorViewModel(
    private val repository: CardRepository,
    private val strings: StringResolver,
    private val cardId: Long,
) : ViewModel() {

    private val _label = MutableStateFlow("")
    val label = _label.asStateFlow()

    /** One editable hex string per block ("" = unread/empty block). */
    private val _blocks = MutableStateFlow<List<String>>(emptyList())
    val blocks = _blocks.asStateFlow()

    data class Msg(val text: String, val isError: Boolean)

    private val _message = MutableStateFlow<Msg?>(null)
    val message = _message.asStateFlow()

    init {
        viewModelScope.launch {
            val card = repository.get(cardId) ?: return@launch
            _label.value = card.label
            _blocks.value = card.toScannedCard().blocks.map { it?.let { b -> Hex.toHex(b) } ?: "" }
        }
    }

    fun edit(index: Int, hex: String) {
        _blocks.value = _blocks.value.toMutableList().also { it[index] = hex.uppercase().filter { c -> c.isLetterOrDigit() } }
    }

    fun save() {
        val invalid = _blocks.value.withIndex().firstOrNull { (_, h) -> h.isNotEmpty() && (h.length != 32 || !h.all { c -> c in "0123456789ABCDEF" }) }
        if (invalid != null) {
            _message.value = Msg(strings.get(R.string.hex_invalid, invalid.index), true)
            return
        }
        viewModelScope.launch {
            repository.setBlocks(cardId, _blocks.value.map { if (it.isEmpty()) null else Hex.toBytes(it) })
            _message.value = Msg(strings.get(R.string.hex_saved), false)
        }
    }

    fun clearMessage() { _message.value = null }
}
