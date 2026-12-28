package ru.nyxsed.thetome.features.game.presentation

import ru.nyxsed.thetome.ui.theme.DarkPurple
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.answers.SeatAnswers
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.RoleProvider.Djinn
import ru.nyxsed.thetome.core.domain.gameend.GameEndReminder
import ru.nyxsed.thetome.core.domain.models.*
import ru.nyxsed.thetome.core.domain.undo.UndoEntry
import ru.nyxsed.thetome.core.domain.voting.VotingDraft
import ru.nyxsed.thetome.core.domain.voting.VotingRules
import ru.nyxsed.thetome.core.presentation.components.BackHandlerInterceptor
import ru.nyxsed.thetome.core.presentation.components.CircleItem
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.core.presentation.components.NoticeBanner
import ru.nyxsed.thetome.features.deal.presentation.OnlineProblem
import ru.nyxsed.thetome.features.game.presentation.components.*

@Composable
fun GameScreen(
    viewModel: GameViewModel = hiltViewModel(),
    onEditGameClicked: () -> Unit,
    onLobbyClicked: () -> Unit,
    onRolesClicked: () -> Unit,
    onJournalClicked: () -> Unit,
    onCardClicked: (Int, List<Role?>?) -> Unit,
    onDoublePressBack: () -> Unit,
    /** Reports whether the night background is shown. */
    onNightChanged: (Boolean) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val onlineNotice by viewModel.onlineNotice.collectAsState()
    val showStoryteller by viewModel.showStoryteller.collectAsState()
    val showSeatingHints by viewModel.showSeatingHints.collectAsState()
    val undoEntry by viewModel.undoEntry.collectAsState()
    val voting by viewModel.voting.collectAsState()
    val votingActions = remember(viewModel) {
        VotingActions(
            onStart = { viewModel.startVoting() },
            onCancel = { viewModel.cancelVoting() },
            onTap = { viewModel.tapVoter(it) },
            onAdjust = { viewModel.adjustVotes(it) },
            onFinish = { viewModel.finishVoting() },
            onExecute = { viewModel.execute(it) },
            onExecuteAndEndDay = { viewModel.executeAndEndDay(it) },
        )
    }
    val dayTimer by viewModel.dayTimer.collectAsState()
    val gameEnd by viewModel.gameEnd.collectAsState()
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val isNight = state.currentPhase.isNight
    LaunchedEffect(isNight) { onNightChanged(isNight) }

    BackHandlerInterceptor(onDoublePressed = onDoublePressBack)

    val context = LocalContext.current
    LaunchedEffect(state.scenery, state.fabled) {
        state.scenery?.let {
            val baseUrl = context.getString(R.string.url_pocket_grimoire)
            val sceneryName = state.scenery?.let { context.getString(it.sceneryNameRes) }

            val allRoles = buildList {
                state.scenery?.roles?.let { addAll(it) }
                state.fabled?.role?.let { add(it) }
            }

            val roles = allRoles.joinToString(separator = ",") { role -> context.getString(role.roleName) }
            val finalLink = "${baseUrl}characters=$roles&name=$sceneryName".replace(" ", "")
            qrBitmap = viewModel.generateQr(finalLink)
        }
    }

    GameContent(
        state = state,
        dayTimer = dayTimer,
        onTimerClick = { viewModel.toggleDayTimer() },
        onTimerReset = { viewModel.resetDayTimer() },
        voting = voting,
        votingActions = votingActions,
        gameEnd = gameEnd,
        onHideGameEnd = { viewModel.hideGameEnd() },
        qrBitmap = qrBitmap,
        onEditGame = onEditGameClicked,
        showStoryteller = showStoryteller,
        showSeatingHints = showSeatingHints,
        onRoleChoice = { role, ids -> viewModel.setNightChoice(role, ids) },
        onRedHerringChange = { viewModel.setRedHerring(it) },
        onAssignNightDeath = { player, role -> viewModel.assignNightDeath(player, role) },
        onLobby = onLobbyClicked,
        onRoles = onRolesClicked,
        onJournal = onJournalClicked,
        onlineNotice = onlineNotice,
        undoEntry = undoEntry,
        onUndo = { viewModel.undo() },
        onCard = onCardClicked,
        onEditNotes = { viewModel.editNotes(it) },
        onChangeAliveStatus = { viewModel.changeAliveStatus(it) },
        onChangeGhostVoteStatus = { viewModel.onChangeGhostVoteStatus(it) },
        onRenamePlayer = { player, name -> viewModel.renamePlayer(player, name) },
        onChangeAlignment = { player, alignment -> viewModel.changeAlignment(player, alignment) },
        onChangeRole = { player, role -> viewModel.changeRole(player, role) },
        onChangeBluffs = { viewModel.changeDemonBluffs(it) },
        onMoveToPreviousAction = { viewModel.moveToPreviousAction() },
        onMoveToNextAction = { viewModel.moveToNextAction() },
        onAddToken = { player, token -> viewModel.addToken(player, token) },
        onDeleteToken = { player, tokenIndex -> viewModel.deleteToken(player, tokenIndex) },
        onAddPlayer = { viewModel.addPlayer() },
        onDeletePlayer = { viewModel.deletePlayer(it) },
        onReorderPlayers = { viewModel.updatePlayers(it) },
        onPositionChanged = { player, x, y -> viewModel.playerPositionChange(player, x, y) },
        onPositionModeChanged = { viewModel.changePositionMode() }
    )
}

