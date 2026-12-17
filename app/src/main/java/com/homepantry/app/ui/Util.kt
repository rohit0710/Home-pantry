package com.homepantry.app.ui

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

fun weekStart(today: LocalDate = LocalDate.now()): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun LocalDate.longLabel(): String =
    format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
