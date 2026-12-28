package com.opennfc.ui.hce

import androidx.lifecycle.ViewModel
import com.opennfc.nfc.hce.HcePayloadStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class HceViewModel(private val store: HcePayloadStore) : ViewModel() {

    private val _enabled = MutableStateFlow(store.enabled)
    val enabled = _enabled.asStateFlow()

    private val _label = MutableStateFlow(store.label())
    val label = _label.asStateFlow()

    fun setEnabled(value: Boolean) {
        store.enabled = value
        _enabled.value = value
    }

    fun setText(text: String) {
        store.setText(text)
        store.setLabel("Text: $text")
        _label.value = "Text: $text"
    }

    fun setUri(uri: String) {
        store.setUri(uri)
        store.setLabel("URI: $uri")
        _label.value = "URI: $uri"
    }
}
