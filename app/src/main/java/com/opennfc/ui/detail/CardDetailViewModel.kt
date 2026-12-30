package com.opennfc.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opennfc.data.CardEntity
import com.opennfc.data.CardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CardDetailViewModel(
    private val repository: CardRepository,
    private val cardId: Long,
) : ViewModel() {

    private val _card = MutableStateFlow<CardEntity?>(null)
    val card = _card.asStateFlow()

    init { reload() }

    fun reload() = viewModelScope.launch { _card.value = repository.get(cardId) }

    fun saveMeta(category: String, notes: String) = viewModelScope.launch {
        repository.setMeta(cardId, category, notes)
        reload()
    }
}
