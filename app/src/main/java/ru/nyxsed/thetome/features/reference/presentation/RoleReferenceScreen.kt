package ru.nyxsed.thetome.features.reference.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.RoleTypeMapper.getDisplayNameId
import ru.nyxsed.thetome.core.data.SceneryProvider
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.reference.RoleReference
import ru.nyxsed.thetome.ui.theme.DarkPurple

@Composable
fun RoleReferenceScreen(onBackClicked: () -> Unit) {
    val context = LocalContext.current
    val allRoles = remember(context) {
        val scenery = SceneryProvider.allScenery.flatMap { it.roles }
        (scenery + RoleProvider.allTravelers + RoleProvider.allFables)
            .distinctBy { it.roleName }
            .sortedBy { context.getString(it.roleName) }
    }
    val names = remember(context, allRoles) { allRoles.associateWith { context.getString(it.roleName) } }
    val abilities = remember(context, allRoles) { allRoles.associateWith { context.getString(it.ability) } }

    var query by rememberSaveable { mutableStateOf("") }
    var selectedTypeName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSceneryRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var detailRole by remember { mutableStateOf<Role?>(null) }

    val selectedType = selectedTypeName?.let { name ->
        RoleType.entries.firstOrNull { it.name == name }
    }
    val selectedScenery = SceneryProvider.allScenery.firstOrNull { it.sceneryNameRes == selectedSceneryRes }

    val filtered = remember(allRoles, names, abilities, query, selectedTypeName, selectedSceneryRes) {
        RoleReference.filter(
            roles = allRoles,
            query = query,
            type = selectedType,
            scenery = selectedScenery,
            nameOf = { names.getValue(it) },
            abilityOf = { abilities.getValue(it) },
        )
    }

    ReferenceScaffold(
        titleRes = R.string.text_role_reference,
        onBackClicked = onBackClicked,
        header = {
            RoleReferenceFilters(
                query = query,
                onQueryChange = { query = it },
                selectedType = selectedType,
                onTypeChange = { selectedTypeName = it?.name },
                selectedSceneryRes = selectedSceneryRes,
                onSceneryChange = { selectedSceneryRes = it },
            )
        },
    ) {
        if (filtered.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.reference_empty),
                    color = DarkPurple,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            roleItems(filtered, onRoleClick = { detailRole = it })
        }
    }

    detailRole?.let { role ->
        RoleDetailDialog(role = role, onDismiss = { detailRole = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleReferenceFilters(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedType: RoleType?,
    onTypeChange: (RoleType?) -> Unit,
    selectedSceneryRes: Int?,
    onSceneryChange: (Int?) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.reference_search)) },
            singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedType == null,
                onClick = { onTypeChange(null) },
                label = { Text(stringResource(R.string.text_all)) },
            )
            RoleType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { onTypeChange(type) },
                    label = { Text(stringResource(type.getDisplayNameId())) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedSceneryRes == null,
                onClick = { onSceneryChange(null) },
                label = { Text(stringResource(R.string.reference_all_sceneries)) },
            )
            SceneryProvider.allScenery.forEach { scenery ->
                FilterChip(
                    selected = selectedSceneryRes == scenery.sceneryNameRes,
                    onClick = { onSceneryChange(scenery.sceneryNameRes) },
                    label = { Text(stringResource(scenery.sceneryNameRes)) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
