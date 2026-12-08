package com.tiagohenriques.project.timermasterlab.data.shared

import com.tiagohenriques.project.timermasterlab.data.models.Athlete

data class SharedAthlete(
    val key: String,
    val name: String,
    val dateOfBirth: String?,
    val gender: String,
    val category: Int,
    val startOrder: Int,
    val distanceMeters: Int,
    val startedAt: Long? = null,
    val duration: Long? = null,
    val ignored: Boolean = false,
) {
    fun asAthlete(id: Long) = Athlete(
        id = id,
        name = name,
        dateOfBirth = dateOfBirth,
        gender = gender,
        category = category,
    )
}

data class SharedTrial(
    val createdAt: Long,
    val ended: Boolean = false,
    val endedEarly: Boolean = false,
    val athletes: List<SharedAthlete>,
)

enum class SharedAction { START, STOP, IGNORE, RESET, END }

fun SharedTrial.applyAction(action: SharedAction, athleteKey: String?, now: Long): SharedTrial {
    require(!ended) { "The race has already ended." }
    if (action == SharedAction.END) {
        return copy(
            ended = true,
            endedEarly = true,
            athletes = athletes.map {
                when {
                    it.startedAt == null -> it.copy(ignored = true)
                    it.duration == null -> {
                        require(now > it.startedAt) { "The stop time must be after the start time." }
                        it.copy(duration = now - it.startedAt)
                    }
                    else -> it
                }
            },
        )
    }

    val index = athletes.indexOfFirst { it.key == athleteKey }
    require(index >= 0) { "Athlete not found." }
    val athlete = athletes[index]
    val updated = when (action) {
        SharedAction.START -> {
            require(!athlete.ignored && athlete.startedAt == null) { "Athlete has already started or been excluded." }
            athlete.copy(startedAt = now)
        }
        SharedAction.STOP -> {
            val start = requireNotNull(athlete.startedAt) { "Athlete has not started." }
            require(athlete.duration == null) { "Athlete has already finished." }
            require(now > start) { "The stop time must be after the start time." }
            athlete.copy(duration = now - start)
        }
        SharedAction.IGNORE -> {
            require(!athlete.ignored && athlete.startedAt == null) { "Athlete has already started or been excluded." }
            athlete.copy(ignored = true)
        }
        SharedAction.RESET -> {
            require(athlete.startedAt != null && athlete.duration == null) { "Athlete is not running." }
            athlete.copy(startedAt = null)
        }
        SharedAction.END -> error("Handled above")
    }
    val next = athletes.toMutableList().apply { set(index, updated) }
    return copy(athletes = next, ended = next.all { it.ignored || it.duration != null })
}
