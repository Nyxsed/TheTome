package ru.nyxsed.thetome.features.journal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.nyxsed.thetome.core.domain.usecase.LoadGameStateUseCase
import javax.inject.Inject

@HiltViewModel
class JournalViewModel @Inject constructor(loadGame: LoadGameStateUseCase) : ViewModel() {
    val entries = flow { emitAll(loadGame()) }
        .map { it?.journal.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
}
