package ru.nyxsed.thetome.features.reference.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleTypeMapper.getDisplayNameId
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.online.wikiPageUrl
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.features.game.presentation.components.PlainIconButton
import ru.nyxsed.thetome.ui.theme.DarkPurple
import ru.nyxsed.thetome.ui.theme.ScreenCard

/** A reference screen: a back arrow with a title above a scrolling list. */
@Composable
fun ReferenceScaffold(
    titleRes: Int,
    onBackClicked: () -> Unit,
    header: @Composable ColumnScope.() -> Unit = {},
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
                .fillMaxHeight()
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
                            contentDescription = stringResource(R.string.text_back),
                            modifier = Modifier.size(32.dp),
                            tint = DarkPurple
                        )
                    }
                )
                Spacer(Modifier.width(16.dp))
                Text(stringResource(titleRes), fontSize = 22.sp, color = Color.Black)
            }

            header()

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

/** A light card on the background, so reference entries do not blend into it. */
@Composable
fun ReferenceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = ScreenCard,
            content = row,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = ScreenCard,
            content = row,
        )
    }
}

/** A small link that opens [title] on the wiki in the language of the app. */
@Composable
fun WikiTextButton(title: String, label: String? = null) {
    val uriHandler = LocalUriHandler.current
    val wikiUrl = stringResource(R.string.url_wiki)
    TextButton(
        onClick = {
            // fails on a device without a browser, there is nothing to open then
            runCatching { uriHandler.openUri(wikiPageUrl(wikiUrl, title)) }
        },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label ?: stringResource(R.string.text_wiki), fontSize = 14.sp)
    }
}

/** Roles with their abilities, grouped by type. */
fun LazyListScope.roleItems(
    roles: List<Role>,
    keyPrefix: String = "",
    onRoleClick: ((Role) -> Unit)? = null,
) {
    RoleType.entries.forEach { type ->
        val rolesOfType = roles.filter { it.type == type }
        if (rolesOfType.isNotEmpty()) {
            item(key = "$keyPrefix$type") {
                Text(
                    text = stringResource(type.getDisplayNameId()),
                    fontSize = 18.sp,
                    color = DarkPurple,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
            rolesOfType.forEach { role ->
                item(key = "$keyPrefix${role.roleName}") {
                    RoleRow(role, onClick = onRoleClick?.let { { it(role) } })
                }
            }
        }
    }
}

@Composable
private fun RoleRow(role: Role, onClick: (() -> Unit)?) {
    val name = stringResource(role.roleName)
    ReferenceCard(onClick = onClick) {
        Image(
            painter = painterResource(role.iconRes),
            contentDescription = null,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, fontSize = 16.sp, color = Color.Black)
            Text(
                text = stringResource(role.ability),
                fontSize = 14.sp,
                color = Color.DarkGray,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        WikiTextButton(name)
    }
}