class VotingActions(
    val onStart: () -> Unit,
    val onCancel: () -> Unit,
    val onTap: (Player) -> Unit,
    val onAdjust: (Int) -> Unit,
    val onFinish: () -> Unit,
    val onExecute: (Nomination) -> Unit,
    val onExecuteAndEndDay: (Nomination) -> Unit,
)

@Composable
fun GameContent(
    state: GameState,
    dayTimer: DayTimerUi,
    onTimerClick: () -> Unit,
    onTimerReset: () -> Unit,
    voting: VotingDraft?,
    votingActions: VotingActions,
    gameEnd: List<GameEndReminder>,
    onHideGameEnd: () -> Unit,
    qrBitmap: Bitmap?,
    onEditGame: () -> Unit,
    showStoryteller: Boolean,
    showSeatingHints: Boolean,
    onRoleChoice: (Role, List<Int>) -> Unit,
    onRedHerringChange: (Player?) -> Unit,
    onAssignNightDeath: (Player, Role?) -> Unit,
    onLobby: () -> Unit,
    onRoles: () -> Unit,
    onJournal: () -> Unit,
    onlineNotice: OnlineProblem?,
    undoEntry: UndoEntry?,
    onUndo: () -> Unit,
    onEditNotes: (String) -> Unit,
    onCard: (Int, List<Role?>?) -> Unit,
    onChangeAliveStatus: (Player) -> Unit,
    onChangeGhostVoteStatus: (Player) -> Unit,
    onRenamePlayer: (Player, String) -> Unit,
    onChangeAlignment: (Player, PlayerAlignment?) -> Unit,
    onChangeRole: (Player, Role?) -> Unit,
    onChangeBluffs: (List<Role?>) -> Unit,
    onMoveToPreviousAction: () -> Unit,
    onMoveToNextAction: () -> Unit,
    onAddToken: (Player, Token) -> Unit,
    onDeleteToken: (Player, Int) -> Unit,
    onAddPlayer: () -> Unit,
    onDeletePlayer: (Player) -> Unit,
    onReorderPlayers: (List<Player>) -> Unit,
    onPositionChanged: (Player, Float, Float) -> Unit,
    onPositionModeChanged: () -> Unit,
) {
    val dialogState = rememberDialogState()
    val timerSlot: @Composable () -> Unit = {
        DayTimerButton(dayTimer, state.currentPhase, onTimerClick, onTimerReset)
    }
    val gameEndSlot: @Composable () -> Unit = { GameEndNotice(gameEnd, onHideGameEnd) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    GameScreenBackground(state.currentPhase)

    if (isLandscape) {
        LandscapeLayout(
            state = state,
            timer = timerSlot,
            gameEndNotice = gameEndSlot,
            voting = voting,
            votingActions = votingActions,
            dialogState = dialogState,
            showStoryteller = showStoryteller,
            showSeatingHints = showSeatingHints,
            onRoleChoice = onRoleChoice,
            onRedHerringChange = onRedHerringChange,
            onCard = onCard,
            onLobby = onLobby,
            onRoles = onRoles,
            onJournal = onJournal,
            onlineNotice = onlineNotice,
            undoEntry = undoEntry,
            onUndo = onUndo,
            onChangeBluffs = onChangeBluffs,
            onMoveToPreviousAction = onMoveToPreviousAction,
            onMoveToNextAction = onMoveToNextAction,
            onReorderPlayers = onReorderPlayers,
            onDeleteToken = onDeleteToken,
            onPositionChanged = onPositionChanged,
            onPositionModeChanged = onPositionModeChanged,
        )
    } else {
        PortraitLayout(
            state = state,
            timer = timerSlot,
            gameEndNotice = gameEndSlot,
            voting = voting,
            votingActions = votingActions,
            dialogState = dialogState,
            showStoryteller = showStoryteller,
            showSeatingHints = showSeatingHints,
            onRoleChoice = onRoleChoice,
            onRedHerringChange = onRedHerringChange,
            onCard = onCard,
            onLobby = onLobby,
            onRoles = onRoles,
            onJournal = onJournal,
            onlineNotice = onlineNotice,
            undoEntry = undoEntry,
            onUndo = onUndo,
            onChangeBluffs = onChangeBluffs,
            onMoveToPreviousAction = onMoveToPreviousAction,
            onMoveToNextAction = onMoveToNextAction,
            onReorderPlayers = onReorderPlayers,
            onDeleteToken = onDeleteToken,
            onPositionChanged = onPositionChanged,
            onPositionModeChanged = onPositionModeChanged
        )
    }

    DialogsHandler(
        state = state,
        qrBitmap = qrBitmap,
        dialogState = dialogState,
        onEditGame = onEditGame,
        onEditNotes = onEditNotes,
        onCard = onCard,
        onChangeAliveStatus = onChangeAliveStatus,
        onChangeGhostVoteStatus = onChangeGhostVoteStatus,
        onRenamePlayer = onRenamePlayer,
        onChangeAlignment = onChangeAlignment,
        onChangeRole = onChangeRole,
        onAddToken = onAddToken,
        onDeletePlayer = onDeletePlayer,
        onAddPlayer = onAddPlayer,
        onAssignNightDeath = onAssignNightDeath,
    )
}

@Stable
class DialogState {
    var isEditDialogRaised by mutableStateOf(false)
    var isMemoDialogRaised by mutableStateOf(false)
    var isPickRoleDialogRaised by mutableStateOf(false)
    var isShareDialogRaised by mutableStateOf(false)
    var isAddPlayerDialogRaised by mutableStateOf(false)
    var isJinxesDialogRaised by mutableStateOf(false)
    var targetDeletePlayer by mutableStateOf<Player?>(null)
    var targetEditPlayer by mutableStateOf<Player?>(null)
    var targetFabledPlayer by mutableStateOf<Player?>(null)
    var targetTokenPlayer by mutableStateOf<Player?>(null)
    var targetNightDeathPlayer by mutableStateOf<Player?>(null)
}

@Composable
fun rememberDialogState(): DialogState {
    return remember { DialogState() }
}


@Composable
private fun LandscapeLayout(
    state: GameState,
    timer: @Composable () -> Unit,
    gameEndNotice: @Composable () -> Unit,
    voting: VotingDraft?,
    votingActions: VotingActions,
    dialogState: DialogState,
    showStoryteller: Boolean,
    showSeatingHints: Boolean,
    onRoleChoice: (Role, List<Int>) -> Unit,
    onRedHerringChange: (Player?) -> Unit,
    onCard: (Int, List<Role?>?) -> Unit,
    onLobby: () -> Unit,
    onRoles: () -> Unit,
    onJournal: () -> Unit,
    onlineNotice: OnlineProblem?,
    undoEntry: UndoEntry?,
    onUndo: () -> Unit,
    onChangeBluffs: (List<Role?>) -> Unit,
    onMoveToPreviousAction: () -> Unit,
    onMoveToNextAction: () -> Unit,
    onReorderPlayers: (List<Player>) -> Unit,
    onDeleteToken: (Player, Int) -> Unit,
    onPositionChanged: (Player, Float, Float) -> Unit,
    onPositionModeChanged: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            PlayersWheelSection(state, voting, votingActions, dialogState, showStoryteller, onReorderPlayers, onDeleteToken, onPositionChanged)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp)
        ) {
            TopButtonsSection(state, dialogState, onCard, onPositionModeChanged, onLobby, onJournal)
            OnlineNotice(onlineNotice, onRoles)
            UndoSlot(undoEntry, state.currentPhase, onUndo)
            MiddleSection(state, dialogState, isLandscape = true, onChangeBluffs, timer)
            Spacer(Modifier.height(16.dp))
            gameEndNotice()
            BottomSection(
                modifier = Modifier.weight(1f),
                state = state,
                voting = voting,
                votingActions = votingActions,
                showSeatingHints = showSeatingHints,
                onRoleChoice = onRoleChoice,
                onRedHerringChange = onRedHerringChange,
                onMoveToPreviousAction = onMoveToPreviousAction,
                onMoveToNextAction = onMoveToNextAction,
            )
        }
    }
}

