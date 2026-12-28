package ru.nyxsed.thetome.core.domain.reference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.SceneryProvider
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType

class RoleReferenceTest {

    private val chef = RoleProvider.Chef
    private val washerwoman = RoleProvider.Washerwoman
    private val imp = RoleProvider.Imp
    private val mayor = RoleProvider.Mayor
    private val roles = listOf(chef, washerwoman, imp, mayor)

    private val names = mapOf(
        chef to "Chef",
        washerwoman to "Washerwoman",
        imp to "Imp",
        mayor to "Mayor",
    )
    private val abilities = mapOf(
        chef to "How many pairs of evil players sit next to each other",
        washerwoman to "You start knowing that 1 of 2 players is a Townsfolk",
        imp to "Each night, choose a player: they die",
        mayor to "If only 3 players live and no execution occurs, your team wins",
    )

    private fun filter(query: String = "", type: RoleType? = null, scenery: ru.nyxsed.thetome.core.domain.models.Scenery? = null) =
        RoleReference.filter(roles, query, type, scenery, { names.getValue(it) }, { abilities.getValue(it) })

    @Test
    fun `search matches name and ability ignoring case`() {
        assertEquals(listOf(chef), filter(query = "CHEF"))
        assertEquals(listOf(imp), filter(query = "they die"))
    }

    @Test
    fun `type and scenery filters combine`() {
        assertEquals(listOf(chef, washerwoman, mayor), filter(type = RoleType.TOWNSFOLK))
        assertEquals(listOf(chef, washerwoman, imp, mayor), filter(scenery = SceneryProvider.TroubleBrewing))
        assertEquals(listOf(imp), filter(query = "imp", type = RoleType.DEMON, scenery = SceneryProvider.TroubleBrewing))
        assertEquals(emptyList<Role>(), filter(scenery = SceneryProvider.BadMoonRising))
    }

    @Test
    fun `jinxes are found for the role`() {
        val jinxed = RoleReference.jinxesFor(mayor).flatMap { jinx -> jinx.roles.map { it.roleName } }
        assertTrue(mayor.roleName in jinxed)
        assertTrue(RoleProvider.Leviathan.roleName in jinxed)
    }
}
