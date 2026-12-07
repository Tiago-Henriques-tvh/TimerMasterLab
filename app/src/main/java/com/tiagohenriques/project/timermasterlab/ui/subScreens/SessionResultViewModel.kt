package com.tiagohenriques.project.timermasterlab.ui.subScreens

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiagohenriques.project.timermasterlab.data.models.Athlete
import com.tiagohenriques.project.timermasterlab.data.models.Category
import com.tiagohenriques.project.timermasterlab.data.models.Session
import com.tiagohenriques.project.timermasterlab.data.models.SessionResult
import com.tiagohenriques.project.timermasterlab.data.repositories.AthletesRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.SessionRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.SessionResultRepository
import com.tiagohenriques.project.timermasterlab.data.shared.FirebaseSharedTrials
import com.tiagohenriques.project.timermasterlab.logging.AppLogger
import com.tiagohenriques.project.timermasterlab.ui.utils.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

internal fun sortSessionResultRows(
    rows: List<SessionResultViewModel.SessionResultRow>,
): List<SessionResultViewModel.SessionResultRow> =
    rows.sortedWith(
        compareBy<SessionResultViewModel.SessionResultRow> {
            it.result.duration?.takeIf { duration -> duration > 0L } ?: Long.MAX_VALUE
        }.thenBy { it.result.startOrder },
    )

internal fun sessionResultGroupKey(
    groupBy: String,
    row: SessionResultViewModel.SessionResultRow,
): String {
    val athlete = row.athlete
    val result = row.result
    return when (groupBy) {
        "Age" -> athlete?.ageOn()
            ?.let { "$it years" }
            ?: "Unknown"
        "Gender" -> when (athlete?.gender) {
            "M" -> "Male"
            "F" -> "Female"
            else -> "Unknown"
        }
        "Category" -> athlete?.let { Category.fromCode(it.category).ifBlank { "Unknown" } } ?: "Unknown"
        "Distance" -> result.distance.takeIf { it > 0 }?.let { "$it m" } ?: "Unknown"
        else -> ""
    }
}

internal fun sortSessionResultGroupKeys(keys: Set<String>): List<String> =
    keys.sortedWith(
        compareBy<String> { it.substringBefore(' ').toIntOrNull() ?: Int.MAX_VALUE }
            .thenBy { it },
    )