@Composable
private fun PortraitLayout(
    state: GameState,
    timer: @Composable () -> Unit,
    gameEndNotice: @Composable () -> Unit,
    voting: VotingDraft?,
    votingActions: VotingActions,
    dialogState: DialogState,
    showStoryteller: Boolean,
    showSeatingHints: Boolean,
    onRoleChoice: (Role, List<Int>) -> Unit,
    onRedHerringChange: (Player?) -> Unit,
    onCard: (Int, List<Role?>?) -> Unit,
    onLobby: () -> Unit,
    onRoles: () -> Unit,
    onJournal: () -> Unit,
    onlineNotice: OnlineProblem?,
    undoEntry: UndoEntry?,
    onUndo: () -> Unit,
    onChangeBluffs: (List<Role?>) -> Unit,
    onMoveToPreviousAction: () -> Unit,
    onMoveToNextAction: () -> Unit,
    onReorderPlayers: (List<Player>) -> Unit,
    onDeleteToken: (Player, Int) -> Unit,
    onPositionChanged: (Player, Float, Float) -> Unit,
    onPositionModeChanged: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                WindowInsets.safeDrawing
                    .only(WindowInsetsSides.Top)
                    .asPaddingValues()
            )
    ) {
        TopButtonsSection(state, dialogState, onCard, onPositionModeChanged, onLobby, onJournal)
        OnlineNotice(onlineNotice, onRoles)
        UndoSlot(undoEntry, state.currentPhase, onUndo)
        PlayersWheelSection(state, voting, votingActions, dialogState, showStoryteller, onReorderPlayers, onDeleteToken, onPositionChanged)
        Spacer(Modifier.height(20.dp))
        MiddleSection(state, dialogState, isLandscape = false, onChangeBluffs, timer)
        Spacer(Modifier.height(8.dp))
        gameEndNotice()
        BottomSection(
            modifier = Modifier.weight(1f),
            state = state,
            voting = voting,
            votingActions = votingActions,
            showSeatingHints = showSeatingHints,
            onRoleChoice = onRoleChoice,
            onRedHerringChange = onRedHerringChange,
            onMoveToPreviousAction = onMoveToPreviousAction,
            onMoveToNextAction = onMoveToNextAction,
        )
    }
}

