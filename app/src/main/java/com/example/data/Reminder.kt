package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Calendar

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val type: String, // "notification", "toast", "fullscreen", "email"
    val dateMillis: Long, // Base date epoch millis
    val hour: Int,
    val minute: Int,
    val repeatType: String, // "none", "daily", "weekly", "monthly"
    val isEnabled: Boolean = true,
    val toneUri: String = "", // custom sound Uri or string like "synth_bell", "synth_pulse", etc.
    val targetEmail: String = "adrian.cabornayme@gmail.com",
    val nextTriggerTime: Long = 0L
) {
    fun getFormattedTime(): String {
        val amPm = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format("%02d:%02d %s", displayHour, minute, amPm)
    }

    fun getFormattedDate(): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = dateMillis }
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val month = monthNames[calendar.get(Calendar.MONTH).coerceIn(0, 11)]
        val year = calendar.get(Calendar.YEAR)
        return "$month $day, $year"
    }

    companion object {
        fun computeScheduleTime(dateMillis: Long, hour: Int, minute: Int, repeatType: String): Long {
            val calendar = Calendar.getInstance()
            val selectedDate = Calendar.getInstance().apply { timeInMillis = dateMillis }
            
            calendar.set(Calendar.YEAR, selectedDate.get(Calendar.YEAR))
            calendar.set(Calendar.MONTH, selectedDate.get(Calendar.MONTH))
            calendar.set(Calendar.DAY_OF_MONTH, selectedDate.get(Calendar.DAY_OF_MONTH))
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            
            val now = Calendar.getInstance()

            if (repeatType.startsWith("custom:")) {
                val daysStr = repeatType.removePrefix("custom:").split(",")
                val targetDays = daysStr.mapNotNull { it.toIntOrNull() }
                if (targetDays.isNotEmpty()) {
                    while (calendar.before(now) || !targetDays.contains(calendar.get(Calendar.DAY_OF_WEEK))) {
                        calendar.add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                return calendar.timeInMillis
            }

            if (calendar.before(now)) {
                when (repeatType) {
                    "daily" -> {
                        while (calendar.before(now)) {
                            calendar.add(Calendar.DAY_OF_YEAR, 1)
                        }
                    }
                    "weekly" -> {
                        while (calendar.before(now)) {
                            calendar.add(Calendar.WEEK_OF_YEAR, 1)
                        }
                    }
                    "monthly" -> {
                        while (calendar.before(now)) {
                            calendar.add(Calendar.MONTH, 1)
                        }
                    }
                    else -> {
                        // For a non-repeating reminder that is in the historical past of today,
                        // if we are setting it for a past hour of today, let's bump to tomorrow
                        // or just leave it. If it was explicitly set for a past date, don't change.
                        if (selectedDate.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) &&
                            selectedDate.get(Calendar.YEAR) == now.get(Calendar.YEAR)) {
                            calendar.add(Calendar.DAY_OF_YEAR, 1)
                        }
                    }
                }
            }
            return calendar.timeInMillis
        }
    }
}
