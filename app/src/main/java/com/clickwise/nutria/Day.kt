package com.clickwise.nutria

import java.time.LocalDate
import java.time.LocalDateTime

/** Hora local a la que empieza el día: lo comido de madrugada cuenta en el anterior. */
private const val DAY_START_HOUR = 5

/** Día al que pertenece [time]. Sobre la hora local, así el cambio de horario no mueve el corte. */
fun nutriaDay(time: LocalDateTime): LocalDate = time.minusHours(DAY_START_HOUR.toLong()).toLocalDate()

/** Hora local a la que empieza el día siguiente al de [time]. */
fun nextDayStart(time: LocalDateTime): LocalDateTime = nutriaDay(time).plusDays(1).atTime(DAY_START_HOUR, 0)