/** Keeps its height without anything to undo, so the table below never jumps. */
@Composable
private fun UndoSlot(entry: UndoEntry?, phase: GamePhase, onUndo: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (entry != null) UndoButton(entry, tint = if (phase.isNight) Color.White else DarkPurple, onClick = onUndo)
    }
}

/** Nothing at all in an offline game. Tapping it opens the roles screen. */
@Composable
private fun OnlineNotice(notice: OnlineProblem?, onClick: () -> Unit) {
    if (notice == null) return
    NoticeBanner(
        text = stringResource(notice.text),
        color = notice.color,
        icon = if (notice.isInfo) Icons.Default.Info else Icons.Default.Warning,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = onClick,
    )
}

@Composable
private fun TopButtonsSection(
    state: GameState,
    dialogState: DialogState,
    onCard: (Int, List<Role?>?) -> Unit,
    onPositionModeChanged: () -> Unit,
    onLobby: () -> Unit,
    onJournal: () -> Unit,
) {
    val menuItems = rememberMenuItems(state, onCard)

    TopButtonsRow(
        sceneryRoles = state.scenery?.roles,
        positionMode = state.freePosition,
        iconTint = if (state.currentPhase.isNight) Color.White else DarkPurple,
        // in an online game the same button opens the room instead of the game settings
        onEditClicked = {
            if (state.isOnline) onLobby() else dialogState.isEditDialogRaised = true
        },
        onMemoClicked = { dialogState.isMemoDialogRaised = true },
        onShareClicked = { dialogState.isShareDialogRaised = true },
        onAddPlayerClicked = { dialogState.isAddPlayerDialogRaised = true },
        onLockClicked = onPositionModeChanged,
        onJournalClicked = onJournal,
        menuItems = menuItems,
    )
}

