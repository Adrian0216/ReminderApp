package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmHelper
import com.example.data.AppDatabase
import com.example.data.Reminder
import com.example.data.ReminderRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReminderViewModel(
    private val application: Application,
    private val repository: ReminderRepository
) : AndroidViewModel(application) {

    // Theme selector
    val currentTheme = MutableStateFlow("cad_dark") // Defaulting to cool CAD Dark

    // Saved email destination for alarms
    val targetEmail = MutableStateFlow("adrian.cabornayme@gmail.com")

    // Onboarding system guide visibility
    val showOnboardingGuide = MutableStateFlow(true)

    // Sound alert playing
    val selectedTone = MutableStateFlow("calm_bell") // "calm_bell", "digital_pulse", "scifi_alarm", "happy_chimes"

    // Cloud backup sync statuses
    val isSyncing = MutableStateFlow(false)
    val googleDriveConnected = MutableStateFlow(false)
    val lastSyncTime = MutableStateFlow("Never Synced")
    val cloudBackupData = MutableStateFlow("") // Temp string store holding backed up JSON

    // Reminders data flow
    val allReminders: StateFlow<List<Reminder>> = repository.allRemindersFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setTheme(theme: String) {
        currentTheme.value = theme
    }

    fun setEmail(email: String) {
        if (email.isNotBlank()) {
            targetEmail.value = email
        }
    }

    fun dismissOnboarding() {
        showOnboardingGuide.value = false
    }

    fun showOnboarding() {
        showOnboardingGuide.value = true
    }

    // Insert reminder
    fun addReminder(
        title: String,
        description: String,
        type: String,
        dateMillis: Long,
        hour: Int,
        minute: Int,
        repeatType: String,
        tone: String
    ) {
        viewModelScope.launch {
            val triggerTime = Reminder.computeScheduleTime(dateMillis, hour, minute, repeatType)
            val reminder = Reminder(
                title = title,
                description = description,
                type = type,
                dateMillis = dateMillis,
                hour = hour,
                minute = minute,
                repeatType = repeatType,
                isEnabled = true,
                toneUri = tone,
                targetEmail = targetEmail.value,
                nextTriggerTime = triggerTime
            )
            val newId = repository.insertReminder(reminder)
            val addedReminder = reminder.copy(id = newId)
            
            // Register standard system alarm
            AlarmHelper.scheduleAlarm(application, addedReminder)
        }
    }

    fun updateReminderDetails(
        id: Long,
        title: String,
        description: String,
        type: String,
        dateMillis: Long,
        hour: Int,
        minute: Int,
        repeatType: String,
        tone: String
    ) {
        viewModelScope.launch {
            val nextTime = Reminder.computeScheduleTime(dateMillis, hour, minute, repeatType)
            val updated = Reminder(
                id = id,
                title = title,
                description = description,
                type = type,
                hour = hour,
                minute = minute,
                repeatType = repeatType,
                isEnabled = true,
                dateMillis = dateMillis,
                nextTriggerTime = nextTime,
                toneUri = tone
            )
            repository.updateReminder(updated)
            AlarmHelper.scheduleAlarm(application, updated)
        }
    }

    // Toggle status
    fun toggleReminder(reminder: Reminder) {
        viewModelScope.launch {
            val updatedEnabled = !reminder.isEnabled
            if (updatedEnabled) {
                val nextTime = Reminder.computeScheduleTime(
                    reminder.dateMillis,
                    reminder.hour,
                    reminder.minute,
                    reminder.repeatType
                )
                val updated = reminder.copy(isEnabled = true, nextTriggerTime = nextTime)
                repository.updateReminder(updated)
                AlarmHelper.scheduleAlarm(application, updated)
            } else {
                val updated = reminder.copy(isEnabled = false)
                repository.updateReminder(updated)
                AlarmHelper.cancelAlarm(application, reminder.id)
            }
        }
    }

    // Delete item
    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            AlarmHelper.cancelAlarm(application, reminder.id)
            repository.deleteReminder(reminder)
        }
    }

    // Google Drive Sync simulation
    fun syncToGoogleDrive() {
        if (!googleDriveConnected.value) return
        viewModelScope.launch {
            isSyncing.value = true
            
            // Build backups JSON manually for absolute stability
            val list = repository.getAllReminders()
            val backupBuilder = StringBuilder()
            backupBuilder.append("[\n")
            list.forEachIndexed { index, rem ->
                backupBuilder.append("  {\n")
                backupBuilder.append("    \"title\": \"${escapeJson(rem.title)}\",\n")
                backupBuilder.append("    \"description\": \"${escapeJson(rem.description)}\",\n")
                backupBuilder.append("    \"type\": \"${rem.type}\",\n")
                backupBuilder.append("    \"dateMillis\": ${rem.dateMillis},\n")
                backupBuilder.append("    \"hour\": ${rem.hour},\n")
                backupBuilder.append("    \"minute\": ${rem.minute},\n")
                backupBuilder.append("    \"repeatType\": \"${rem.repeatType}\",\n")
                backupBuilder.append("    \"isEnabled\": ${rem.isEnabled},\n")
                backupBuilder.append("    \"toneUri\": \"${rem.toneUri}\"\n")
                backupBuilder.append("  }")
                if (index < list.size - 1) backupBuilder.append(",")
                backupBuilder.append("\n")
            }
            backupBuilder.append("]")
            
            cloudBackupData.value = backupBuilder.toString()
            
            // Simulate networking delay
            delay(2200)
            
            val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            lastSyncTime.value = formatter.format(Date())
            isSyncing.value = false
            Log.d("CloudSync", "Backup dispatched to Google Drive:\n${cloudBackupData.value}")
        }
    }

    // Restore dataset from Google Drive simulated JSON
    fun restoreFromGoogleDrive() {
        if (!googleDriveConnected.value || cloudBackupData.value.isBlank()) return
        
        viewModelScope.launch {
            isSyncing.value = true
            delay(1850) // Networks delay
            
            try {
                val json = cloudBackupData.value
                val parsedReminders = parseJsonReminders(json)
                
                // Clear and recreate current reminders
                val currentReminders = repository.getAllReminders()
                currentReminders.forEach {
                    AlarmHelper.cancelAlarm(application, it.id)
                    repository.deleteReminder(it)
                }

                parsedReminders.forEach { item ->
                    val freshTriggerTime = Reminder.computeScheduleTime(
                        item.dateMillis,
                        item.hour,
                        item.minute,
                        item.repeatType
                    )
                    val reminderWithUpdate = item.copy(
                        targetEmail = targetEmail.value,
                        nextTriggerTime = freshTriggerTime
                    )
                    val newId = repository.insertReminder(reminderWithUpdate)
                    AlarmHelper.scheduleAlarm(application, reminderWithUpdate.copy(id = newId))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isSyncing.value = false
            }
        }
    }

    private fun escapeJson(str: String): String {
        return str.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }

    private fun parseJsonReminders(json: String): List<Reminder> {
        val list = mutableListOf<Reminder>()
        try {
            // Basic secure manual regex JSON parser to bypass parsing exceptions with zero external libraries
            val elementPattern = Regex("\\{\\s*\"title\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"description\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"type\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"dateMillis\"\\s*:\\s*(\\d+)\\s*,\\s*\"hour\"\\s*:\\s*(\\d+)\\s*,\\s*\"minute\"\\s*:\\s*(\\d+)\\s*,\\s*\"repeatType\"\\s*:\\s*\"(.*?)\"\\s*,\\s*\"isEnabled\"\\s*:\\s*(true|false)\\s*,\\s*\"toneUri\"\\s*:\\s*\"(.*?)\"\\s*\\}", RegexOption.DOT_MATCHES_ALL)
            
            val matches = elementPattern.findAll(json)
            for (match in matches) {
                val groups = match.groupValues
                val title = unescapeJson(groups[1])
                val description = unescapeJson(groups[2])
                val type = groups[3]
                val dateMillis = groups[4].toLong()
                val hour = groups[5].toInt()
                val minute = groups[6].toInt()
                val repeatType = groups[7]
                val isEnabled = groups[8].toBoolean()
                val toneUri = groups[9]

                list.add(
                    Reminder(
                        title = title,
                        description = description,
                        type = type,
                        dateMillis = dateMillis,
                        hour = hour,
                        minute = minute,
                        repeatType = repeatType,
                        isEnabled = isEnabled,
                        toneUri = toneUri
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    private fun unescapeJson(str: String): String {
        return str.replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }
}

class ReminderViewModelFactory(
    private val application: Application,
    private val repository: ReminderRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReminderViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ReminderViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
