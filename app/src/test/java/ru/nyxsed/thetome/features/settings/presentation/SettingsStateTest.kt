package ru.nyxsed.thetome.features.settings.presentation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.RoleType

class SettingsStateTest {

    private val distribution = mapOf(
        RoleType.TOWNSFOLK to 3,
        RoleType.OUTSIDER to 0,
        RoleType.MINION to 1,
        RoleType.DEMON to 1,
    )

    @Test
    fun `roles matching the distribution are valid`() {
        val state = SettingsState(
            playerCount = 5,
            roleDistribution = distribution,
            chosenRoles = listOf(
                RoleProvider.Washerwoman,
                RoleProvider.Chef,
                RoleProvider.Empath,
                RoleProvider.Poisoner,
                RoleProvider.Imp,
            ),
        )

        assertTrue(state.hasValidRoleDistribution)
    }

    @Test
    fun `wrong count of a role type is invalid`() {
        val state = SettingsState(
            playerCount = 5,
            roleDistribution = distribution,
            chosenRoles = listOf(
                RoleProvider.Washerwoman,
                RoleProvider.Chef,
                RoleProvider.Saint,
                RoleProvider.Poisoner,
                RoleProvider.Imp,
            ),
        )

        assertFalse(state.hasValidRoleDistribution)
    }
}