@Composable
private fun rememberMenuItems(
    state: GameState,
    onCard: (Int, List<Role?>?) -> Unit,
): List<CardsMenuItem> {
    return remember(state.demonBluffs) {
        listOf(
            CardsMenuItem(R.string.menu_demon) {
                onCard(R.string.menu_demon, emptyList())
            },
            CardsMenuItem(R.string.menu_minions) {
                onCard(R.string.menu_minions, emptyList())
            },
            CardsMenuItem(R.string.menu_not_in_play) {
                onCard(R.string.menu_not_in_play, state.demonBluffs)
            },
            CardsMenuItem(R.string.menu_use_ability) {
                onCard(R.string.menu_use_ability, emptyList())
            },
            CardsMenuItem(R.string.menu_make_choice) {
                onCard(R.string.menu_make_choice, emptyList())
            },
            CardsMenuItem(R.string.menu_nominated_today) {
                onCard(R.string.menu_nominated_today, emptyList())
            },
            CardsMenuItem(R.string.menu_voted_today) {
                onCard(R.string.menu_voted_today, emptyList())
            },
            CardsMenuItem(R.string.menu_char_selected_you, showPickerDialog = true) { role ->
                onCard(R.string.menu_char_selected_you, listOf(role))
            },
            CardsMenuItem(R.string.menu_show_role, showPickerDialog = true) { role ->
                role?.let { onCard(it.ability, listOf(it)) }
            },
        )
    }
}

@Composable
private fun PlayersWheelSection(
    state: GameState,
    voting: VotingDraft?,
    votingActions: VotingActions,
    dialogState: DialogState,
    showStoryteller: Boolean,
    onReorderPlayers: (List<Player>) -> Unit,
    onDeleteToken: (Player, Int) -> Unit,
    onPositionChanged: (Player, Float, Float) -> Unit,
) {
    val draft = voting?.takeIf { state.currentPhase == GamePhase.DAY }
    if (!state.players.isNullOrEmpty()) {
        PlayersWheel(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            players = state.players,
            currentDay = state.currentDay,
            currentPhase = state.currentPhase,
            fabledEnabled = showStoryteller,
            fabled = state.fabled,
            freePositionMode = state.freePosition,
            onClick = { if (draft == null) dialogState.targetEditPlayer = it else votingActions.onTap(it) },
            // the pair is marked first, then the voters
            selectedIds = draft?.let { if (it.isVoting) it.voters else setOfNotNull(it.nominatorId) },
            impairedIds = state.impairedPlayerIds(),
            center = { draft?.let { VoteCounter(state, it) } },
            onFabledClick = { dialogState.targetFabledPlayer = it },
            onTokenLongClick = onDeleteToken,
            onOrderChanged = onReorderPlayers,
            onPositionChanged = onPositionChanged,
        )
    }
}

@Composable
private fun MiddleSection(
    state: GameState,
    dialogState: DialogState,
    isLandscape: Boolean,
    onChangeBluffs: (List<Role?>) -> Unit,
    timer: @Composable () -> Unit,
) {
    val hasBluffs = state.players?.size!! > 6
    val hasJinxes = state.jinxes.isNotEmpty()

    // a narrow screen shrinks the whole row, so the text never wraps and the row keeps its height
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val needed = 220.dp + (if (hasBluffs) 140.dp else 0.dp) + (if (hasJinxes) 44.dp else 0.dp)
        val density = LocalDensity.current
        val scale = (maxWidth / needed).coerceAtMost(1f)

        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                if (hasBluffs) {
                    DemonBluff(
                        demonBluffRoles = state.demonBluffs,
                        availableRoles = state.availableBluffRoles,
                        onChangeBluffs = onChangeBluffs,
                    )
                    if (isLandscape) Spacer(Modifier.width(8.dp))
                }

                if (hasJinxes) {
                    CircleItem(
                        itemType = ItemType.PLAYER_CIRCLE,
                        size = 40.dp,
                        centerIcon = Djinn.iconRes,
                        onClick = { dialogState.isJinxesDialogRaised = true },
                    )
                }

                KillParticipation(
                    roleDistribution = state.roleDistribution,
                    players = state.players,
                    dayNumber = state.currentDay,
                    currentPhase = state.currentPhase,
                )

                timer()
            }
        }
    }
}

