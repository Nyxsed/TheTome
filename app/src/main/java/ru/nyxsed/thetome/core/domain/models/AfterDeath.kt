package ru.nyxsed.thetome.core.domain.models

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider

/** What happens to the ability of a role when its player dies. */
enum class AfterDeath {
    /** The ability is lost, the rule for almost every role. */
    NEVER,

    /** Something happens because of the death, until the end of the following day and night. */
    ON_DEATH,

    /** The ability keeps working while dead. */
    ALWAYS,
}

// Derived from the role name instead of being stored in Role: saved games keep whole roles.
// Source: wiki.bloodontheclocktower.com, Glossary and the character pages.
private val alwaysRoles by lazy {
    with(RoleProvider) { listOf(Spy, Recluse, Zombuul) }.map { it.roleName }.toSet()
}

private val onDeathRoles by lazy {
    with(RoleProvider) {
        listOf(Ravenkeeper, Sage, Barber, Moonchild, Klutz, Sweetheart, Saint, Goblin, Imp)
    }.map { it.roleName }.toSet()
}

/** These care only about a death at night. */
private val nightDeathRoles by lazy {
    with(RoleProvider) { listOf(Ravenkeeper, Sage, Imp) }.map { it.roleName }.toSet()
}

val Role.afterDeath: AfterDeath
    get() = when (roleName) {
        in alwaysRoles -> AfterDeath.ALWAYS
        in onDeathRoles -> AfterDeath.ON_DEATH
        else -> AfterDeath.NEVER
    }

/** Tokens that let a dead player keep the ability, whatever the role. */
private val abilityTokens by lazy {
    listOf(TokenProvider.VigormortisHasAbility, TokenProvider.BoneCollectorHasAbility)
}

/** Position of a phase on the game's timeline: night N is followed by day N+1. */
private fun phaseNumber(day: Int, phase: GamePhase): Int =
    if (phase == GamePhase.DAY) day * 2 - 1 else day * 2

/**
 * Why the ability of this dead player still matters at the given moment.
 * [AfterDeath.NEVER] for living players too.
 */
fun Player.deadAbility(currentDay: Int, currentPhase: GamePhase): AfterDeath {
    val role = role
    if (isAlive || role == null) return AfterDeath.NEVER
    if (tokens.any { it in abilityTokens }) return AfterDeath.ALWAYS
    if (role.afterDeath != AfterDeath.ON_DEATH) return role.afterDeath

    // games saved before the moment of death was recorded
    val day = deathDay ?: return AfterDeath.NEVER
    val phase = deathPhase ?: return AfterDeath.NEVER
    if (role.roleName in nightDeathRoles && !phase.isNight) return AfterDeath.NEVER

    val passed = phaseNumber(currentDay, currentPhase) - phaseNumber(day, phase)
    return if (passed <= 2) AfterDeath.ON_DEATH else AfterDeath.NEVER
}
