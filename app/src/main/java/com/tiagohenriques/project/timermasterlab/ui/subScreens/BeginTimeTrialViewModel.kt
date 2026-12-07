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

data class TimeTrialUiState(
    val draft: List<DraftTimeTrialItem> = emptyList(),
    val hasEnded: Boolean = false,
    val abortRequested: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
    val clockStarted: Boolean = false,
    val resettingStart: Boolean = false,
    val resetStartError: Boolean = false,
)

data class DraftTimeTrialItem(
    val sessionId: Long = 0L,
    val athlete: Athlete,
    val result: SessionResult?,
    val startOrder: Int,
    val distance: Float,
    val isIgnored: Boolean = false,
    val actualStartOrder: Int? = null,
)

private fun List<DraftTimeTrialItem>.isComplete(): Boolean =
    isNotEmpty() && all { item ->
        item.isIgnored ||
            item.result?.let { result ->
                result.startedAt != null && (result.duration ?: 0L) > 0L
            } == true
    }

class BeginTimeTrialViewModel(
    private val sessionResultRepo: SessionResultRepository,
    private val trialSessionRepo: SessionRepository,
    private val athletesRepo: AthletesRepository,
    private val startListRepo: StartListEntryRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TimeTrialUiState())
    val uiState: StateFlow<TimeTrialUiState> = _uiState.asStateFlow()

    private val _sessionTime = MutableStateFlow(0L)
    val sessionTime: StateFlow<Long> = _sessionTime.asStateFlow()

    private val _nowMillis = MutableStateFlow(clock())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private var globalTimerJob: Job? = null
    private var sessionStartTime: Long = 0L
    private var lastWrite: Job? = null
    private var nextStartOrder = 0

    init {
        viewModelScope.launch {
            val startListEntries = startListRepo.getTimeTrialStartList().first()
            val allAthletes = athletesRepo.getAllAthletesOnce()
            val athletesMap = allAthletes.associateBy { it.id }
            val sessionId = trialSessionRepo.startTimeTrialSession()

            val draftItems = startListEntries.map { entry ->
                val athlete = athletesMap[entry.athleteId]!!
                DraftTimeTrialItem(
                    sessionId = sessionId,
                    athlete = athlete,
                    result = null,
                    startOrder = entry.startOrder,
                    distance = entry.distanceMeters,
                    isIgnored = false,
                )
            }.sortedBy { it.startOrder }

            _uiState.value = TimeTrialUiState(draft = draftItems)
        }
    }

    fun startAthlete(item: DraftTimeTrialItem) {
        if (_uiState.value.abortRequested || _uiState.value.hasEnded || _uiState.value.resettingStart) return
        val current = _uiState.value.draft.firstOrNull { it.athlete.id == item.athlete.id } ?: return
        if (current.isIgnored || current.result?.startedAt != null) return

        val now = clock()
        ensureClock(now)
        val updatedResult = SessionResult(
            sessionId = current.sessionId,
            athleteId = current.athlete.id,
            startOrder = current.startOrder,
            distance = current.distance.toInt(),
            startedAt = now,
            duration = 0L,
        )
        _uiState.update { state ->
            state.copy(
                draft = state.draft.map {
                    if (it.athlete.id == current.athlete.id) {
                        it.copy(result = updatedResult, actualStartOrder = nextStartOrder)
                    } else it
                },
            )
        }
        nextStartOrder++
        AppLogger.i(TAG, "Start ${current.athlete.name}")
        queueWrite {
            sessionResultRepo.update(updatedResult)
        }
    }

    fun ignoreAthlete(item: DraftTimeTrialItem) {
        if (_uiState.value.abortRequested || _uiState.value.hasEnded || _uiState.value.resettingStart) return
        val current = _uiState.value.draft.firstOrNull { it.athlete.id == item.athlete.id } ?: return
        if (current.result?.startedAt != null) return

        _uiState.update { state ->
            val updatedDraft = state.draft.map {
                if (it.athlete.id == current.athlete.id) it.copy(isIgnored = true) else it
            }
            val finishedAll = updatedDraft.isComplete()
            if (finishedAll) {
                globalTimerJob?.cancel()
                globalTimerJob = null
                viewModelScope.launch { enforceMaxSessions() }
            }
            state.copy(draft = updatedDraft, hasEnded = finishedAll)
        }
        AppLogger.i(TAG, "Ignore ${current.athlete.name}")
    }

    fun stopAthlete(item: DraftTimeTrialItem) {
        if (_uiState.value.abortRequested || _uiState.value.hasEnded || _uiState.value.resettingStart) return
        val current = _uiState.value.draft.firstOrNull { it.athlete.id == item.athlete.id } ?: return
        val result = current.result ?: return
        val startedAt = result.startedAt ?: return
        if (result.duration != null && result.duration > 0L) return

        val now = clock()
        val duration = (now - startedAt).coerceAtLeast(1L)
        val stopped = result.copy(duration = duration)
        _uiState.update { state ->
            val updatedDraft = state.draft.map {
                if (it.athlete.id == current.athlete.id) it.copy(result = stopped) else it
            }
            val finishedAll = updatedDraft.isComplete()
            if (finishedAll) {
                globalTimerJob?.cancel()
                globalTimerJob = null
                viewModelScope.launch { enforceMaxSessions() }
            }
            state.copy(draft = updatedDraft, hasEnded = finishedAll)
        }
        AppLogger.i(TAG, "Stop ${current.athlete.name} duration=$duration")
        queueWrite {
            sessionResultRepo.update(stopped)
        }
    }

    fun cancelAthleteStart(item: DraftTimeTrialItem) {
        val state = _uiState.value
        if (state.abortRequested || state.hasEnded || state.resettingStart) return
        val current = state.draft.firstOrNull { it.athlete.id == item.athlete.id } ?: return
        val result = current.result ?: return
        if (result.startedAt == null || (result.duration ?: 0L) > 0L) return
        _uiState.update { it.copy(resettingStart = true, resetStartError = false) }
        val previous = lastWrite
        lastWrite = viewModelScope.launch {
            try {
                previous?.join()
                sessionResultRepo.update(result.copy(startedAt = null, duration = null))
                _uiState.update { latest ->
                    latest.copy(
                        draft = latest.draft.map {
                            if (it.athlete.id == current.athlete.id) {
                                it.copy(result = null, actualStartOrder = null)
                            } else it
                        },
                        resettingStart = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to cancel athlete start", e)
                _uiState.update { it.copy(resettingStart = false, resetStartError = true) }
            }
        }
    }

    private fun queueWrite(write: suspend () -> Unit) {
        val previous = lastWrite
        lastWrite = viewModelScope.launch {
            previous?.join()
            write()
        }
    }

    private fun ensureClock(now: Long) {
        _nowMillis.value = now
        if (globalTimerJob != null) return
        sessionStartTime = now
        _uiState.update { it.copy(clockStarted = true) }
        globalTimerJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val tick = clock()
                _nowMillis.value = tick
                _sessionTime.value = tick - sessionStartTime
            }
        }
    }

    fun abortTrial() {
        val state = _uiState.value
        if (state.hasEnded || state.isSaving || state.resettingStart || state.draft.isEmpty()) return
        val now = clock()
        globalTimerJob?.cancel()
        globalTimerJob = null
        if (!state.abortRequested && sessionStartTime != 0L) _sessionTime.value = now - sessionStartTime
        _nowMillis.value = now
        val frozenDraft = state.draft.map { item ->
            val result = item.result
            val startedAt = result?.startedAt
            when {
                startedAt == null -> item.copy(isIgnored = true)
                (result.duration ?: 0L) <= 0L ->
                    item.copy(result = result.copy(duration = (now - startedAt).coerceAtLeast(1L)))
                else -> item
            }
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
                AppLogger.e(TAG, "Failed to save aborted session", e)
                _uiState.update { it.copy(isSaving = false, saveError = true) }
                return@launch
            }
            _uiState.update { it.copy(hasEnded = true, isSaving = false) }
            enforceMaxSessions()
        }
    }

    private companion object {
        const val TAG = "BeginTimeTrial"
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

        val allSessions = trialSessionRepo.getAllTrialSessions().first()

        val completedSessions = allSessions.filter { session ->
            val results = sessionResultRepo.getSessionResultsBySessionId(session.sessionId).first()
            session.sharedCode == null && results.any { it.duration != null && it.duration > 0L }
        }

        if (completedSessions.size <= maxSessions) return
        val sortedByDateDesc = completedSessions.sortedByDescending { parseDateToEpoch(it.date) }

        val toDelete = sortedByDateDesc.drop(maxSessions)

        toDelete.forEach { session ->
            val results = sessionResultRepo.getSessionResultsBySessionId(session.sessionId).first()
            results.forEach { sessionResultRepo.delete(it) }
            trialSessionRepo.delete(session)
        }
    }
}
