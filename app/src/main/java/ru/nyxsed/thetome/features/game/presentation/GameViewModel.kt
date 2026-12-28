package ru.nyxsed.thetome.features.game.presentation

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nyxsed.thetome.core.domain.gameend.GameEndReminder
import ru.nyxsed.thetome.core.domain.gameend.GameEndRules
import ru.nyxsed.thetome.core.domain.models.*
import ru.nyxsed.thetome.core.domain.online.OnlineSession
import ru.nyxsed.thetome.core.domain.repository.AppSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import ru.nyxsed.thetome.features.game.presentation.components.DayTimerUi
import ru.nyxsed.thetome.core.domain.undo.UndoAction
import ru.nyxsed.thetome.core.domain.undo.UndoEntry
import ru.nyxsed.thetome.core.domain.undo.UndoHistory
import ru.nyxsed.thetome.features.deal.presentation.OnlineProblem
import ru.nyxsed.thetome.features.deal.presentation.onlineNotice
import ru.nyxsed.thetome.core.domain.usecase.GenerateQrUseCase
import ru.nyxsed.thetome.core.domain.usecase.GetActionListUseCase
import ru.nyxsed.thetome.core.domain.usecase.LoadGameStateUseCase
import ru.nyxsed.thetome.core.domain.usecase.RoleDistributionUseCase
import ru.nyxsed.thetome.core.domain.usecase.SaveGameStateUseCase
import ru.nyxsed.thetome.core.domain.voting.VotingDraft
import ru.nyxsed.thetome.core.domain.voting.VotingRules
import javax.inject.Inject

