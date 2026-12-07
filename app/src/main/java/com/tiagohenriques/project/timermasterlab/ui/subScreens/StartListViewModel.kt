package com.tiagohenriques.project.timermasterlab.ui.subScreens

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiagohenriques.project.timermasterlab.data.StartListFileEntry
import com.tiagohenriques.project.timermasterlab.data.StartListJson
import com.tiagohenriques.project.timermasterlab.data.models.Athlete
import com.tiagohenriques.project.timermasterlab.logging.AppLogger
import com.tiagohenriques.project.timermasterlab.ui.utils.writeSharedStartListFile
import com.tiagohenriques.project.timermasterlab.data.models.Category
import com.tiagohenriques.project.timermasterlab.data.models.StartListEntry
import com.tiagohenriques.project.timermasterlab.data.models.Type
import com.tiagohenriques.project.timermasterlab.data.repositories.AthletesRepository
import com.tiagohenriques.project.timermasterlab.data.repositories.StartListEntryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StartListUiState(
    val draft: List<DraftStartListItem> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val isLoading: Boolean = false,
)

data class DraftStartListItem(
    val athlete: Athlete,
    val startOrder: Int,
    val distanceMeters: Float,
)

internal fun reorderStartListDraft(
    draft: List<DraftStartListItem>,
    fromIndex: Int,
    toIndex: Int,
    mode: Type,
): List<DraftStartListItem>? {
    val size = draft.size
    if (fromIndex !in 0 until size || toIndex !in 0..size) return null

    val targetIndex = toIndex.coerceAtMost(size - 1)
    if (fromIndex == targetIndex) return null

    val reordered = draft.toMutableList().apply {
        val item = removeAt(fromIndex)
        add(targetIndex, item)
    }

    return if (mode == Type.TIME_TRIAL) {
        reordered.mapIndexed { index, item -> item.copy(startOrder = index + 1) }
    } else {
        reordered
    }
}

sealed class StartListEvent {
    data class ShareFile(val file: File) : StartListEvent()
    data class Message(val text: String) : StartListEvent()
}

