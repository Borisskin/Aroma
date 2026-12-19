package app.aroma.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.SettingsRepository
import app.aroma.data.settings.pinning
import app.aroma.data.settings.removing
import app.aroma.data.settings.restoring
import app.aroma.data.settings.sameAs
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomePinEvent {
    data object Pinned : HomePinEvent

    /** [index] is where [block] stood, for putting it back. */
    data class Unpinned(val block: HomeBlock, val index: Int) : HomePinEvent
}

/** Whether a cookbook or the saved recipes have a section on Home, and putting them there or taking them off. */
class HomePinViewModel(private val settings: SettingsRepository) : ViewModel() {
    /** Null until read. */
    val home: StateFlow<List<HomeBlock>?> =
        settings.settings.map { it.home }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), null)

    private val outbox = Channel<HomePinEvent>(Channel.BUFFERED)
    val events: Flow<HomePinEvent> = outbox.receiveAsFlow()

    /** Pinned, the section stands where Home is seen first. */
    fun toggle(kind: HomeKind, source: String?) {
        viewModelScope.launch {
            val home = settings.settings.first().home
            val index = home.indexOfFirst { it.sameAs(kind, source) }
            if (index < 0) {
                settings.changeHome { it.pinning(kind, source) }
                outbox.send(HomePinEvent.Pinned)
            } else {
                settings.changeHome { it.removing(home[index].id) }
                outbox.send(HomePinEvent.Unpinned(home[index], index))
            }
        }
    }

    fun restore(block: HomeBlock, index: Int) = viewModelScope.launch { settings.changeHome { it.restoring(block, index) } }

    private companion object {
        /** Keeps reading through a turn of the device. */
        const val STOP_AFTER_MILLIS = 5_000L
    }
}
