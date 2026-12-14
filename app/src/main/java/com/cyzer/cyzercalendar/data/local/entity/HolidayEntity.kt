package com.cyzer.cyzercalendar.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "brazilian_holidays")
data class HolidayEntity(
    @PrimaryKey val date: String, // format: "YYYY-MM-DD"
    val nameEn: String,
    val namePt: String,
    // true = "Ponto Facultativo" (optional/discretionary, e.g. Carnaval, Corpus Christi).
    // false = official "Feriado Nacional".
    val isFacultativo: Boolean = false
)
