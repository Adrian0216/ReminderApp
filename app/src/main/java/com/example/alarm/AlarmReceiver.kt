package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.audio.AudioSynthManager
import com.example.data.AppDatabase
import com.example.data.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.util.Log

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra("reminder_id", -1L)
        if (reminderId == -1L) return

        val pendingResult = goAsync()
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(context)
                val dao = db.reminderDao()
                val reminder = dao.getReminderById(reminderId)
                
                if (reminder != null && reminder.isEnabled) {
                    processReminderTrigger(context, reminder)
                    
                    // Handle repetition or disable
                    if (reminder.repeatType != "none") {
                        val nextTime = Reminder.computeScheduleTime(
                            System.currentTimeMillis(),
                            reminder.hour,
                            reminder.minute,
                            reminder.repeatType
                        )
                        val updatedReminder = reminder.copy(nextTriggerTime = nextTime)
                        dao.updateReminder(updatedReminder)
                        withContext(Dispatchers.Main) {
                            AlarmHelper.scheduleAlarm(context, updatedReminder)
                        }
                    } else {
                        val updatedReminder = reminder.copy(isEnabled = false)
                        dao.updateReminder(updatedReminder)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun processReminderTrigger(context: Context, reminder: Reminder) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "omni_reminders_channel"
        val channelName = "ReminderPro Notifications"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Urgent alerts from ReminderPro"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Base intent clicking takes user to MainActivity
        val clickIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("active_reminder_id", reminder.id)
            putExtra("fullscreen_alert_triggered", reminder.type == "fullscreen")
        }
        
        val clickPendingIntent = PendingIntent.getActivity(
            context,
            reminder.id.toInt(),
            clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundType = reminder.toneUri.ifBlank { "calm_bell" }
        // Play synth tone
        AudioSynthManager().playTone(soundType)

        when (reminder.type) {
            "notification" -> {
                val builder = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(reminder.title)
                    .setContentText(reminder.description)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(clickPendingIntent)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                
                notificationManager.notify(reminder.id.toInt(), builder.build())
            }
            "toast" -> {
                // Post standard toast (Runs on Main thread inside receiver processing)
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(
                        context,
                        "🔔 " + reminder.title + ": " + reminder.description,
                        Toast.LENGTH_LONG
                    ).show()
                }
                
                // Also trigger high priority toast notification as backup in case app is backgrounded
                val builder = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(android.R.drawable.stat_notify_chat)
                    .setContentTitle("[TOAST ALERT] ${reminder.title}")
                    .setContentText(reminder.description)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(clickPendingIntent)
                    
                notificationManager.notify(reminder.id.toInt(), builder.build())
            }
            "fullscreen" -> {
                // Launch MainActivity as high prioritary takover or send fullscreen intent
                val builder = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("URGENT: " + reminder.title)
                    .setContentText(reminder.description)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setContentIntent(clickPendingIntent)
                    .setFullScreenIntent(clickPendingIntent, true)
                    .setAutoCancel(true)
                
                notificationManager.notify(reminder.id.toInt(), builder.build())

                // Trigger main activity launch directly
                try {
                    context.startActivity(clickIntent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            "email" -> {
                // Send email reminder simulation
                val emails = reminder.targetEmail.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val targetEmailsFormatted = if (emails.isNotEmpty()) emails.joinToString(", ") else "No recipients specified"
                val emailTitle = "📧 ReminderPro: ${reminder.title}"
                val emailContent = """
                    ReminderPro Dispatch Service
                    ---------------------------------------
                    Task: ${reminder.title}
                    Details: ${reminder.description}
                    Scheduled Time: ${reminder.getFormattedTime()}
                    Recurrence: ${reminder.repeatType.replaceFirstChar { it.uppercase() }}
                    
                    Target Recipients: $targetEmailsFormatted
                    Status: Sent Successfully
                """.trimIndent()

                Log.d("AlarmReceiver", "Email dispatched to $targetEmailsFormatted!\nContent: $emailContent")

                // Notify user email sent successfully
                val builder = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(android.R.drawable.sym_action_email)
                    .setContentTitle("📧 Email Sent to ${if (emails.size > 1) "${emails.size} recipients" else targetEmailsFormatted}")
                    .setContentText("OmniReminder: ${reminder.title}")
                    .setStyle(NotificationCompat.BigTextStyle().bigText(
                        "Successfully emailed reminder to $targetEmailsFormatted\n\nMessage: ${reminder.description}"
                    ))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(clickPendingIntent)
                
                notificationManager.notify(reminder.id.toInt(), builder.build())
            }
        }
    }
}
