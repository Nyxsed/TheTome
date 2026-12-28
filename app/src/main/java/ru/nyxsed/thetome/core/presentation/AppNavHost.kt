package ru.nyxsed.thetome.core.presentation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import ru.nyxsed.thetome.ui.theme.DarkPurple
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.presentation.components.AppSettingsButton
import ru.nyxsed.thetome.features.appsettings.presentation.AppSettingsScreen
import ru.nyxsed.thetome.features.card.presentation.CardScreen
import ru.nyxsed.thetome.features.game.presentation.GameScreen
import ru.nyxsed.thetome.features.journal.presentation.JournalScreen
import ru.nyxsed.thetome.features.lobby.presentation.RoomScreen
import ru.nyxsed.thetome.features.pickrole.presentation.PickRoleScreen
import ru.nyxsed.thetome.features.reference.presentation.RoleReferenceScreen
import ru.nyxsed.thetome.features.reference.presentation.SceneryReferenceScreen
import ru.nyxsed.thetome.features.settings.presentation.SettingsScreen
import ru.nyxsed.thetome.features.start.presentation.StartScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
) {
    // back to the game screen already open, otherwise a new one replacing the online screens
    val openGame = {
        if (!navController.popBackStack("game", inclusive = false)) {
            navController.navigate("game") { popUpTo("lobby") { inclusive = true } }
        }
    }

    val route = navController.currentBackStackEntryAsState().value?.destination?.route

    // only the game screen has a night background
    var isGameAtNight by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // the default cross-fade takes 700 ms, which feels slow
        val fade = tween<Float>(durationMillis = 250)
        NavHost(
            navController = navController,
            startDestination = "start",
            enterTransition = { fadeIn(fade) },
            exitTransition = { fadeOut(fade) },
            popEnterTransition = { fadeIn(fade) },
            popExitTransition = { fadeOut(fade) },
        ) {
            composable("start") {
                StartScreen(
                    onNewGameClicked = { navController.navigate("settings") },
                    onRestoreGameClicked = { navController.navigate("game") },
                )
            }
            composable("settings") {
                SettingsScreen(
                    onStartGameClicked = { pickRoleEnabled ->
                        navController.navigate(if (pickRoleEnabled) "pick_role" else "game") {
                            // a new game replaces the previous one instead of stacking another
                            popUpTo("start") { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onLobbyClicked = { navController.navigate("lobby") }
                )
            }
            composable("app_settings") {
                AppSettingsScreen(
                    onBackClicked = { navController.popBackStack() },
                    onRoleReferenceClicked = { navController.navigate("role_reference") { launchSingleTop = true } },
                    onSceneryReferenceClicked = { navController.navigate("scenery_reference") { launchSingleTop = true } },
                )
            }
            composable("role_reference") {
                RoleReferenceScreen(onBackClicked = { navController.popBackStack() })
            }
            composable("scenery_reference") {
                SceneryReferenceScreen(onBackClicked = { navController.popBackStack() })
            }
            // one screen, "roles" only opens it with the roles already shown
            listOf("lobby", "roles").forEach { room ->
                composable(room) {
                    RoomScreen(
                        startWithRoles = room == "roles",
                        onToGame = openGame,
                        onNewGame = { navController.navigate("settings") },
                    )
                }
            }
            composable("pick_role") {
                PickRoleScreen(
                    onNewGameClicked = {
                        navController.navigate("game") {
                            popUpTo("start") { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onRoleClicked = { stringResourceId, roles ->
                        val cleanRoles = roles?.filterNotNull()
                        val rolesJson = Json.encodeToString(cleanRoles)
                        navController.navigate("card/$stringResourceId/$rolesJson/true")
                    },
                    onDoublePressBack = {
                        navController.popBackStack()
                    }
                )
            }
            composable("journal") {
                JournalScreen(onBackClicked = { navController.popBackStack() })
            }
            composable("game") {
                GameScreen(
                    onJournalClicked = { navController.navigate("journal") { launchSingleTop = true } },
                    onEditGameClicked = { navController.navigate("settings") { launchSingleTop = true } },
                    onLobbyClicked = { navController.navigate("lobby") },
                    onRolesClicked = { navController.navigate("roles") },
                    onCardClicked = { stringResourceId, roles ->
                        val cleanRoles = roles?.filterNotNull()
                        val rolesJson = Json.encodeToString(cleanRoles)
                        navController.navigate("card/$stringResourceId/$rolesJson/false")
                    },
                    onNightChanged = { isGameAtNight = it },
                    onDoublePressBack = {
                        // the second back returns to the start screen instead of closing the app
                        if (!navController.popBackStack("start", inclusive = false)) {
                            navController.navigate("start") {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
            composable(
                "card/{stringResourceId}/{rolesJson}/{haveButton}",
                arguments = listOf(
                    navArgument("stringResourceId") { type = NavType.IntType },
                    navArgument("rolesJson") { type = NavType.StringType },
                    navArgument("haveButton") { type = NavType.BoolType }
                )) { backStackEntry ->
                val stringResourceId = backStackEntry.arguments?.getInt("stringResourceId") ?: 0
                val rolesJson = backStackEntry.arguments?.getString("rolesJson") ?: "[]"
                val roles = Json.decodeFromString<List<Role>>(rolesJson)
                val haveButton = backStackEntry.arguments?.getBoolean("haveButton") ?: false
                CardScreen(
                    stringResourceId = stringResourceId,
                    roles = roles,
                    haveButton = haveButton,
                    onDoublePressBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        // the same corner on every screen, drawn over its content
        if (route != null && route !in listOf("app_settings", "role_reference", "scenery_reference")) {
            AppSettingsButton(
                tint = if (route == "game" && isGameAtNight) Color.White else DarkPurple,
                onClick = { navController.navigate("app_settings") { launchSingleTop = true } },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues())
                    .padding(top = 12.dp, end = 12.dp)
            )
        }
    }
}