class StartListViewModel(
    private val athletesRepository: AthletesRepository,
    private val startListEntryRepository: StartListEntryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StartListUiState())
    val uiState: StateFlow<StartListUiState> = _uiState.asStateFlow()
    private val _events = MutableSharedFlow<StartListEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<StartListEvent> = _events.asSharedFlow()
    private var currentMode: Type = Type.TIME_TRIAL

    private fun startListFlowFor(mode: Type): Flow<List<StartListEntry>> {
        return if (mode == Type.GROUP_RACE) {
            startListEntryRepository.getGroupRaceStartList()
        } else {
            startListEntryRepository.getTimeTrialStartList()
        }
    }

    fun importStartListFrom(fromMode: Type) {
        if (fromMode == currentMode) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val athletesMap = athletesRepository.getAllAthletesOnce().associateBy { it.id }
                val fromEntries = startListFlowFor(fromMode).first()

                val draftItems = fromEntries.mapNotNull { entry ->
                    val athlete = athletesMap[entry.athleteId] ?: return@mapNotNull null
                    DraftStartListItem(
                        athlete = athlete,
                        startOrder = entry.startOrder,
                        distanceMeters = entry.distanceMeters,
                    )
                }.let { items ->
                    if (currentMode == Type.TIME_TRIAL) {
                        items.mapIndexed { index, item ->
                            item.copy(startOrder = index + 1)
                        }
                    } else {
                        items
                    }
                }

                _uiState.value = StartListUiState(
                    draft = draftItems,
                    hasUnsavedChanges = true,
                    isLoading = false,
                )
            } catch (error: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoading = false) }
                _events.emit(
                    StartListEvent.Message(
                        "Could not copy the start list. Please try again.",
                    ),
                )
                AppLogger.e(TAG, "Import from $fromMode failed", error)
            }
        }
    }

    fun loadStartListForMode(mode: String) {
        Log.d("StartListViewModel", "Loading start list for mode: $mode")
        _uiState.update { it.copy(isLoading = true) }

        val parsedMode = Type.fromStringToType(mode.replace("_", " "))
        if (parsedMode == null) {
            _uiState.update { it.copy(isLoading = false) }
            _events.tryEmit(StartListEvent.Message("Could not open this start list. Return to the race menu and try again."))
            return
        }
        currentMode = parsedMode
        viewModelScope.launch {
            try {
                val entries = startListFlowFor(currentMode).first()
                Log.d("StartListViewModel", "Loaded ${entries.size} entries: $entries")

                val athletesMap = athletesRepository.getAllAthletesOnce().associateBy { it.id }

                val draftItems = entries.mapNotNull { entry ->
                    val athlete = athletesMap[entry.athleteId] ?: return@mapNotNull null
                    DraftStartListItem(
                        athlete = athlete,
                        startOrder = entry.startOrder,
                        distanceMeters = entry.distanceMeters,
                    )
                }

                _uiState.value = StartListUiState(draft = draftItems)
            } catch (error: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoading = false) }
                _events.emit(
                    StartListEvent.Message(
                        "Could not load the start list. Please try again.",
                    ),
                )
                AppLogger.e(TAG, "Loading $currentMode start list failed", error)
            }
        }
    }

    fun addAthleteToDraft(
        athlete: Athlete,
        distanceMeters: Float,
        startOrder: Int? = null,
    ) {
        viewModelScope.launch {
            val athleteId = athletesRepository.insert(athlete)
            val savedAthlete = athlete.copy(id = athleteId)

            _uiState.update { state ->
                if (currentMode == Type.GROUP_RACE) {
                    Log.d("StartListViewModel", "Adding athlete to GROUP_RACE draft")
                    val assignedOrder = startOrder?.coerceAtLeast(1) ?: (state.draft.size + 1)

                    state.copy(
                        draft = state.draft + DraftStartListItem(
                            athlete = savedAthlete,
                            startOrder = assignedOrder,
                            distanceMeters = distanceMeters
                        ),
                        hasUnsavedChanges = true
                    )
                } else {
                    Log.d("StartListViewModel", "Adding athlete to TIME_TRIAL draft")
                    val safeStartOrder = startOrder?.coerceAtLeast(1)
                    val insertIndex = safeStartOrder?.let { (it - 1).coerceIn(0, state.draft.size) } ?: state.draft.size

                    val newDraft = state.draft.toMutableList().apply {
                        add(
                            insertIndex, DraftStartListItem(
                                athlete = savedAthlete,
                                startOrder = insertIndex + 1,
                                distanceMeters = distanceMeters
                            )
                        )
                    }.mapIndexed { index, item -> item.copy(startOrder = index + 1) }

                    state.copy(draft = newDraft, hasUnsavedChanges = true)
                }
            }
        }
    }

    fun removeDraftItem(athleteId: Long) {
        _uiState.update { state ->
            val updated = state.draft.filterNot { it.athlete.id == athleteId }

            val resulting = if (currentMode == Type.GROUP_RACE) {
                updated
            } else {
                updated.mapIndexed { i, item -> item.copy(startOrder = i + 1) }
            }

            state.copy(draft = resulting, hasUnsavedChanges = true)
        }
    }

    fun updateDraftItem(updated: DraftStartListItem) {
        viewModelScope.launch {
            athletesRepository.update(updated.athlete)

            _uiState.update { state ->
                if (currentMode == Type.GROUP_RACE) {
                    val replaced = state.draft.map { item ->
                        if (item.athlete.id == updated.athlete.id) {
                            item.copy(
                                athlete = updated.athlete,
                                distanceMeters = updated.distanceMeters,
                                startOrder = updated.startOrder
                            )
                        } else item
                    }

                    state.copy(draft = replaced, hasUnsavedChanges = true)
                } else {
                    val withoutItem = state.draft.filterNot {
                        it.athlete.id == updated.athlete.id
                    }

                    val safeOrder = updated.startOrder.coerceAtLeast(1)
                    val insertIndex = (safeOrder - 1)
                        .coerceIn(0, withoutItem.size)

                    val reordered = withoutItem
                        .toMutableList()
                        .apply { add(insertIndex, updated) }
                        .mapIndexed { index, item ->
                            item.copy(startOrder = index + 1)
                        }

                    state.copy(
                        draft = reordered,
                        hasUnsavedChanges = true
                    )
                }
            }
        }
    }

    suspend fun commitStartList() {
        val entries = uiState.value.draft.map { item ->
                StartListEntry(
                    athleteId = item.athlete.id,
                    startOrder = item.startOrder,
                    distanceMeters = item.distanceMeters,
                    type = currentMode.displayName,
                )
        }
        when (currentMode) {
            Type.TIME_TRIAL -> startListEntryRepository.replaceTimeTrialStartList(entries)
            Type.GROUP_RACE -> startListEntryRepository.replaceGroupRaceStartList(entries)
        }

        _uiState.update { it.copy(hasUnsavedChanges = false) }
    }

    fun moveDraftItem(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            val reordered = reorderStartListDraft(state.draft, fromIndex, toIndex, currentMode)
                ?: return@update state
            state.copy(draft = reordered, hasUnsavedChanges = true)
        }
    }

    fun shareStartListJson(context: Context) {
        val draft = uiState.value.draft
        if (draft.isEmpty()) {
            viewModelScope.launch { _events.emit(StartListEvent.Message("Add athletes before sharing the start list.")) }
            return
        }
        viewModelScope.launch {
            try {
                val mode = Type.fromTypeToString(currentMode) ?: currentMode.name
                val file = withContext(Dispatchers.IO) {
                    writeSharedStartListFile(context, mode, draft)
                }
                _events.emit(StartListEvent.ShareFile(file))
                AppLogger.i(TAG, "Exported start list JSON ${file.name}")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.emit(StartListEvent.Message("Could not share the start list. Please try again."))
                AppLogger.e(TAG, "JSON export failed", error)
            }
        }
    }

    fun importStartListFromJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val draftItems = readImportedDraft(context, uri)
                _uiState.value = StartListUiState(
                    draft = draftItems,
                    hasUnsavedChanges = true,
                    isLoading = false,
                )
                _events.emit(
                    StartListEvent.Message(
                        "Imported ${draftItems.size} ${if (draftItems.size == 1) "athlete" else "athletes"}. Save to keep this start list.",
                    ),
                )
                AppLogger.i(TAG, "Imported ${draftItems.size} athletes from JSON")
            } catch (error: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoading = false) }
                _events.emit(StartListEvent.Message("Could not import the start list. Check the file and try again."))
                AppLogger.e(TAG, "JSON import failed", error)
            }
        }
    }

    private suspend fun readImportedDraft(context: Context, uri: Uri): List<DraftStartListItem> {
        val json = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read the selected file")
        }
        val document = StartListJson.decode(json)
        val resolved = resolveImportedAthletes(document.entries)
        return if (currentMode == Type.TIME_TRIAL) {
            resolved.sortedBy { it.startOrder }.mapIndexed { index, item ->
                item.copy(startOrder = index + 1)
            }
        } else {
            resolved.sortedBy { it.startOrder }
        }
    }

    private suspend fun resolveImportedAthletes(
        entries: List<StartListFileEntry>,
    ): List<DraftStartListItem> {
        val known = athletesRepository.getAllAthletesOnce().toMutableList()
        val usedIds = mutableSetOf<Long>()
        return entries.map { entry ->
            val match = known.firstOrNull { athlete ->
                athlete.id !in usedIds &&
                    athlete.name.equals(entry.name, ignoreCase = true) &&
                    athlete.dateOfBirth == entry.dateOfBirth &&
                    athlete.gender.equals(entry.gender, ignoreCase = true) &&
                    athlete.category == entry.category
            }
            val athlete = match ?: insertImportedAthlete(entry).also { known += it }
            usedIds += athlete.id
            DraftStartListItem(
                athlete = athlete,
                startOrder = entry.startOrder,
                distanceMeters = entry.distanceMeters,
            )
        }
    }

    private suspend fun insertImportedAthlete(entry: StartListFileEntry): Athlete {
        val created = Athlete(
            name = entry.name,
            dateOfBirth = entry.dateOfBirth,
            gender = entry.gender,
            category = entry.category,
        )
        return created.copy(id = athletesRepository.insert(created))
    }

    fun exportStartListToPDF(context: Context) = viewModelScope.launch {
        val draft = uiState.value.draft
        if (draft.isEmpty()) {
            Toast.makeText(context, "Add athletes before sharing the start list.", Toast.LENGTH_SHORT).show()
            return@launch
        }

        withContext(Dispatchers.IO) {
            try {
                val pageWidth = 595
                val pageHeight = 842
                val margin = 40
                val lineHeight = 24

                val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                val fileName = "startlist_${sdf.format(Date())}.pdf"

                val pdf = PdfDocument()
                var pageIndex = 0
                var yPos = margin

                fun startNewPage(): PdfDocument.Page {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                    pageIndex += 1
                    yPos = margin
                    return pdf.startPage(pageInfo)
                }

                var currentPage = startNewPage()
                var canvas = currentPage.canvas
                val paint = Paint().apply {
                    isAntiAlias = true
                    color = Color.BLACK
                    textSize = 18f
                    typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
                }

                canvas.drawText("Start List", margin.toFloat(), yPos.toFloat(), paint)
                yPos += lineHeight * 2

                paint.textSize = 14f
                paint.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
                val colOrder = margin.toFloat()
                val colName = 80f
                val colDistance = 280f
                val colAge = 360f
                val colGender = 420f
                val colCategory = 480f

                canvas.drawText("Start", colOrder, yPos.toFloat(), paint)
                canvas.drawText("Name", colName, yPos.toFloat(), paint)
                canvas.drawText("Distance", colDistance, yPos.toFloat(), paint)
                canvas.drawText("Age", colAge, yPos.toFloat(), paint)
                canvas.drawText("Gender", colGender, yPos.toFloat(), paint)
                canvas.drawText("Category", colCategory, yPos.toFloat(), paint)
                yPos += lineHeight

                paint.textSize = 12f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

                val linesPerPage = (pageHeight - margin * 2) / lineHeight - 3
                var lineCount = 0

                draft.forEach { item ->
                    if (lineCount >= linesPerPage) {
                        pdf.finishPage(currentPage)
                        currentPage = startNewPage()
                        canvas = currentPage.canvas
                        lineCount = 0
                    }

                    val athlete = item.athlete
                    val categoryName = runCatching { Category.fromCode(athlete.category) }.getOrNull() ?: ""

                    canvas.drawText(item.startOrder.toString(), colOrder, yPos.toFloat(), paint)
                    canvas.drawText(athlete.name, colName, yPos.toFloat(), paint)
                    canvas.drawText(if (item.distanceMeters > 0) "${item.distanceMeters.toInt()} m" else "-", colDistance, yPos.toFloat(), paint)
                    canvas.drawText(athlete.ageOn()?.toString() ?: "-", colAge, yPos.toFloat(), paint)
                    canvas.drawText(
                        when (athlete.gender) {
                            "M" -> "Male"
                            "F" -> "Female"
                            else -> "-"
                        },
                        colGender, yPos.toFloat(), paint,
                    )
                    canvas.drawText(categoryName, colCategory, yPos.toFloat(), paint)

                    yPos += lineHeight
                    lineCount++
                }

                pdf.finishPage(currentPage)

                val directory = File(context.cacheDir, "shared")
                if (!directory.exists()) {
                    directory.mkdirs()
                }
                val file = File(directory, fileName)

                FileOutputStream(file).use { pdf.writeTo(it) }
                pdf.close()

                _events.emit(StartListEvent.ShareFile(file))

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e(TAG, "PDF export failed", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Could not prepare the start list PDF. Please try again.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private companion object {
        const val TAG = "StartListViewModel"
    }
}
