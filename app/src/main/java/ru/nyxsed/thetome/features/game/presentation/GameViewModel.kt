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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.answers.ChambermaidAnswers
import ru.nyxsed.thetome.core.domain.answers.FortuneTellerAnswers
import ru.nyxsed.thetome.core.domain.answers.FortuneTellerResult
import ru.nyxsed.thetome.core.domain.answers.SeamstressAnswers
import ru.nyxsed.thetome.core.domain.gameend.GameEndReminder
import ru.nyxsed.thetome.core.domain.gameend.GameEndRules
import ru.nyxsed.thetome.core.domain.models.*
import ru.nyxsed.thetome.core.domain.online.OnlineSession
import ru.nyxsed.thetome.core.domain.online.SeatSync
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
import ru.nyxsed.thetome.core.domain.usecase.UpdateGameStateUseCase
import ru.nyxsed.thetome.core.domain.voting.VotingDraft
import ru.nyxsed.thetome.core.domain.voting.VotingRules
import javax.inject.Inject

@HiltViewModel
class GameViewModel @Inject constructor(
    private val loadGameUseCase: LoadGameStateUseCase,
    private val updateGameUseCase: UpdateGameStateUseCase,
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

    val showSeatingHints: StateFlow<Boolean> = appSettings.showSeatingHints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)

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

    /** Local optimistic changes waiting to be written; storage emissions wait for them. */
    private var pendingWrites = 0

    init {
        // the timer never runs outside of the day
        viewModelScope.launch {
            _state.map { it.currentPhase }.distinctUntilChanged().collect { phase ->
                if (phase != GamePhase.DAY) _timer.update { it.pause(SystemClock.elapsedRealtime()) }
            }
        }
        viewModelScope.launch {
            loadGameUseCase().collect { loadedGame ->
                if (loadedGame != null && pendingWrites == 0) applyLoaded(loadedGame)
            }
        }
    }

    private fun applyLoaded(game: GameState) {
        _state.value = computeActions(game.withFabledDefault())
    }

    private fun GameState.withFabledDefault(): GameState =
        if (fabled == null) copy(fabled = Player(id = 666, name = null, role = null)) else this

    private fun computeActions(game: GameState): GameState {
        val actions = getActionList(game)
        val current = actions.getOrElse(game.actionIndex) { actions[0] }
        return game.copy(currentAction = current, actions = actions)
    }

    private fun computeActionsAndWake(game: GameState): GameState {
        val computed = computeActions(game)
        return if (computed.currentPhase.isNight) {
            NightLog.recordWake(computed, computed.currentAction?.role)
        } else {
            computed
        }
    }

    /**
     * Applies the same transforms to the latest stored game atomically, in order.
     * Local state was already updated optimistically; [applyLoaded] syncs it afterwards.
     */
    private fun persistAll(transforms: List<(GameState) -> GameState>, isUndo: Boolean = false) {
        pendingWrites++
        viewModelScope.launch {
            try {
                transforms.forEach { transform ->
                    updateGameUseCase(isUndo = isUndo) { stored ->
                        transform(stored.withFabledDefault())
                    }
                }
            } finally {
                pendingWrites--
                if (pendingWrites == 0) {
                    val latest = loadGameUseCase().first()
                    if (latest != null && pendingWrites == 0) applyLoaded(latest)
                }
            }
        }
    }

    private fun persist(isUndo: Boolean = false, transform: (GameState) -> GameState) =
        persistAll(listOf(transform), isUndo)

    /** Every change that can be undone goes through here. */
    private fun change(action: UndoAction, player: Player? = null, transform: (GameState) -> GameState) {
        // any change of the game may move the seats under an unfinished vote
        _voting.value = null
        val before = _state.value
        val after = transform(before)
        _state.value = after
        undoHistory.record(action, player, before, after)
        persist(transform = transform)
    }

    fun undo() {
        _voting.value = null
        val entry = undoHistory.take(_state.value) ?: return
        val restored = undoHistory.restore(_state.value, entry)
        _state.value = computeActions(restored.withFabledDefault())
        persist(isUndo = true) { stored -> undoHistory.restore(stored, entry) }
    }

    private fun GameState.mapPlayer(id: Int, transform: (Player) -> Player): GameState {
        val updatedPlayers = players?.map { if (it.id == id) transform(it) else it }
        val updatedFabled = fabled?.let { if (it.id == id) transform(it) else it }
        return copy(players = updatedPlayers, fabled = updatedFabled)
    }

    fun deleteToken(player: Player, tokenIndex: Int) {
        val token = player.tokens.getOrNull(tokenIndex) ?: return
        change(UndoAction.DELETE_TOKEN, player) { currentState ->
            currentState.mapPlayer(player.id) { current ->
                current.copy(tokens = current.tokens.toMutableList().also { it.remove(token) })
            }
        }
    }

    fun addToken(player: Player, token: Token) {
        change(UndoAction.ADD_TOKEN, player) { currentState ->
            currentState.mapPlayer(player.id) { current ->
                current.copy(tokens = current.tokens + token)
            }
        }
    }

    fun changeAliveStatus(player: Player) {
        change(if (player.isAlive) UndoAction.DEATH else UndoAction.REVIVAL, player) { currentState ->
            val phase = currentState.currentPhase
            val actionRole = currentState.currentAction?.role
            val deathPriority = actionRole?.priorityFor(phase)?.takeIf { phase.isNight }
            var updated = currentState.mapPlayer(player.id) { current ->
                val dies = current.isAlive
                current.copy(
                    isAlive = !dies,
                    deathDay = currentState.currentDay.takeIf { dies },
                    deathPhase = phase.takeIf { dies },
                    deathPriority = deathPriority.takeIf { dies },
                )
            }
            if (player.isAlive && phase.isNight) {
                updated = NightLog.recordDeath(updated, actionRole, player.id)
            }
            updated
        }
    }

    fun onChangeGhostVoteStatus(player: Player) {
        change(UndoAction.GHOST_VOTE, player) { currentState ->
            currentState.mapPlayer(player.id) { it.copy(haveGhostVote = !it.haveGhostVote) }
        }
    }

    fun renamePlayer(player: Player, name: String) {
        change(UndoAction.RENAME, player) { currentState ->
            currentState.mapPlayer(player.id) { it.copy(name = name) }
        }
    }

    fun changeAlignment(player: Player, alignment: PlayerAlignment?) {
        change(UndoAction.ALIGNMENT, player) { currentState ->
            currentState.mapPlayer(player.id) { it.copy(alignment = alignment) }
        }
    }

    fun changeRole(player: Player, role: Role?) {
        change(UndoAction.ROLE, player) { currentState ->
            val updated = currentState.mapPlayer(player.id) { it.copy(role = role, shownRole = null) }
            val distribution = roleDistributionUseCase(
                updated.players?.filter { it.role?.type != RoleType.TRAVELLER }?.size ?: 0
            )
            updated.copy(roleDistribution = distribution)
        }
    }

    fun changeDemonBluffs(bluffs: List<Role?>) {
        change(UndoAction.BLUFFS) {
            it.copy(demonBluffs = bluffs)
        }
    }

    fun setRedHerring(target: Player?) {
        change(UndoAction.RED_HERRING, target) { currentState ->
            val updatedPlayers = currentState.players?.map { current ->
                val has = current.tokens.any { it.nameResId == R.string.token_red_herring }
                val shouldHave = target != null && current.id == target.id
                when {
                    shouldHave && !has -> current.copy(tokens = current.tokens + TokenProvider.FortuneTellerRedHerring)
                    !shouldHave && has -> current.copy(
                        tokens = current.tokens.filterNot { it.nameResId == R.string.token_red_herring },
                    )
                    else -> current
                }
            }
            val updated = currentState.copy(players = updatedPlayers)
            val fortuneTellerChoice = updated.nightActions.lastOrNull {
                it.day == updated.currentDay &&
                    it.phase == updated.currentPhase &&
                    it.role?.roleName == RoleProvider.FortuneTeller.roleName &&
                    it.chosenPlayerIds.size == 2
            }
            if (fortuneTellerChoice != null) {
                updated.applyNightChoice(RoleProvider.FortuneTeller, fortuneTellerChoice.chosenPlayerIds)
            } else {
                updated
            }
        }
    }

    /** Marks a death with the night action that caused it (or clears the mark). */
    fun assignNightDeath(player: Player, role: Role?) {
        change(UndoAction.NIGHT_DEATH, player) { NightLog.assignDeath(it, player.id, role) }
    }

    fun setNightChoice(role: Role, playerIds: List<Int>) {
        if (_state.value.currentAction?.role?.roleName != role.roleName) return
        _state.update { it.applyNightChoice(role, playerIds) }
        persist { it.applyNightChoice(role, playerIds) }
    }

    private fun GameState.applyNightChoice(role: Role, playerIds: List<Int>): GameState {
        val ids = playerIds.distinct()
        val yesNo = when (role.roleName) {
            RoleProvider.FortuneTeller.roleName -> FortuneTellerAnswers.read(this, ids)?.result?.let { result ->
                when (result) {
                    FortuneTellerResult.YES -> NightYesNo.YES
                    FortuneTellerResult.NO -> NightYesNo.NO
                    FortuneTellerResult.UNCERTAIN -> NightYesNo.UNCERTAIN
                }
            }
            RoleProvider.Seamstress.roleName -> SeamstressAnswers.read(this, ids)?.let { answer ->
                when (answer.sameAlignment) {
                    true -> NightYesNo.YES
                    false -> NightYesNo.NO
                    null -> NightYesNo.UNCERTAIN
                }
            }
            else -> null
        }
        val count = if (role.roleName == RoleProvider.Chambermaid.roleName) {
            ChambermaidAnswers.read(this, ids)?.count
        } else {
            null
        }
        return NightLog.recordChoice(this, role, ids, countResult = count, yesNoResult = yesNo)
    }

    fun editNotes(notes: String) {
        _state.update { it.copy(notes = notes) }
        persist { it.copy(notes = notes) }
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

        // local state moves to night at once; storage gets two atomic steps so the death is logged in the day
        val executed = VotingRules.execute(before, nomination.id)
        val after = computeActions(executed.copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0))
        _state.value = after
        undoHistory.record(UndoAction.EXECUTION, nominee, before, after)
        persistAll(
            listOf(
                { stored -> VotingRules.execute(stored, nomination.id) },
                { stored -> computeActions(stored.copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0)) },
            )
        )
    }

    fun moveToNextAction() {
        _state.value = nextState(_state.value)
        persist { nextState(it) }
    }

    private fun nextState(state: GameState): GameState {
        val actions = getActionList(state)
        val isLast = state.actionIndex >= actions.lastIndex
        val moved = if (!isLast) {
            state.copy(actionIndex = state.actionIndex + 1)
        } else {
            when (state.currentPhase) {
                GamePhase.PREPARE -> state.copy(currentPhase = GamePhase.FIRST_NIGHT, actionIndex = 0)
                GamePhase.FIRST_NIGHT -> state.copy(
                    currentPhase = GamePhase.DAY,
                    actionIndex = 0,
                    currentDay = state.currentDay + 1,
                )
                GamePhase.DAY -> state.copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0)
                GamePhase.SECOND_NIGHT -> state.copy(
                    currentPhase = GamePhase.DAY,
                    actionIndex = 0,
                    currentDay = state.currentDay + 1,
                )
            }
        }
        return computeActionsAndWake(moved)
    }

    fun moveToPreviousAction() {
        _state.value = previousState(_state.value)
        persist { previousState(it) }
    }

    private fun previousState(state: GameState): GameState {
        val isFirst = state.actionIndex == 0
        val moved = if (!isFirst) {
            state.copy(actionIndex = state.actionIndex - 1)
        } else {
            when (state.currentPhase) {
                GamePhase.PREPARE -> state.copy(actionIndex = 0)
                GamePhase.FIRST_NIGHT -> state.copy(
                    currentPhase = GamePhase.PREPARE,
                    actionIndex = getActionList(state.copy(currentPhase = GamePhase.PREPARE)).lastIndex,
                )
                GamePhase.DAY -> state.copy(
                    currentPhase = GamePhase.SECOND_NIGHT,
                    actionIndex = getActionList(
                        state.copy(currentPhase = GamePhase.SECOND_NIGHT, currentDay = state.currentDay - 1)
                    ).lastIndex,
                    currentDay = state.currentDay - 1,
                )
                GamePhase.SECOND_NIGHT -> state.copy(
                    currentPhase = GamePhase.DAY,
                    actionIndex = getActionList(state.copy(currentPhase = GamePhase.DAY)).lastIndex,
                )
            }
        }
        return computeActionsAndWake(moved)
    }

    fun generateQr(link: String): Bitmap? = generateQrUseCase(link)

    fun addPlayer() {
        change(UndoAction.ADD_PLAYER) { state ->
            val current = state.players
            val newId = current?.size ?: 0
            val newPlayer = Player(id = newId, name = null, role = null)
            val newPlayers = current?.plus(newPlayer)
            val distribution = roleDistributionUseCase(
                newPlayers?.filter { it.role?.type != RoleType.TRAVELLER }?.size ?: 0
            )
            state.copy(players = newPlayers, roleDistribution = distribution)
        }
    }

    fun deletePlayer(player: Player) {
        change(UndoAction.DELETE_PLAYER, player) { state ->
            val current = state.players.orEmpty()
            if (current.none { it.id == player.id }) return@change state

            val updated = current
                .filter { it.id != player.id }
                .mapIndexed { newIndex, kept -> kept.copy(id = newIndex) }

            val distribution = roleDistributionUseCase(
                updated.filterNot { it.role?.type == RoleType.TRAVELLER }.size
            )

            val newIds = current
                .filter { it.id != player.id }
                .mapIndexed { newIndex, kept -> kept.id to newIndex }
                .toMap()

            state.copy(
                players = updated,
                roleDistribution = distribution,
                nominations = VotingRules.renumber(state.nominations, newIds),
            )
        }
    }

    fun updatePlayers(players: List<Player>) {
        val ids = players.map { it.id }
        change(UndoAction.REORDER) { state ->
            state.copy(players = SeatSync.reorder(state.players.orEmpty(), ids))
        }
    }

    fun playerPositionChange(player: Player, x: Float, y: Float) {
        change(UndoAction.MOVE, player) { currentState ->
            currentState.mapPlayer(player.id) { it.copy(x = x, y = y) }
        }
    }

    fun changePositionMode() {
        _state.update { it.copy(freePosition = !it.freePosition) }
        persist { it.copy(freePosition = !it.freePosition) }
    }
}
