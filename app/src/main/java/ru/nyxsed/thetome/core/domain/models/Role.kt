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
    val nightPriority: Int,
)

enum class RoleType {
    TOWNSFOLK,
    OUTSIDER,
    MINION,
    DEMON,
    TRAVELLER,
    FABLED,
}