/** The hints, with the day's votes above them; the voting panel replaces both during a vote. */
@Composable
private fun BottomSection(
    modifier: Modifier,
    state: GameState,
    voting: VotingDraft?,
    votingActions: VotingActions,
    showSeatingHints: Boolean,
    onRoleChoice: (Role, List<Int>) -> Unit,
    onRedHerringChange: (Player?) -> Unit,
    onMoveToPreviousAction: () -> Unit,
    onMoveToNextAction: () -> Unit,
) {
    var askExecution by remember { mutableStateOf(false) }
    val block = VotingRules.onBlock(state)
    val isDay = state.currentPhase == GamePhase.DAY

    if (voting != null && isDay) {
        VotingPanel(modifier, state, voting, votingActions.onAdjust, votingActions.onFinish, votingActions.onCancel)
        return
    }

    Column(modifier = modifier) {
        if (isDay) DayVotingBar(state, votingActions.onStart, votingActions.onExecute)
        ReminderSection(
            modifier = Modifier.weight(1f),
            state = state,
            showSeatingHints = showSeatingHints,
            onRoleChoice = onRoleChoice,
            onRedHerringChange = onRedHerringChange,
            onMoveToPreviousAction = onMoveToPreviousAction,
            onMoveToNextAction = {
                // the last hint of the day leads to the night
                if (isDay && block != null && state.actionIndex >= state.actions.lastIndex) askExecution = true
                else onMoveToNextAction()
            },
        )
    }

    if (askExecution && block != null) {
        ExecutionDialog(
            game = state,
            nomination = block,
            onExecute = {
                askExecution = false
                votingActions.onExecuteAndEndDay(block)
            },
            onSkip = {
                askExecution = false
                onMoveToNextAction()
            },
            onDismiss = { askExecution = false },
        )
    }
}

@Composable
private fun ReminderSection(
    modifier: Modifier,
    state: GameState,
    showSeatingHints: Boolean,
    onRoleChoice: (Role, List<Int>) -> Unit,
    onRedHerringChange: (Player?) -> Unit,
    onMoveToPreviousAction: () -> Unit,
    onMoveToNextAction: () -> Unit,
) {
    val answer = remember(state, showSeatingHints) {
        if (showSeatingHints) SeatAnswers.forCurrentAction(state) else null
    }
    val activeRole = state.currentAction?.role
    val choiceChipRes = if (!showSeatingHints) {
        null
    } else {
        when (activeRole?.roleName) {
            RoleProvider.FortuneTeller.roleName -> R.string.fortune_teller_chip
            RoleProvider.Chambermaid.roleName -> R.string.chambermaid_chip
            RoleProvider.Seamstress.roleName -> R.string.seamstress_chip
            else -> null
        }
    }
    var showChoice by remember { mutableStateOf(false) }

    Reminder(
        modifier = modifier,
        action = state.currentAction,
        actions = state.actions,
        currentPhase = state.currentPhase,
        answer = answer,
        choiceChipRes = choiceChipRes,
        onChoiceClick = { showChoice = true },
        onBeforeClicked = onMoveToPreviousAction,
        onAfterClicked = onMoveToNextAction,
    )

    if (showChoice && choiceChipRes != null && activeRole != null) {
        val close = { showChoice = false }
        val onChoice: (List<Int>) -> Unit = { ids -> onRoleChoice(activeRole, ids) }
        when (activeRole.roleName) {
            RoleProvider.FortuneTeller.roleName -> FortuneTellerDialog(
                game = state,
                onChoiceChanged = onChoice,
                onRedHerringChanged = onRedHerringChange,
                onDismiss = close,
            )
            RoleProvider.Chambermaid.roleName -> ChambermaidDialog(
                game = state,
                onChoiceChanged = onChoice,
                onDismiss = close,
            )
            RoleProvider.Seamstress.roleName -> SeamstressDialog(
                game = state,
                onChoiceChanged = onChoice,
                onDismiss = close,
            )
        }
    }
}

