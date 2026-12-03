package ru.nyxsed.thetome.features.reference.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import ru.nyxsed.thetome.core.domain.models.Scenery
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Every scenery, a tap shows its roles and the link to its wiki page. */
@Composable
fun SceneryReferenceScreen(onBackClicked: () -> Unit) {
    var expandedName by rememberSaveable { mutableStateOf<Int?>(null) }
    val uriHandler = LocalUriHandler.current
    val wikiUrl = stringResource(R.string.url_wiki)
    val openWiki = { page: String ->
        // fails on a device without a browser, there is nothing to open then
        // both wikis title the page "Sects & Violets", unlike the name shown in the app
        val title = page.replace(" and ", " & ").replace("&", "%26").replace(" ", "_")
        runCatching { uriHandler.openUri(wikiUrl + title) }
        Unit
    }

    ReferenceScaffold(R.string.text_scenery_reference, onBackClicked) {
        item(key = "wiki") {
            WikiLink(stringResource(R.string.text_wiki_main)) { openWiki("") }
        }
        SceneryProvider.allScenery.forEach { scenery ->
            val expanded = expandedName == scenery.sceneryNameRes
            item(key = "scenery${scenery.sceneryNameRes}") {
                SceneryRow(scenery) {
                    expandedName = if (expanded) null else scenery.sceneryNameRes
                }
            }
            if (expanded) {
                item(key = "wiki${scenery.sceneryNameRes}") {
                    val name = stringResource(scenery.sceneryNameRes)
                    WikiLink(stringResource(R.string.text_open_wiki)) { openWiki(name) }
                }
                roleItems(scenery.roles, keyPrefix = "${scenery.sceneryNameRes}:")
            }
        }
    }
}

@Composable
private fun SceneryRow(scenery: Scenery, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(scenery.iconRes),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = Color.Unspecified
        )
        Spacer(Modifier.width(16.dp))
        Text(stringResource(scenery.sceneryNameRes), fontSize = 18.sp, color = Color.Black)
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
