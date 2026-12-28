package ru.nyxsed.thetome.features.reference.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.SceneryProvider
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.Scenery
import ru.nyxsed.thetome.core.domain.online.wikiPageUrl
import ru.nyxsed.thetome.ui.theme.DarkPurple
import ru.nyxsed.thetome.ui.theme.ScreenCard

/** Every scenery, a tap shows its roles and each entry links to its wiki page. */
@Composable
fun SceneryReferenceScreen(onBackClicked: () -> Unit) {
    var expandedName by rememberSaveable { mutableStateOf<Int?>(null) }
    var detailRole by remember { mutableStateOf<Role?>(null) }
    val uriHandler = LocalUriHandler.current
    val wikiUrl = stringResource(R.string.url_wiki)
    val openWiki = { page: String ->
        // fails on a device without a browser, there is nothing to open then
        runCatching { uriHandler.openUri(wikiPageUrl(wikiUrl, page)) }
        Unit
    }

    ReferenceScaffold(R.string.text_scenery_reference, onBackClicked) {
        item(key = "wiki") {
            WikiLink(stringResource(R.string.text_wiki_main)) { openWiki("") }
        }
        SceneryProvider.allScenery.forEach { scenery ->
            val expanded = expandedName == scenery.sceneryNameRes
            item(key = "scenery${scenery.sceneryNameRes}") {
                SceneryRow(scenery, expanded) {
                    expandedName = if (expanded) null else scenery.sceneryNameRes
                }
            }
            if (expanded) {
                roleItems(
                    roles = scenery.roles,
                    keyPrefix = "${scenery.sceneryNameRes}:",
                    onRoleClick = { detailRole = it },
                )
            }
        }
    }

    detailRole?.let { role ->
        RoleDetailDialog(role = role, onDismiss = { detailRole = null })
    }
}

@Composable
private fun SceneryRow(scenery: Scenery, expanded: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ScreenCard,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(scenery.iconRes),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = Color.Unspecified
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(scenery.sceneryNameRes),
                fontSize = 18.sp,
                color = Color.Black,
                modifier = Modifier.weight(1f)
            )
            WikiTextButton(stringResource(scenery.sceneryNameRes))
            Icon(
                imageVector = if (expanded) {
                    Icons.Filled.KeyboardArrowUp
                } else {
                    Icons.Filled.KeyboardArrowDown
                },
                contentDescription = null,
                tint = DarkPurple
            )
        }
    }
}

@Composable
private fun WikiLink(title: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = DarkPurple)
    ) {
        Text(title, fontSize = 16.sp)
    }
}