@Composable
private fun DialogsHandler(
    state: GameState,
    qrBitmap: Bitmap?,
    dialogState: DialogState,
    onEditGame: () -> Unit,
    onEditNotes: (String) -> Unit,
    onCard: (Int, List<Role?>?) -> Unit,
    onChangeAliveStatus: (Player) -> Unit,
    onChangeGhostVoteStatus: (Player) -> Unit,
    onRenamePlayer: (Player, String) -> Unit,
    onChangeAlignment: (Player, PlayerAlignment?) -> Unit,
    onChangeRole: (Player, Role?) -> Unit,
    onAddToken: (Player, Token) -> Unit,
    onDeletePlayer: (Player) -> Unit,
    onAddPlayer: () -> Unit,
    onAssignNightDeath: (Player, Role?) -> Unit,
) {
    val context = LocalContext.current
    val takenRoles = state.players?.mapNotNull { it.role } ?: emptyList()
    val roleAssignmentCount = takenRoles
        .groupingBy { it }
        .eachCount()

// Создаем копию списка выбранных ролей для фильтрации
    val mutableAvailableRoles = state.chosenRoles?.toMutableList() ?: mutableListOf()

// Убираем уже назначенные роли (по одной копии за каждое назначение)
    takenRoles.forEach { takenRole ->
        val index = mutableAvailableRoles.indexOfFirst { it == takenRole }
        if (index != -1) {
            mutableAvailableRoles.removeAt(index)
        }
    }

// Если редактируем существующего игрока, добавляем его текущую роль обратно
    dialogState.targetEditPlayer?.role?.let { currentRole ->
        mutableAvailableRoles.add(currentRole)
    }

    val availableRoles = mutableAvailableRoles.sortedWith(
        compareBy(
            { it.type },
            { it.roleName }
        )
    )

    if (dialogState.targetEditPlayer != null && !dialogState.isPickRoleDialogRaised) {
        EditPlayerDialog(
            player = dialogState.targetEditPlayer!!,
            playerCount = state.players?.size ?: 0,
            onDismissRequest = { dialogState.targetEditPlayer = null },
            onChangeName = { player, name ->
                onRenamePlayer(player, name)
                dialogState.targetEditPlayer = null
            },
            onChangeAliveStatus = {
                onChangeAliveStatus(it)
                dialogState.targetEditPlayer = null
            },
            onChangeAlignment = { player, alignment ->
                onChangeAlignment(player, alignment)
                dialogState.targetEditPlayer = player.copy(alignment = alignment)
            },
            onChangeGhostVote = {
                onChangeGhostVoteStatus(it)
                dialogState.targetEditPlayer = null
            },
            onShowRolePicker = { dialogState.isPickRoleDialogRaised = true },
            onShowCardClicked = { role -> onCard(role.ability, listOf(role)) },
            onChooseTokenClicked = {
                dialogState.targetTokenPlayer = it
                dialogState.targetEditPlayer = null
            },
            onDeletePlayerClicked = { dialogState.targetDeletePlayer = it },
            onAssignNightDeath = { player ->
                dialogState.targetEditPlayer = null
                dialogState.targetNightDeathPlayer = player
            },
        )
    }

    dialogState.targetNightDeathPlayer?.let { player ->
        val phase = player.deathPhase ?: GamePhase.DAY
        val nightRoles = (
            state.chosenRoles.orEmpty() +
                state.players.orEmpty().mapNotNull { it.role } +
                listOfNotNull(state.fabled?.role)
            )
            .distinctBy { it.roleName }
            .filter { role ->
                val wakes = if (phase == GamePhase.FIRST_NIGHT) {
                    role.firstNightPriority != 999 || role.firstNightActionId != 0
                } else {
                    role.otherNightPriority != 999 || role.secondNightActionId != 0
                }
                wakes
            }
            .sortedBy { it.priorityFor(phase) }
        RolePickerDialog(
            availableRoles = nightRoles,
            onSelectRole = { role ->
                onAssignNightDeath(player, role)
                dialogState.targetNightDeathPlayer = null
            },
            onDismiss = { dialogState.targetNightDeathPlayer = null },
        )
    }

    if (dialogState.targetFabledPlayer != null) {
        EditFabledDialog(
            player = dialogState.targetFabledPlayer!!,
            onDismissRequest = { dialogState.targetFabledPlayer = null },
            onShowRolePicker = { dialogState.isPickRoleDialogRaised = true },
            onShowCardClicked = { role -> onCard(role.ability, listOf(role)) },
            onChooseTokenClicked = {
                dialogState.targetTokenPlayer = it
                dialogState.targetFabledPlayer = null
            }
        )
    }

    if (dialogState.targetEditPlayer != null && dialogState.isPickRoleDialogRaised) {
        RolePickerDialog(
            availableRoles = availableRoles,
            sceneryRoles = state.scenery?.roles,
            onSelectRole = { role ->
                onChangeRole(dialogState.targetEditPlayer!!, role)
                dialogState.targetEditPlayer = null
                dialogState.isPickRoleDialogRaised = false
            },
            onDismiss = {
                dialogState.targetEditPlayer = null
                dialogState.isPickRoleDialogRaised = false
            }
        )
    }

    if (dialogState.targetFabledPlayer != null && dialogState.isPickRoleDialogRaised) {
        RolePickerDialog(
            changeFabled = true,
            onSelectRole = { role ->
                onChangeRole(dialogState.targetFabledPlayer!!, role)
                dialogState.targetFabledPlayer = null
                dialogState.isPickRoleDialogRaised = false
            },
            onDismiss = {
                dialogState.targetFabledPlayer = null
                dialogState.isPickRoleDialogRaised = false
            }
        )
    }

    if (dialogState.isEditDialogRaised) {
        EditGameDialog(
            onConfirm = onEditGame,
            onDismiss = { dialogState.isEditDialogRaised = false }
        )
    }

    if (dialogState.isMemoDialogRaised) {
        EditNotesDialog(
            onDismiss = { dialogState.isMemoDialogRaised = false },
            notes = state.notes,
            onNotesChange = onEditNotes
        )
    }

    if (dialogState.isAddPlayerDialogRaised) {
        AddPlayerDialog(
            onYesClicked = {
                onAddPlayer()
                dialogState.isAddPlayerDialogRaised = false
            },
            onDismiss = { dialogState.isAddPlayerDialogRaised = false }
        )
    }

    if (dialogState.targetDeletePlayer != null) {
        DeletePlayerDialog(
            player = dialogState.targetDeletePlayer,
            onYesClicked = {
                onDeletePlayer(it)
                dialogState.targetDeletePlayer = null
                dialogState.targetEditPlayer = null
            },
            onDismiss = { dialogState.targetDeletePlayer = null }
        )
    }

    if (dialogState.targetTokenPlayer != null) {
        TokenPickerDialog(
            target = dialogState.targetTokenPlayer,
            chosenRoles = state.chosenRoles,
            players = state.players,
            fabled = state.fabled,
            onPickToken = { token ->
                dialogState.targetTokenPlayer?.let {
                    onAddToken(dialogState.targetTokenPlayer!!, token)
                }
                dialogState.targetTokenPlayer = null
            },
            onDismiss = { dialogState.targetTokenPlayer = null }
        )
    }

    if (dialogState.isShareDialogRaised) {
        ShareDialog(
            titleRes = state.scenery?.sceneryNameRes,
            qrBitmap = qrBitmap,
            onUrlClicked = {
                val baseUrl = context.getString(R.string.url_wiki)
                val sceneryName = state.scenery?.let { context.getString(state.scenery.sceneryNameRes) }
                    ?.replace(" ", "_")
                val intent = Intent(Intent.ACTION_VIEW, "${baseUrl}$sceneryName".toUri())
                context.startActivity(intent)
                dialogState.isShareDialogRaised = false
            },
            onDismiss = { dialogState.isShareDialogRaised = false }
        )
    }

    if (dialogState.isJinxesDialogRaised) {
        JinxDialog(
            jinxes = state.jinxes,
            onDismiss = { dialogState.isJinxesDialogRaised = false }
        )
    }
}