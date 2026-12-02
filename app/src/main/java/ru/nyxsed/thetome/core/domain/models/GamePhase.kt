package ru.nyxsed.thetome.core.domain.models

enum class GamePhase {
    PREPARE, FIRST_NIGHT, SECOND_NIGHT, DAY
}

val GamePhase?.isNight: Boolean
    get() = this == GamePhase.FIRST_NIGHT || this == GamePhase.SECOND_NIGHT
