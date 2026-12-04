package com.tiagohenriques.project.timermasterlab.ui.subScreens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiagohenriques.project.timermasterlab.logging.AppLogger
import com.tiagohenriques.project.timermasterlab.data.models.Athlete
import com.tiagohenriques.project.timermasterlab.data.models.SessionResult
import com.tiagohenriques.project.timermasterlab.data.repositories.AthletesRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.SessionRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.SessionResultRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.StartListEntryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class GroupRaceUiState(
    val draft: List<DraftGroupRaceItem> = emptyList(),
    val hasEnded: Boolean = false,
    val abortRequested: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
)

data class DraftGroupRaceItem(
    val sessionId: Long = 0L,
    val athlete: Athlete,
    val result: SessionResult?,
    val startOrder: Int,
    val distance: Float
)

class BeginGroupRaceViewModel(
    private val sessionResultRepo: SessionResultRepository,
    private val sessionRepo: SessionRepository,
    private val athletesRepo: AthletesRepository,
    private val startListRepo: StartListEntryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GroupRaceUiState())
    val uiState: StateFlow<GroupRaceUiState> = _uiState.asStateFlow()

    private val _sessionTime = MutableStateFlow(0L)
    val sessionTime: StateFlow<Long> = _sessionTime.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private var globalTimerJob: Job? = null
    private var sessionStartTime: Long = 0L
    private var lastWrite: Job? = null

    init {
        viewModelScope.launch {
            val startListEntries = startListRepo.getGroupRaceStartList().first()
            val allAthletes = athletesRepo.getAllAthletesOnce()
            val athletesMap = allAthletes.associateBy { it.id }
            val sessionId = sessionRepo.startGroupRaceSession()

            val draftItems = startListEntries.map { entry ->
                val athlete = athletesMap[entry.athleteId]!!
                DraftGroupRaceItem(
                    sessionId = sessionId,
                    athlete = athlete,
                    result = null,
                    startOrder = entry.startOrder,
                    distance = entry.distanceMeters
                )
            }.sortedBy { it.startOrder }

            _uiState.value = GroupRaceUiState(draft = draftItems)
        }
    }

    fun startAthletes(group: Int) {
        if (_uiState.value.abortRequested || _uiState.value.hasEnded) return
        val now = System.currentTimeMillis()

        if (globalTimerJob == null) {
            sessionStartTime = now
            globalTimerJob = viewModelScope.launch {
                while (true) {
                    delay(100L)
                    val tick = System.currentTimeMillis()
                    _nowMillis.value = tick
                    _sessionTime.value = tick - sessionStartTime
                }
            }
        }

        val currentDraft = _uiState.value.draft
        val groupItems = currentDraft.filter { it.startOrder == group }

        groupItems.forEach { item ->

            val updatedResult = item.result ?: SessionResult(
                sessionId = item.sessionId,
                athleteId = item.athlete.id,
                startOrder = item.startOrder,
                distance = item.distance.toInt(),
                startedAt = now,
                duration = 0L
            )

            queueWrite {
                sessionResultRepo.update(updatedResult)
            }
        }

        _uiState.update { state ->
            val updatedDraft = state.draft.map { draftItem ->
                if (draftItem.startOrder == group) {
                    val updatedResult = draftItem.result ?: SessionResult(
                        sessionId = draftItem.sessionId,
                        athleteId = draftItem.athlete.id,
                        startOrder = draftItem.startOrder,
                        distance = draftItem.distance.toInt(),
                        startedAt = now,
                        duration = 0L
                    )
                    draftItem.copy(result = updatedResult)
                } else {
                    draftItem
                }
            }
            state.copy(draft = updatedDraft)
        }
    }

    fun stopAthlete(item: DraftGroupRaceItem) {
        if (_uiState.value.abortRequested || _uiState.value.hasEnded) return
        val current = _uiState.value.draft.firstOrNull { it.athlete.id == item.athlete.id } ?: return
        val result = current.result ?: return
        val startedAt = result.startedAt ?: return
        if (result.duration != null && result.duration > 0L) return

        val now = System.currentTimeMillis()
        val duration = (now - startedAt).coerceAtLeast(1L)

        queueWrite {
            sessionResultRepo.update(result.copy(duration = duration))
        }

        _uiState.update { state ->
            val updatedDraft = state.draft.map {
                if (it.athlete.id == item.athlete.id) it.copy(result = it.result?.copy(duration = duration))
                else it
            }
            val finishedAll = updatedDraft.all { dr ->
                val r = dr.result
                r != null && r.startedAt != null && r.duration != null && r.duration > 0L
            }

            if (finishedAll) {
                globalTimerJob?.cancel()
                globalTimerJob = null
                viewModelScope.launch {
                    enforceMaxSessions()
                }
            }

            state.copy(draft = updatedDraft, hasEnded = finishedAll)
        }
    }

    private fun queueWrite(write: suspend () -> Unit) {
        val previous = lastWrite
        lastWrite = viewModelScope.launch {
            previous?.join()
            write()
        }
    }

    fun abortTrial() {
        val state = _uiState.value
        if (state.hasEnded || state.isSaving || state.draft.isEmpty()) return
        val now = System.currentTimeMillis()
        globalTimerJob?.cancel()
        globalTimerJob = null
        if (!state.abortRequested && sessionStartTime != 0L) _sessionTime.value = now - sessionStartTime
        _nowMillis.value = now
        val frozenDraft = state.draft.map { item ->
            val result = item.result
            val startedAt = result?.startedAt
            if (startedAt != null && (result.duration ?: 0L) <= 0L) {
                item.copy(result = result.copy(duration = (now - startedAt).coerceAtLeast(1L)))
            } else item
        }
        _uiState.value = state.copy(
            draft = frozenDraft,
            abortRequested = true,
            isSaving = true,
            saveError = false,
        )
        viewModelScope.launch {
            try {
                lastWrite?.join()
                sessionResultRepo.saveAbortedSession(
                    frozenDraft.first().sessionId,
                    frozenDraft.mapNotNull { it.result?.takeIf { result -> result.startedAt != null } },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("BeginGroupRace", "Failed to save aborted session", e)
                _uiState.update { it.copy(isSaving = false, saveError = true) }
                return@launch
            }
            _uiState.update { it.copy(hasEnded = true, isSaving = false) }
            enforceMaxSessions()
        }
    }

    private suspend fun enforceMaxSessions(maxSessions: Int = 20) {
        fun parseDateToEpoch(dateStr: String): Long {
            if (dateStr.isBlank()) return 0L
            return try {
                dateStr.toLong()
            } catch (_: Throwable) {
                try {
                    Instant.parse(dateStr).toEpochMilli()
                } catch (_: Throwable) {
                    0L
                }
            }
        }

        val allSessions = sessionRepo.getAllTrialSessions().first()

        val completedSessions = allSessions.filter { session ->
            val results = sessionResultRepo.getSessionResultsBySessionId(session.sessionId).first()
            results.any { it.duration != null && it.duration > 0L }
        }

        if (completedSessions.size <= maxSessions) return
        val sortedByDateDesc = completedSessions.sortedByDescending { parseDateToEpoch(it.date) }

        val toDelete = sortedByDateDesc.drop(maxSessions)

        toDelete.forEach { session ->
            val results = sessionResultRepo.getSessionResultsBySessionId(session.sessionId).first()
            results.forEach { sessionResultRepo.delete(it) }
            sessionRepo.delete(session)
        }
    }
}
