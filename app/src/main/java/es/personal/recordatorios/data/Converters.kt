package es.personal.recordatorios.data

import androidx.room.TypeConverter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Conversores de tipos java.time y conjuntos de días para Room. */
class Converters {
    @TypeConverter
    fun localDateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun localTimeToSecondOfDay(value: LocalTime?): Int? = value?.toSecondOfDay()

    @TypeConverter
    fun secondOfDayToLocalTime(value: Int?): LocalTime? = value?.let { LocalTime.ofSecondOfDay(it.toLong()) }

    /** Formato ISO-8601 sin zona: la hora local se mantiene aunque cambie la zona horaria. */
    @TypeConverter
    fun localDateTimeToString(value: LocalDateTime?): String? = value?.toString()

    @TypeConverter
    fun stringToLocalDateTime(value: String?): LocalDateTime? = value?.let(LocalDateTime::parse)

    /** Máscara de bits: lunes = bit 0 … domingo = bit 6. */
    @TypeConverter
    fun weekDaysToMask(value: Set<DayOfWeek>?): Int? =
        value?.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

    @TypeConverter
    fun maskToWeekDays(value: Int?): Set<DayOfWeek>? =
        value?.let { mask -> DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet() }
}
