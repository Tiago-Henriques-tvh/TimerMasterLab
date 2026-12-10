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
    val raceType: String? = null,
    val participants: Map<String, Boolean>? = null,
) {
    val isGroupRace: Boolean get() = raceType == GROUP_RACE
    val participantCount: Int get() = participants.orEmpty().count { it.value }

    fun withParticipant(userId: String): SharedTrial {
        require(userId.isNotBlank()) { "A signed-in user is required to join a session." }
        return copy(participants = participants.orEmpty() + (userId to true))
    }

    fun requireRaceType(groupRace: Boolean) {
        require(raceType == null || raceType == GROUP_RACE) { "Unsupported shared race type." }
        require(isGroupRace == groupRace) {
            if (groupRace) "This code belongs to a time trial." else "This code belongs to a group race."
        }
    }

    companion object {
        const val GROUP_RACE = "group"
    }
}

enum class SharedAction { START, STOP, IGNORE, RESET, START_GROUP, RESET_GROUP, END }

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

    if (action == SharedAction.START_GROUP || action == SharedAction.RESET_GROUP) {
        requireRaceType(groupRace = true)
        val group = requireNotNull(athleteKey?.toIntOrNull()) { "Invalid group." }
        val members = athletes.filter { it.startOrder == group }
        require(members.isNotEmpty()) { "Group not found." }
        if (action == SharedAction.START_GROUP) {
            require(members.all { !it.ignored && it.startedAt == null }) { "Group has already started." }
        } else {
            require(members.all { it.startedAt != null && it.duration == null }) {
                "The group start cannot be cancelled after an athlete has finished."
            }
        }
        return copy(athletes = athletes.map {
            if (it.startOrder != group) it
            else it.copy(startedAt = if (action == SharedAction.START_GROUP) now else null)
        })
    }

    if (action == SharedAction.START || action == SharedAction.RESET || action == SharedAction.IGNORE) {
        requireRaceType(groupRace = false)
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
        SharedAction.END, SharedAction.START_GROUP, SharedAction.RESET_GROUP -> error("Handled above")
    }
    val next = athletes.toMutableList().apply { set(index, updated) }
    return copy(athletes = next, ended = next.all { it.ignored || it.duration != null })
}
