package ru.nyxsed.thetome.features.reference.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.SceneryProvider

@Composable
fun RoleReferenceScreen(onBackClicked: () -> Unit) {
    val context = LocalContext.current
    val roles = remember(context) {
        val scenery = SceneryProvider.allScenery.flatMap { it.roles }
        (scenery + RoleProvider.allTravelers + RoleProvider.allFables)
            .distinctBy { it.roleName }
            .sortedBy { context.getString(it.roleName) }
    }

    ReferenceScaffold(R.string.text_role_reference, onBackClicked) {
        roleItems(roles)
    }
}
