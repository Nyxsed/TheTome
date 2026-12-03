package ru.nyxsed.thetome.features.reference.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleTypeMapper.getDisplayNameId
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.features.game.presentation.components.PlainIconButton
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** A reference screen: a back arrow with a title above a scrolling list. */
@Composable
fun ReferenceScaffold(
    titleRes: Int,
    onBackClicked: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    GameScreenBackground(null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                WindowInsets.safeDrawing
                    .only(WindowInsetsSides.Top)
                    .asPaddingValues()
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlainIconButton(
                    onClick = onBackClicked,
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "back",
                            modifier = Modifier.size(32.dp),
                            tint = DarkPurple
                        )
                    }
                )
                Spacer(Modifier.width(16.dp))
                Text(stringResource(titleRes), fontSize = 22.sp, color = Color.Black)
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

/** Roles with their abilities, grouped by type. */
fun LazyListScope.roleItems(roles: List<Role>, keyPrefix: String = "") {
    RoleType.entries.forEach { type ->
        val rolesOfType = roles.filter { it.type == type }
        if (rolesOfType.isNotEmpty()) {
            item(key = "$keyPrefix$type") {
                Text(stringResource(type.getDisplayNameId()), fontSize = 18.sp, color = DarkPurple)
            }
            rolesOfType.forEach { role ->
                item(key = "$keyPrefix${role.roleName}") { RoleRow(role) }
            }
        }
    }
}

@Composable
private fun RoleRow(role: Role) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(role.iconRes),
            contentDescription = null,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(role.roleName), fontSize = 16.sp, color = Color.Black)
            Text(stringResource(role.ability), fontSize = 14.sp, color = Color.DarkGray)
        }
    }
}