@HiltViewModel
class GameViewModel @Inject constructor(
    private val loadGameUseCase: LoadGameStateUseCase,
    private val saveGameStateUseCase: SaveGameStateUseCase,
    private val generateQrUseCase: GenerateQrUseCase,
    private val roleDistributionUseCase: RoleDistributionUseCase,
    private val getActionList: GetActionListUseCase,
    private val undoHistory: UndoHistory,
    onlineSession: OnlineSession,
    roleCards: RoleCardFactory,
    appSettings: AppSettingsRepository,
) : ViewModel() {

    val showStoryteller: StateFlow<Boolean> = appSettings.showStoryteller
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    val _state = MutableStateFlow(GameState(null))
    val state = _state.asStateFlow()

    private val dayLength: StateFlow<Long> = appSettings.dayTimerMinutes
        .map { it * 60_000L }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DayTimer.DEFAULT_MINUTES * 60_000L)

    private val _timer = MutableStateFlow(DayTimer())

    /** The timer of the current day. Not saved. */
    val dayTimer: StateFlow<DayTimerUi> = combine(_timer, _state, dayLength) { timer, game, length ->
        DayTimerUi(timer.forDay(game.gameId, game.currentDay), length)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DayTimerUi(DayTimer(), dayLength.value))

    /** Shown over an online game: a lost connection or roles the players don't have yet. */
    val onlineNotice: StateFlow<OnlineProblem?> = combine(_state, onlineSession.state) { game, online ->
        if (game.isOnline) onlineNotice(game.players.orEmpty(), online, roleCards::card) else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** The action the undo button takes back, null hides the button. */
    val undoEntry: StateFlow<UndoEntry?> = combine(_state, undoHistory.entries) { game, entries ->
        undoHistory.last(game, entries)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private val _hiddenGameEnd = MutableStateFlow<Set<Pair<Long, GameEndReminder>>>(emptySet())

    /** The signs that the game may be over, without those the storyteller has hidden. */
    val gameEnd: StateFlow<List<GameEndReminder>> = combine(_state, _hiddenGameEnd) { game, hidden ->
        GameEndRules.reminders(game).filterNot { game.gameId to it in hidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    private val _voting = MutableStateFlow<VotingDraft?>(null)

    /** The nomination being marked on the table, null outside the voting mode. Not saved. */
    val voting: StateFlow<VotingDraft?> = _voting.asStateFlow()

    init {
        // the timer never runs outside of the day
        viewModelScope.launch {
            _state.map { it.currentPhase }.distinctUntilChanged().collect { phase ->
                if (phase != GamePhase.DAY) _timer.update { it.pause(SystemClock.elapsedRealtime()) }
            }
        }
        viewModelScope.launch {
            loadGameUseCase().collect { loadedGame ->
                loadedGame?.let { game ->
                    _state.value = game
                    val actions = getActionList(game)
                    val current = actions.getOrNull(game.actionIndex)
                    _state.update { it.copy(currentAction = current, actions = actions) }

                    val fabled = if (_state.value.fabled == null) Player(id = 666, name = null, role = null) else _state.value.fabled
                    _state.update { it.copy(fabled = fabled) }
                }
            }
        }
    }


    fun saveGameState(isUndo: Boolean = false) {
        viewModelScope.launch {
            saveGameStateUseCase(_state.value, isUndo)
        }
    }


    /** Every change that can be undone goes through here. */
    private fun change(action: UndoAction, player: Player? = null, transform: (GameState) -> GameState) {
        // any change of the game may move the seats under an unfinished vote
        _voting.value = null
        val before = _state.value
        _state.update(transform)
        undoHistory.record(action, player, before, _state.value)
        saveGameState()
    }


    fun undo() {
        _voting.value = null
        _state.value = undoHistory.undo(_state.value) ?: return
        // the hints depend on who is alive and which roles are in play
        updateCurrentAction(isUndo = true)
    }


    fun deleteToken(player: Player, tokenIndex: Int) {
        val newTokens = player.tokens.toMutableList().also { it.removeAt(tokenIndex) }

        change(UndoAction.DELETE_TOKEN, player) { currentState ->

            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer == player)
                    currentPlayer.copy(tokens = newTokens)
                else
                    currentPlayer
            }

            val updatedFabled =
                if (player == currentState.fabled)
                    currentState.fabled.copy(tokens = newTokens)
                else
                    currentState.fabled

            currentState.copy(
                players = updatedPlayers,
                fabled = updatedFabled
            )
        }
    }


    fun addToken(player: Player, token: Token) {
        val newTokens = player.tokens.toMutableList().also { it.add(token) }

        change(UndoAction.ADD_TOKEN, player) { currentState ->

            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer == player)
                    currentPlayer.copy(tokens = newTokens)
                else
                    currentPlayer
            }

            val updatedFabled =
                if (player == currentState.fabled)
                    currentState.fabled.copy(tokens = newTokens)
                else
                    currentState.fabled

            currentState.copy(
                players = updatedPlayers,
                fabled = updatedFabled
            )
        }
    }


    fun changeAliveStatus(player: Player) {
        change(if (player.isAlive) UndoAction.DEATH else UndoAction.REVIVAL, player) { currentState ->
            val deathPriority = currentState.currentAction?.role?.nightPriority
                ?.takeIf { currentState.currentPhase.isNight }
            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer.id != player.id) return@map currentPlayer
                val dies = currentPlayer.isAlive
                currentPlayer.copy(
                    isAlive = !dies,
                    deathDay = currentState.currentDay.takeIf { dies },
                    deathPhase = currentState.currentPhase.takeIf { dies },
                    deathPriority = deathPriority.takeIf { dies },
                )
            }
            currentState.copy(players = updatedPlayers)
        }
    }


    fun onChangeGhostVoteStatus(player: Player) {
        change(UndoAction.GHOST_VOTE, player) { currentState ->
            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer == player) currentPlayer.copy(haveGhostVote = !currentPlayer.haveGhostVote) else currentPlayer
            }
            currentState.copy(players = updatedPlayers)
        }
    }


    fun renamePlayer(player: Player, name: String) {
        change(UndoAction.RENAME, player) { currentState ->
            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer == player) currentPlayer.copy(name = name) else currentPlayer
            }
            currentState.copy(players = updatedPlayers)
        }
    }


    fun changeAlignment(player: Player, alignment: PlayerAlignment?) {
        change(UndoAction.ALIGNMENT, player) { currentState ->
            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer.id == player.id) currentPlayer.copy(alignment = alignment) else currentPlayer
            }
            currentState.copy(players = updatedPlayers)
        }
    }


    fun changeRole(player: Player, role: Role?) {
        change(UndoAction.ROLE, player) { currentState ->
            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer == player) {
                    currentPlayer.copy(
                        role = role,
                        shownRole = null,
                        alignment = if (role?.type == RoleType.TRAVELLER) currentPlayer.alignment else null,
                    )
                } else {
                    currentPlayer
                }
            }

            val updatedFabled =
                if (player == currentState.fabled)
                    currentState.fabled.copy(role = role)
                else
                    currentState.fabled

            val distribution = roleDistributionUseCase(
                updatedPlayers?.filter { player -> player.role?.type != RoleType.TRAVELLER }?.size ?: 0
            )

            currentState.copy(players = updatedPlayers, fabled = updatedFabled, roleDistribution = distribution)
        }
    }


    fun changeDemonBluffs(bluffs: List<Role?>) {
        change(UndoAction.BLUFFS) {
            it.copy(demonBluffs = bluffs)
        }
    }


    fun editNotes(notes: String) {
        _state.update {
            it.copy(notes = notes)
        }
        saveGameState()
    }


    fun toggleDayTimer() {
        val game = _state.value
        _timer.update {
            it.forDay(game.gameId, game.currentDay).toggle(SystemClock.elapsedRealtime(), dayLength.value)
        }
    }


    fun resetDayTimer() {
        _timer.value = DayTimer()
    }


    fun hideGameEnd() {
        val gameId = _state.value.gameId
        _hiddenGameEnd.update { hidden -> hidden + gameEnd.value.map { gameId to it } }
    }


    fun startVoting() {
        _voting.value = VotingDraft()
    }


    fun cancelVoting() {
        _voting.value = null
    }


    fun tapVoter(player: Player) {
        _voting.update { it?.tap(player.id) }
    }


    fun adjustVotes(delta: Int) {
        _voting.update { it?.adjust(delta) }
    }


    fun finishVoting() {
        val draft = _voting.value ?: return
        change(UndoAction.NOMINATION) { VotingRules.finish(it, draft) }
    }


    fun execute(nomination: Nomination) {
        val nominee = _state.value.players?.find { it.id == nomination.nomineeId }
        change(UndoAction.EXECUTION, nominee) { VotingRules.execute(it, nomination.id) }
    }


    /** The answer to the question asked on the last hint of the day. */
    fun executeAndEndDay(nomination: Nomination) {
        val before = _state.value
        val nominee = before.players?.find { it.id == nomination.nomineeId }
        _voting.value = null

        // save the death while it is still the day, so the journal records it there
        _state.value = VotingRules.execute(before, nomination.id)
        saveGameState()

        _state.update { it.copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0) }
        updateCurrentAction()
        undoHistory.record(UndoAction.EXECUTION, nominee, before, _state.value)
    }


    private fun updateCurrentAction(isUndo: Boolean = false) {
        val state = _state.value
        val actions = getActionList(state)
        val currentAction = actions.getOrElse(state.actionIndex) { actions[0] }
        _state.update {
            it.copy(
                currentAction = currentAction,
                actions = actions,
            )
        }

        saveGameState(isUndo)
    }


    fun moveToNextAction() {
        val state = _state.value
        val actions = getActionList(state)

        val isLast = state.actionIndex >= actions.lastIndex

        if (!isLast) {
            _state.update { it.copy(actionIndex = state.actionIndex + 1) }
        } else {
            when (state.currentPhase) {
                GamePhase.PREPARE -> {
                    _state.update {
                        it.copy(currentPhase = GamePhase.FIRST_NIGHT, actionIndex = 0)
                    }
                }

                GamePhase.FIRST_NIGHT -> {
                    _state.update {
                        it.copy(currentPhase = GamePhase.DAY, actionIndex = 0, currentDay = it.currentDay + 1)
                    }
                }

                GamePhase.DAY -> {
                    _state.update {
                        it.copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0)
                    }
                }

                GamePhase.SECOND_NIGHT -> {
                    _state.update {
                        it.copy(currentPhase = GamePhase.DAY, actionIndex = 0, currentDay = it.currentDay + 1)
                    }
                }
            }
        }
        updateCurrentAction()
    }


    fun moveToPreviousAction() {
        val state = _state.value
        val isFirst = state.actionIndex == 0

        if (!isFirst) {
            _state.update { it.copy(actionIndex = state.actionIndex - 1) }
        } else {
            when (state.currentPhase) {
                GamePhase.PREPARE -> {
                    _state.update { it.copy(actionIndex = 0) }
                }

                GamePhase.FIRST_NIGHT -> {
                    val prevActions = getActionList(state.copy(currentPhase = GamePhase.PREPARE))
                    _state.update {
                        it.copy(
                            currentPhase = GamePhase.PREPARE,
                            actionIndex = prevActions.lastIndex,
                        )
                    }
                }

                GamePhase.DAY -> {
                    val prevActions = getActionList(
                        state.copy(currentPhase = GamePhase.SECOND_NIGHT, currentDay = state.currentDay - 1)
                    )
                    _state.update {
                        it.copy(
                            currentPhase = GamePhase.SECOND_NIGHT,
                            actionIndex = prevActions.lastIndex,
                            currentDay = it.currentDay - 1,
                        )
                    }
                }

                GamePhase.SECOND_NIGHT -> {
                    val prevActions = getActionList(state.copy(currentPhase = GamePhase.DAY))
                    _state.update {
                        it.copy(
                            currentPhase = GamePhase.DAY,
                            actionIndex = prevActions.lastIndex,
                        )
                    }
                }
            }
        }
        updateCurrentAction()
    }


    fun generateQr(link: String): Bitmap? {
        return generateQrUseCase(link)
    }


    fun addPlayer() {
        change(UndoAction.ADD_PLAYER) { state ->
            val current = state.players
            val newId = current?.size ?: 0

            val newPlayer = Player(
                id = newId,
                name = null,
                role = null
            )

            val newPlayers = current?.plus(newPlayer)

            val distribution = roleDistributionUseCase(
                newPlayers?.filter { player -> player.role?.type != RoleType.TRAVELLER }?.size ?: 0
            )

            state.copy(players = newPlayers, roleDistribution = distribution)
        }
    }

    fun deletePlayer(player: Player) {
        change(UndoAction.DELETE_PLAYER, player) { state ->
            val current = state.players

            if (state.players?.contains(player) != true) return@change state

            val updated = current
                .filter { it != player }
                .mapIndexed { newIndex, player ->
                    player.copy(id = newIndex)
                }

            val distribution = roleDistributionUseCase(
                updated.filterNot { player -> player.role?.type == RoleType.TRAVELLER }.size
            )

            val newIds = current.filter { it != player }.mapIndexed { newIndex, kept -> kept.id to newIndex }.toMap()

            state.copy(
                players = updated,
                roleDistribution = distribution,
                nominations = VotingRules.renumber(state.nominations, newIds),
            )
        }
    }


    fun updatePlayers(players: List<Player>) {
        change(UndoAction.REORDER) { it.copy(players = players) }
    }


    fun playerPositionChange(player: Player, x: Float, y: Float) {
        change(UndoAction.MOVE, player) { currentState ->
            val updatedPlayers = currentState.players?.map { currentPlayer ->
                if (currentPlayer.id == player.id) {
                    currentPlayer.copy(x = x, y = y)
                } else {
                    currentPlayer
                }
            }
            currentState.copy(players = updatedPlayers)
        }
    }

    fun changePositionMode() {
        _state.update { it.copy(freePosition = !it.freePosition) }
        saveGameState()
    }
}