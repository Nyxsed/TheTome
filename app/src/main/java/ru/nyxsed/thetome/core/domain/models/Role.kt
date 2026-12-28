package ru.nyxsed.thetome.core.domain.models


import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import kotlinx.serialization.Serializable

@Serializable
data class Role(
    val type: RoleType,
    val tokens: List<Token> = emptyList(),
    @Serializable(with = ResourceIdSerializer::class)
    @StringRes val roleName: Int,
    @Serializable(with = ResourceIdSerializer::class)
    @StringRes val ability: Int,
    @Serializable(with = ResourceIdSerializer::class)
    @StringRes val prepareActionId: Int = 0,
    @Serializable(with = ResourceIdSerializer::class)
    @StringRes val firstNightActionId: Int = 0,
    @Serializable(with = ResourceIdSerializer::class)
    @StringRes val secondNightActionId: Int = 0,
    @Serializable(with = ResourceIdSerializer::class)
    @StringRes val dayActionId: Int = 0,
    @Serializable(with = ResourceIdSerializer::class)
    @DrawableRes val iconRes: Int,
    /** Order of this role's hint in the first night; 999 when it does not wake. */
    val firstNightPriority: Int = -1,
    /** Order of this role's hint in other nights; 999 when it does not wake. */
    val otherNightPriority: Int = -1,
    /** Kept to read games saved before the night priorities were split. */
    val nightPriority: Int = 999,
) {
    fun priorityFor(phase: GamePhase): Int = when (phase) {
        GamePhase.FIRST_NIGHT -> firstNightPriority.takeIf { it >= 0 } ?: nightPriority
        GamePhase.SECOND_NIGHT -> otherNightPriority.takeIf { it >= 0 } ?: nightPriority
        else -> 999
    }
}

enum class RoleType {
    TOWNSFOLK,
    OUTSIDER,
    MINION,
    DEMON,
    TRAVELLER,
    FABLED,
}