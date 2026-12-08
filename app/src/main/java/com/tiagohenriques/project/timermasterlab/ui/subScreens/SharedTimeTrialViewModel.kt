package com.tiagohenriques.project.timermasterlab.ui.subScreens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiagohenriques.project.timermasterlab.data.models.SessionResult
import com.tiagohenriques.project.timermasterlab.data.repositories.AthletesRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.SessionRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.StartListEntryRepository
import com.tiagohenriques.project.timermasterlab.data.shared.FirebaseConnection
import com.tiagohenriques.project.timermasterlab.data.shared.FirebaseSharedTrials
import com.tiagohenriques.project.timermasterlab.data.shared.SharedAction
import com.tiagohenriques.project.timermasterlab.data.shared.SharedAthlete
import com.tiagohenriques.project.timermasterlab.data.shared.SharedCodeCollisionException
import com.tiagohenriques.project.timermasterlab.data.shared.SharedTrial
import com.tiagohenriques.project.timermasterlab.logging.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SharedTimeTrialState(
    val code: String? = null,
    val trial: SharedTrial? = null,
    val connection: FirebaseConnection = FirebaseConnection(),
    val nowMillis: Long = System.currentTimeMillis(),
    val busy: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val recoveryCode: String? = null,
    val watching: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
)

class SharedTimeTrialViewModel(
    private val shared: FirebaseSharedTrials,
    private val athletes: AthletesRepository,
    private val startList: StartListEntryRepository,
    private val sessions: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SharedTimeTrialState())
    val state = _state.asStateFlow()
    private var watchJob: Job? = null
    private var connectionJob: Job? = null
    private var saving = false
    private var groupRace = false

    init {
        reconnect()
        viewModelScope.launch {
            while (true) {
                _state.update {
                    it.copy(nowMillis = System.currentTimeMillis() + (it.connection.clockOffsetMillis ?: 0L))
                }
                delay(100)
            }
        }
    }

    fun reconnect() {
        connectionJob?.cancel()
        _state.update { it.copy(connection = FirebaseConnection(), error = null) }
        connectionJob = viewModelScope.launch {
            try {
                shared.authenticate()
                shared.connection().collect { connection ->
                    _state.update { it.copy(connection = connection) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("SharedTimeTrial", "Firebase connection failed", e)
                _state.update { it.copy(error = e.message ?: "Could not connect to Firebase.") }
            }
        }
    }

    private fun currentTime(): Long? {
        val connection = _state.value.connection
        val offset = connection.clockOffsetMillis
        if (!connection.connected || offset == null) {
            _state.update { it.copy(error = "Waiting for a connection and clock synchronization.") }
            return null
        }
        return System.currentTimeMillis() + offset
    }

    fun create(groupRace: Boolean = false) {
        val now = currentTime() ?: return
        runOperation {
            val known = athletes.getAllAthletesOnce().associateBy { it.id }
            val list = if (groupRace) startList.getGroupRaceStartList().first() else startList.getTimeTrialStartList().first()
            val trial = SharedTrial(
                createdAt = now,
                raceType = if (groupRace) SharedTrial.GROUP_RACE else null,
                athletes = list.map { entry ->
                    val athlete = requireNotNull(known[entry.athleteId]) { "An athlete in the start list is missing." }
                    SharedAthlete(
                        key = entry.athleteId.toString(),
                        name = athlete.name,
                        dateOfBirth = athlete.dateOfBirth,
                        gender = athlete.gender,
                        category = athlete.category,
                        startOrder = entry.startOrder,
                        distanceMeters = entry.distanceMeters.toInt(),
                    )
                }.sortedBy { it.startOrder },
            )
            require(trial.athletes.isNotEmpty()) { "Add athletes to the ${if (groupRace) "group race" else "time-trial"} start list first." }
            repeat(5) {
                val code = shared.newCode()
                _state.update { it.copy(recoveryCode = code) }
                try {
                    shared.create(code, trial)
                } catch (_: SharedCodeCollisionException) {
                    _state.update { it.copy(recoveryCode = null) }
                    return@repeat
                }
                _state.update { it.copy(recoveryCode = null) }
                this@SharedTimeTrialViewModel.groupRace = groupRace
                watch(code)
                return@runOperation
            }
            throw IllegalStateException("Could not find an available session code. Please try again.")
        }
    }

    fun join(input: String, groupRace: Boolean = false) {
        if (currentTime() == null) return
        val code = FirebaseSharedTrials.normalizeCode(input)
        runOperation {
            FirebaseSharedTrials.requireValidCode(code)
            requireNotNull(shared.read(code)) { "Session not found. Check the code." }.requireRaceType(groupRace)
            this@SharedTimeTrialViewModel.groupRace = groupRace
            watch(code)
        }
    }

    private fun watch(code: String, retainTrial: Boolean = false) {
        watchJob?.cancel()
        _state.update {
            if (retainTrial) it.copy(watching = false, error = null)
            else it.copy(code = code, trial = null, saved = false, watching = false, saveError = null)
        }
        watchJob = viewModelScope.launch {
            try {
                shared.observe(code).collect { trial ->
                    trial?.requireRaceType(groupRace)
                    _state.update {
                        it.copy(trial = trial, watching = trial != null, error = if (trial == null) "This shared session was deleted." else null)
                    }
                    if (trial?.ended == true && !_state.value.saved) save(code, trial)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("SharedTimeTrial", "Shared session listener failed", e)
                _state.update { it.copy(watching = false, error = e.message ?: "Could not receive shared session updates.") }
            }
        }
    }

    fun retryWatching() {
        val code = _state.value.code ?: return
        watch(code, retainTrial = true)
    }

    private suspend fun save(code: String, trial: SharedTrial) {
        if (saving) return
        saving = true
        _state.update { it.copy(saving = true, saveError = null) }
        try {
            sessions.saveSharedTrial(code, trial)
            _state.update { it.copy(saved = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("SharedTimeTrial", "Could not save shared session locally", e)
            _state.update { it.copy(saveError = "Could not save results on this phone. Retry saving.") }
        } finally {
            saving = false
            _state.update { it.copy(saving = false) }
        }
    }

    fun act(action: SharedAction, key: String? = null) {
        if (!_state.value.watching) {
            _state.update { it.copy(error = "Shared session updates are unavailable. Rejoin the session.") }
            return
        }
        val now = currentTime() ?: return
        val code = _state.value.code ?: return
        runOperation { shared.act(code, action, key, now, groupRace) }
    }

    fun retrySave() {
        val state = _state.value
        val code = state.code ?: return
        val trial = state.trial?.takeIf { it.ended } ?: return
        viewModelScope.launch { save(code, trial) }
    }

    private fun runOperation(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("SharedTimeTrial", "Shared race operation failed", e)
                _state.update { it.copy(error = e.message ?: "Shared race operation failed.") }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}

fun SharedTrial.toDraft(): List<DraftTimeTrialItem> {
    val startedOrder = athletes.filter { it.startedAt != null }
        .sortedWith(compareBy<SharedAthlete> { it.startedAt }.thenBy { it.startOrder })
        .mapIndexed { index, item -> item.key to index }.toMap()
    return athletes.mapIndexed { index, item ->
        val id = index.toLong() + 1
        DraftTimeTrialItem(
            athlete = item.asAthlete(id),
            result = item.startedAt?.let {
                SessionResult(0L, id, item.startOrder, item.distanceMeters, it, item.duration)
            },
            startOrder = item.startOrder,
            distance = item.distanceMeters.toFloat(),
            isIgnored = item.ignored,
            actualStartOrder = startedOrder[item.key],
        )
    }
}

fun SharedTrial.toGroupDraft(): List<DraftGroupRaceItem> =
    athletes.mapIndexedNotNull { index, item ->
        if (item.ignored) return@mapIndexedNotNull null
        val id = index.toLong() + 1
        DraftGroupRaceItem(
            athlete = item.asAthlete(id),
            result = item.startedAt?.let {
                SessionResult(0L, id, item.startOrder, item.distanceMeters, it, item.duration)
            },
            startOrder = item.startOrder,
            distance = item.distanceMeters.toFloat(),
        )
    }
