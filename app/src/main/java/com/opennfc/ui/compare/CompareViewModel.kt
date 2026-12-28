package com.opennfc.ui.compare

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.core.DumpDiff
import com.opennfc.data.CardEntity
import com.opennfc.data.CardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CompareViewModel(private val repository: CardRepository) : ViewModel() {

    val cards = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _a = MutableStateFlow<CardEntity?>(null)
    val a = _a.asStateFlow()
    private val _b = MutableStateFlow<CardEntity?>(null)
    val b = _b.asStateFlow()

    private val _result = MutableStateFlow<DumpDiff.Result?>(null)
    val result = _result.asStateFlow()

    fun pickA(card: CardEntity) { _a.value = card; recompute() }
    fun pickB(card: CardEntity) { _b.value = card; recompute() }

    private fun recompute() = viewModelScope.launch {
        val ca = _a.value?.toScannedCard() ?: return@launch
        val cb = _b.value?.toScannedCard() ?: return@launch
        _result.value = DumpDiff.compare(ca.blocks, cb.blocks)
    }
}