internal fun buildSessionResultSections(
    rows: List<SessionResultViewModel.SessionResultRow>,
    groupBy: String,
): List<SessionResultViewModel.SessionResultsSection> =
    if (groupBy == "None") {
        listOf(SessionResultViewModel.SessionResultsSection(title = "", items = rows))
    } else {
        val grouped = rows.groupBy { row -> sessionResultGroupKey(groupBy, row) }
        sortSessionResultGroupKeys(grouped.keys).map { key ->
            SessionResultViewModel.SessionResultsSection(title = key, items = grouped[key].orEmpty())
        }
    }

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SessionResultViewModel(
    private val sessionResultRepository: SessionResultRepository,
    private val sessionRepository: SessionRepository,
    private val athletesRepository: AthletesRepository,
) : ViewModel() {
    data class SessionResultRow(
        val result: SessionResult,
        val athlete: Athlete?,
    )

    data class SessionResultsSection(
        val title: String,
        val items: List<SessionResultRow>,
    )

    data class SessionResultsUiState(
        val sessions: List<Session> = emptyList(),
        val selectedSession: Session? = null,
        val groupBy: String = "None",
        val sections: List<SessionResultsSection> = emptyList(),
        val isExporting: Boolean = false,
        val isDeleting: Boolean = false,
    ) {
        val totalCount: Int get() = sections.sumOf { it.items.size }
        val hasSelection: Boolean get() = selectedSession != null
    }

    sealed interface UiEvent {
        data class Message(val text: String) : UiEvent
        data class ShareFile(val file: File, val subject: String) : UiEvent
    }

    private val _selectedSessionId = MutableStateFlow<Long?>(null)
    private val _groupBy = MutableStateFlow("None")
    private val _isExporting = MutableStateFlow(false)
    private val _isDeleting = MutableStateFlow(false)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun setSelectedSession(sessionId: Long?) {
        _selectedSessionId.value = sessionId
    }

    fun setGroupBy(groupBy: String) {
        _groupBy.value = groupBy
    }

    private val sessionsFlow = sessionRepository.getAllTrialSessions()

    private val selectedSessionFlow = combine(sessionsFlow, _selectedSessionId) { sessions, selectedId ->
        sessions.firstOrNull { it.sessionId == selectedId }
    }

    private val selectedSessionResultsFlow = _selectedSessionId
        .flatMapLatest { id ->
            if (id == null) flow { emit(emptyList()) } else sessionResultRepository.getSessionResultsBySessionId(id)
        }

    private val athletesMapFlow = flow {
        // Keep it simple: load once on subscription; for this screen it's enough and avoids N+1 lookups.
        val athletes = athletesRepository.getAllAthletesOnce()
        emit(athletes.associateBy { it.id })
    }.flowOn(Dispatchers.IO)

    val uiState: StateFlow<SessionResultsUiState> = combine(
        combine(
            combine(sessionsFlow, selectedSessionFlow) { sessions, selectedSession ->
                sessions to selectedSession
            },
            selectedSessionResultsFlow,
        ) { (sessions, selectedSession), results ->
            Triple(sessions, selectedSession, results)
        },
        combine(athletesMapFlow, _groupBy) { athletesMap, groupBy ->
            athletesMap to groupBy
        },
        combine(_isExporting, _isDeleting) { exporting, deleting -> exporting to deleting },
    ) { (sessions, selectedSession, results), (athletesMap, groupBy), (isExporting, isDeleting) ->
        val enrichedSorted = sortSessionResultRows(
            results.map { result ->
                SessionResultRow(result = result, athlete = athletesMap[result.athleteId])
            },
        )
        val sections = buildSessionResultSections(
            rows = enrichedSorted,
            groupBy = groupBy,
        )

        SessionResultsUiState(
            sessions = sessions,
            selectedSession = selectedSession,
            groupBy = groupBy,
            sections = sections,
            isExporting = isExporting,
            isDeleting = isDeleting,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionResultsUiState())

    fun deleteSession(session: Session) {
        if (_isDeleting.value) return
        _isDeleting.value = true
        viewModelScope.launch {
            try {
                if (session.sharedCode != null) {
                    val shared = FirebaseSharedTrials()
                    shared.authenticate()
                    shared.delete(session.sharedCode)
                }
                sessionRepository.delete(session)
                if (_selectedSessionId.value == session.sessionId) {
                    _selectedSessionId.value = null
                }
                _events.emit(UiEvent.Message("Session deleted."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("SessionResults", "Failed to delete session", e)
                _events.emit(UiEvent.Message("Could not delete the session. Check your connection and try again."))
            } finally {
                _isDeleting.value = false
            }
        }
    }


    fun exportCurrentResultsToPdf(context: Context, title: String = "Session Results") {
        val snapshot = uiState.value
        val flatResults: List<Pair<SessionResult, Athlete?>> = snapshot.sections
            .flatMap { section -> section.items }
            .map { row -> row.result to row.athlete }

        if (flatResults.isEmpty()) {
            _events.tryEmit(UiEvent.Message("There are no results to share."))
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _isExporting.value = true
            try {
                val file = exportResultsToPdfInternal(
                    context = context,
                    results = flatResults,
                    groupBy = snapshot.groupBy,
                    title = title,
                    approximate = snapshot.selectedSession?.sharedCode != null,
                )
                _events.emit(UiEvent.ShareFile(file, title))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("SessionResults", "Failed to prepare results PDF", e)
                _events.emit(UiEvent.Message("Could not prepare the results PDF. Please try again."))
            } finally {
                _isExporting.value = false
            }
        }
    }

    private fun exportResultsToPdfInternal(
        context: Context,
        results: List<Pair<SessionResult, Athlete?>>,
        groupBy: String? = null,
        title: String = "Session Results",
        approximate: Boolean = false,
    ): File {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()

        val marginLeft = 40f
        val marginTop = 40f
        val lineHeight = 18f
        val headerLineHeight = 22f
        val groupGap = 14f

        val posX = marginLeft
        val nameX = marginLeft + 40f
        val timeX = (pageWidth - marginLeft) - 120f

        val paint = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 12f
        }

        var currentPage = pdfDocument.startPage(pageInfo)
        var canvas = currentPage.canvas
        var yPos = marginTop

        fun startNewPage() {
            pdfDocument.finishPage(currentPage)
            currentPage = pdfDocument.startPage(pageInfo)
            canvas = currentPage.canvas
        }

        paint.textSize = 18f
        paint.isFakeBoldText = true
        canvas.drawText(title, marginLeft, yPos, paint)
        yPos += headerLineHeight

        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Times may include races ended early and are ranked as results.", marginLeft, yPos, paint)
        yPos += lineHeight
        if (approximate) {
            canvas.drawText("Shared-session times are approximate.", marginLeft, yPos, paint)
            yPos += lineHeight
        }

        paint.textSize = 12f
        paint.isFakeBoldText = true
        canvas.drawText("Place", posX, yPos, paint)
        canvas.drawText("Name", nameX, yPos, paint)
        canvas.drawText("Time", timeX, yPos, paint)
        paint.isFakeBoldText = false
        yPos += lineHeight

        val effectiveGroup = groupBy?.takeIf { it.isNotBlank() && it != "None" }

        if (effectiveGroup == null) {
            var place = 0
            results.forEach { (result, athlete) ->
                if (yPos > pageHeight - marginTop) {
                    startNewPage()
                    yPos = marginTop
                }

                val isFinished = (result.duration ?: 0L) > 0L
                if (isFinished) place += 1
                val posText = if (isFinished) "$place." else "--"
                val nameText = athlete?.name ?: "Athlete #${result.athleteId}"
                val timeText = Utils.formatResultDuration(result.duration)

                paint.textSize = 12f
                canvas.drawText(posText, posX, yPos, paint)
                canvas.drawText(nameText, nameX, yPos, paint)
                canvas.drawText(timeText, timeX, yPos, paint)

                yPos += lineHeight
            }
        } else {
            val grouped = results.groupBy { (result, athlete) ->
                sessionResultGroupKey(effectiveGroup, SessionResultRow(result, athlete))
            }

            val sortedGroupKeys = sortSessionResultGroupKeys(grouped.keys)

            for (groupKey in sortedGroupKeys) {
                val items = grouped[groupKey] ?: continue

                if (yPos > pageHeight - marginTop - groupGap) {
                    startNewPage()
                    yPos = marginTop
                }

                paint.isFakeBoldText = true
                paint.textSize = 13f
                canvas.drawText(groupKey, marginLeft, yPos, paint)
                paint.isFakeBoldText = false
                paint.textSize = 12f
                yPos += groupGap

                var place = 0
                items.forEach { (result, athlete) ->
                    if (yPos > pageHeight - marginTop) {
                        startNewPage()
                        yPos = marginTop
                    }

                    val isFinished = (result.duration ?: 0L) > 0L
                    if (isFinished) place += 1
                    val posText = if (isFinished) "$place." else "--"
                    val nameText = athlete?.name ?: "Athlete #${result.athleteId}"
                    val timeText = Utils.formatResultDuration(result.duration)

                    canvas.drawText(posText, posX, yPos, paint)
                    canvas.drawText(nameText, nameX, yPos, paint)
                    canvas.drawText(timeText, timeX, yPos, paint)

                    yPos += lineHeight
                }

                yPos += groupGap
            }
        }

        pdfDocument.finishPage(currentPage)

        val directory = File(context.cacheDir, "shared")
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val file = File(directory, "session_results_${System.currentTimeMillis()}.pdf")

        try {
            pdfDocument.writeTo(FileOutputStream(file))
        } catch (e: IOException) {
            throw e
        } finally {
            pdfDocument.close()
        }

        return file
    }
}
