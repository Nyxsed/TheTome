package ru.nyxsed.thetome.features.deal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.online.DealRules
import ru.nyxsed.thetome.core.domain.online.OnlineSession
import ru.nyxsed.thetome.core.domain.online.RoundPlan
import ru.nyxsed.thetome.core.domain.online.SeatSync
import ru.nyxsed.thetome.core.domain.online.SessionState
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
import ru.nyxsed.thetome.core.domain.usecase.RoleDistributionUseCase
import javax.inject.Inject

data class DealState(
    val game: GameState = GameState(),
    val online: SessionState = SessionState(),
    val plan: RoundPlan? = null,
) {
    val seats: List<Player> get() = game.players.orEmpty()

    /** Random dealing needs exactly one chosen role for every seat. */
    val canDeal: Boolean get() = seats.isNotEmpty() && game.chosenRoles?.size == seats.size

    val hasRoles: Boolean get() = seats.any { it.role != null }
}

@HiltViewModel
class DealViewModel @Inject constructor(
    private val games: GameStateRepository,
    private val session: OnlineSession,
    private val cards: RoleCardFactory,
    private val roleDistribution: RoleDistributionUseCase,
) : ViewModel() {

    val state = combine(
        flow { games.loadGameState().filterNotNull().collect { emit(it) } },
        session.state,
    ) { game, online ->
        DealState(
            game = game,
            online = online,
            plan = RoundPlan(game.players.orEmpty(), online.players, online.outbox.round, cards::card),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DealState())

    /**
     * A new deal over an already sent one is a new game: the players wait until the host
     * sends it, and nobody can tell whether their role has stayed the same.
     */
    fun dealRandomly() {
        viewModelScope.launch {
            session.endRound()
            games.updateGameState { game ->
                val seats = game.players.orEmpty()
                val chosen = game.chosenRoles.orEmpty()
                if (seats.size != chosen.size) return@updateGameState game
                game.copy(
                    players = DealRules.deal(seats, chosen, game.scenery?.roles.orEmpty()),
                    demonBluffs = emptyList(),
                )
            }
        }
    }

    fun changeRole(seatIndex: Int, role: Role?) {
        viewModelScope.launch {
            games.updateGameState { game ->
                val seats = game.players.orEmpty().mapIndexed { index, seat ->
                    if (index == seatIndex) {
                        DealRules.withRole(seat, role).copy(
                            alignment = if (role?.type == RoleType.TRAVELLER) seat.alignment else null,
                        )
                    } else {
                        seat
                    }
                }
                game.copy(
                    players = seats,
                    roleDistribution = roleDistribution(seats.count { it.role?.type != RoleType.TRAVELLER }),
                )
            }
        }
    }

    fun reorderSeats(ids: List<Int>) {
        viewModelScope.launch {
            games.updateGameState { it.copy(players = SeatSync.reorder(it.players.orEmpty(), ids)) }
        }
    }

    fun chooseCover(seatIndex: Int, cover: Role) = updateSeat(seatIndex) {
        if (DealRules.hiddenRole(it) != null) it.copy(role = cover) else DealRules.withCover(it, cover)
    }

    fun chooseDemon(seatIndex: Int, demon: Role) = updateSeat(seatIndex) { DealRules.withShownDemon(it, demon) }

    fun send() {
        val plan = state.value.plan ?: return
        if (!plan.canSend) return
        viewModelScope.launch { session.publish(plan.cards(), cards.locale) }
    }

    /** "New game in this room": the players wait while the host sets up the next one. */
    fun newGame(onReady: () -> Unit) {
        viewModelScope.launch {
            session.endRound()
            games.updateGameState {
                it.copy(players = DealRules.clearRoles(it.players.orEmpty()), gameId = System.currentTimeMillis(), nominations = emptyList())
            }
            onReady()
        }
    }

    private fun updateSeat(seatIndex: Int, transform: (Player) -> Player) {
        viewModelScope.launch {
            games.updateGameState { game ->
                game.copy(
                    players = game.players.orEmpty().mapIndexed { index, seat ->
                        if (index == seatIndex) transform(seat) else seat
                    }
                )
            }
        }
    }
}
