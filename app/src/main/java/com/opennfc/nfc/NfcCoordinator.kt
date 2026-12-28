package com.opennfc.nfc

import android.nfc.Tag
import com.opennfc.core.AppDispatchers
import com.opennfc.data.CardRepository
import com.opennfc.model.ScannedCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single entry point for every tapped [Tag]. The active screen sets a [Mode];
 * when a tag arrives the coordinator performs the matching hardware operation on
 * an IO thread and publishes the result, so NFC work never blocks the UI.
 */
class NfcCoordinator(
    private val repository: CardRepository,
    private val customKeyStore: CustomKeyStore,
    private val dispatchers: AppDispatchers = AppDispatchers(),
) {
    sealed interface Mode {
        data object Scan : Mode
        data class WriteTag(val cardId: Long) : Mode
        data class CloneMagic(val cardId: Long) : Mode
    }

    sealed interface Event {
        data class Scanned(val card: ScannedCard) : Event
        data class Written(val result: TagWriter.Result) : Event
        data class Cloned(val result: MagicCardWriter.Result) : Event
        data class Error(val message: String) : Event
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    private val _mode = MutableStateFlow<Mode>(Mode.Scan)
    private val _lastScan = MutableStateFlow<ScannedCard?>(null)
    val lastScan = _lastScan.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun setMode(mode: Mode) { _mode.value = mode }

    fun onTag(tag: Tag) {
        scope.launch(dispatchers.io) {
            runCatching { handle(tag) }
                .onFailure { _events.emit(Event.Error(it.message ?: "Tag read error")) }
        }
    }

    private suspend fun handle(tag: Tag) {
        when (val mode = _mode.value) {
            is Mode.Scan -> {
                val card = NfcReader.read(tag, KeyDictionary.merged(customKeyStore.keys()))
                _lastScan.value = card
                _events.emit(Event.Scanned(card))
            }
            is Mode.WriteTag -> {
                val card = repository.get(mode.cardId)?.toScannedCard()
                    ?: return _events.emit(Event.Error("Saved card not found"))
                _events.emit(Event.Written(TagWriter.write(tag, card)))
            }
            is Mode.CloneMagic -> {
                val card = repository.get(mode.cardId)?.toScannedCard()
                    ?: return _events.emit(Event.Error("Saved card not found"))
                _events.emit(Event.Cloned(MagicCardWriter.clone(tag, card)))
            }
        }
    }
}
