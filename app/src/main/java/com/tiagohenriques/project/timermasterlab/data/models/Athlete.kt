package com.tiagohenriques.project.timermasterlab.data.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeParseException

@Entity(tableName = "athlete")
data class Athlete(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "date_of_birth") val dateOfBirth: String?,
    @ColumnInfo(name = "gender") val gender: String,
    @ColumnInfo(name = "category") val category: Int,
) {
    fun ageOn(date: LocalDate = LocalDate.now()): Int? =
        parseDateOfBirth(dateOfBirth, date)?.let { Period.between(it, date).years }
}

fun parseDateOfBirth(value: String?, today: LocalDate = LocalDate.now()): LocalDate? {
    if (value == null || !value.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) return null
    val date = try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        return null
    }
    return date.takeIf { it.year >= 1 && !it.isAfter(today) }
}

enum class Category(val code: Int, val displayName: String) {
    Minor(0, "Minor"),
    Iniciado(1, "Iniciado"),
    Infantil(2, "Infantil"),
    Cadet(3, "Cadet"),
    Junior(4, "Junior"),
    Under23(5, "Under 23"),
    Senior(6, "Senior"),
    VeteranA(7, "Veteran A"),
    VeteranB(8, "Veteran B"),
    VeteranC(9, "Veteran C"),
    VeteranD(10, "Veteran D");

    companion object {
        fun fromCode(code: Int): String = entries.firstOrNull { it.code == code }?.displayName ?: ""
    }
}
