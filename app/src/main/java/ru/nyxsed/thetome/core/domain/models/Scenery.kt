package ru.nyxsed.thetome.core.domain.models

import androidx.annotation.DrawableRes
import kotlinx.serialization.Serializable

@Serializable
data class Scenery(
    @Serializable(with = ResourceIdSerializer::class)
    val sceneryNameRes: Int,
    @Serializable(with = ResourceIdSerializer::class)
    @DrawableRes val iconRes: Int = 0,
    val maxPlayers: Int = 15,
    val roles: List<Role>
)