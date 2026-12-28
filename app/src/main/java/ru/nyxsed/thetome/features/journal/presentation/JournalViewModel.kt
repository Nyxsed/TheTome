package ru.nyxsed.thetome.features.journal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.nyxsed.thetome.core.domain.models.JournalEntry
import ru.nyxsed.thetome.core.domain.models.NightAction
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.usecase.LoadGameStateUseCase
import javax.inject.Inject

data class JournalUi(
    val entries: List<JournalEntry> = emptyList(),
    val nightActions: List<NightAction> = emptyList(),
    val players: List<Player> = emptyList(),
)

@HiltViewModel
class JournalViewModel @Inject constructor(loadGame: LoadGameStateUseCase) : ViewModel() {
    val state = flow { emitAll(loadGame()) }
        .map { game ->
            JournalUi(
                entries = game?.journal.orEmpty(),
                nightActions = game?.nightActions.orEmpty(),
                players = game?.players.orEmpty(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, JournalUi())
}
