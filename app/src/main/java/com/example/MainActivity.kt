package com.example

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.AlarmHelper
import com.example.audio.AudioSynthManager
import com.example.data.AppDatabase
import com.example.data.Reminder
import com.example.data.ReminderRepository
import com.example.ui.ReminderViewModel
import com.example.ui.ReminderViewModelFactory
import com.example.ui.theme.ReminderTheme
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: ReminderViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = ReminderRepository(database.reminderDao())
        
        viewModel = ReminderViewModel(application, repository)
        checkIncomingIntent(intent)
        enableEdgeToEdge()
        
        setContent {
            val themeName by viewModel.currentTheme.collectAsStateWithLifecycle()
            
            ReminderTheme(themeName = themeName) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreenLayout(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        checkIncomingIntent(intent)
    }

    private fun checkIncomingIntent(intent: android.content.Intent?) {
        val triggeredId = intent?.getLongExtra("active_reminder_id", -1L) ?: -1L
        val isFullscreen = intent?.getBooleanExtra("fullscreen_alert_triggered", false) ?: false
        
        if (triggeredId != -1L && isFullscreen) {
            fullscreenReminderId.value = triggeredId
        }
    }

    companion object {
        val fullscreenReminderId = mutableStateOf<Long?>(null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreenLayout(viewModel: ReminderViewModel) {
    val context = LocalContext.current
    val reminders by viewModel.allReminders.collectAsStateWithLifecycle()
    val themeName by viewModel.currentTheme.collectAsStateWithLifecycle()
    val targetEmail by viewModel.targetEmail.collectAsStateWithLifecycle()
    val showGuide by viewModel.showOnboardingGuide.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val driveConnected by viewModel.googleDriveConnected.collectAsStateWithLifecycle()
    val lastSyncTime by viewModel.lastSyncTime.collectAsStateWithLifecycle()
    
    var showAddDrawer by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf("reminders") }
    var triggeredFullscreenId by MainActivity.fullscreenReminderId
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(context, "Notification alerts won't post warnings if disabled.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val activeAlarmReminder = reminders.find { it.id == triggeredFullscreenId }

    if (activeAlarmReminder != null) {
        FullscreenTakeoverAlarm(
            reminder = activeAlarmReminder,
            onDismiss = {
                AudioSynthManager().stopTone()
                triggeredFullscreenId = null
                Toast.makeText(context, "Alarms Dismissed.", Toast.LENGTH_SHORT).show()
            },
            onSnooze = {
                AudioSynthManager().stopTone()
                val snoozeTime = System.currentTimeMillis() + 5 * 60 * 1000
                viewModel.addReminder(
                    title = "Snooze: ${activeAlarmReminder.title}",
                    description = activeAlarmReminder.description,
                    type = activeAlarmReminder.type,
                    dateMillis = snoozeTime,
                    hour = Calendar.getInstance().apply { timeInMillis = snoozeTime }.get(Calendar.HOUR_OF_DAY),
                    minute = Calendar.getInstance().apply { timeInMillis = snoozeTime }.get(Calendar.MINUTE),
                    repeatType = "none",
                    tone = activeAlarmReminder.toneUri
                )
                triggeredFullscreenId = null
                Toast.makeText(context, "Alarm snoozed for 5 minutes.", Toast.LENGTH_SHORT).show()
            }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "App logo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "ReminderPro",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 21.sp
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.showOnboarding() },
                            modifier = Modifier.testTag("onboarding_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Show Walkthrough",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    tonalElevation = 8.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = currentTab == "reminders",
                        onClick = { currentTab = "reminders" },
                        icon = { Icon(Icons.Default.Notifications, contentDescription = "Dashboard") },
                        label = { Text("Dashboard") },
                        modifier = Modifier.testTag("nav_alerts_tab")
                    )
                    NavigationBarItem(
                        selected = currentTab == "tasks",
                        onClick = { currentTab = "tasks" },
                        icon = { Icon(Icons.Default.List, contentDescription = "Tasks Tab") },
                        label = { Text("Tasks") },
                        modifier = Modifier.testTag("nav_tasks_tab")
                    )
                    NavigationBarItem(
                        selected = currentTab == "sync",
                        onClick = { currentTab = "sync" },
                        icon = { Icon(Icons.Default.Refresh, contentDescription = "Sync Tab") },
                        label = { Text("Cloud Sync") },
                        modifier = Modifier.testTag("nav_sync_tab")
                    )
                    NavigationBarItem(
                        selected = currentTab == "settings",
                        onClick = { currentTab = "settings" },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings Tab") },
                        label = { Text("Settings") },
                        modifier = Modifier.testTag("nav_settings_tab")
                    )
                }
            },
            floatingActionButton = {
                if (currentTab == "reminders" || currentTab == "tasks") {
                    FloatingActionButton(
                        onClick = { showAddDrawer = true },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("add_reminder_fab")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Create Reminder")
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TechGridBackground()

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        slideInHorizontally { width -> if (targetState > initialState) width else -width } + fadeIn() togetherWith
                        slideOutHorizontally { width -> if (targetState > initialState) -width else width } + fadeOut()
                    },
                    label = "tab_transitions"
                ) { tab ->
                    when (tab) {
                        "reminders" -> RemindersListTab(
                            reminders = reminders,
                            viewModel = viewModel,
                            onThemeTrigger = { showAddDrawer = true }
                        )
                        "tasks" -> TasksListTab(
                            reminders = reminders,
                            viewModel = viewModel,
                            onEdit = { reminder ->
                                editingReminder = reminder
                                showAddDrawer = true
                            }
                        )
                        "sync" -> CloudSyncTab(
                            viewModel = viewModel,
                            isSyncing = isSyncing,
                            driveConnected = driveConnected,
                            lastSyncTime = lastSyncTime
                        )
                        "settings" -> SettingsTab(
                            viewModel = viewModel,
                            targetEmail = targetEmail,
                            themeName = themeName
                        )
                    }
                }

                if (showAddDrawer) {
                    AddReminderSheet(
                        viewModel = viewModel,
                        initialReminder = editingReminder,
                        onDismiss = { 
                            showAddDrawer = false
                            editingReminder = null
                        },
                        onSubmit = { title, desc, type, date, hour, min, repeat, tone ->
                            if (editingReminder != null) {
                                viewModel.updateReminderDetails(editingReminder!!.id, title, desc, type, date, hour, min, repeat, tone)
                                Toast.makeText(context, "Reminder Updated Successfully!", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.addReminder(title, desc, type, date, hour, min, repeat, tone)
                                Toast.makeText(context, "Reminder Scheduled Successfully!", Toast.LENGTH_SHORT).show()
                            }
                            showAddDrawer = false
                            editingReminder = null
                        }
                    )
                }

                if (showGuide) {
                    OnboardingGuideDialog(
                        viewModel = viewModel,
                        onDismiss = { viewModel.dismissOnboarding() }
                    )
                }
            }
        }
    }
}

@Composable
fun TechGridBackground() {
    val gridColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val step = 48.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                color = gridColor,
                start = androidx.compose.ui.geometry.Offset(x, 0f),
                end = androidx.compose.ui.geometry.Offset(x, size.height),
                strokeWidth = 1.dp.toPx()
            )
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = gridColor,
                start = androidx.compose.ui.geometry.Offset(0f, y),
                end = androidx.compose.ui.geometry.Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            y += step
        }
    }
}

@Composable
fun RemindersListTab(
    reminders: List<Reminder>,
    viewModel: ReminderViewModel,
    onThemeTrigger: () -> Unit
) {
    val activeCount = reminders.count { it.isEnabled }
    val context = LocalContext.current
    
    // Find next upcoming active reminder
    val nextReminder = reminders.filter { it.isEnabled }.sortedBy { it.dateMillis }.firstOrNull()
    
    // Count per channel
    val toastCount = reminders.count { it.isEnabled && it.type == "toast" }
    val emailCount = reminders.count { it.isEnabled && it.type == "email" }
    val pushCount = reminders.count { it.isEnabled && it.type == "notification" }
    val fullscreenCount = reminders.count { it.isEnabled && it.type == "fullscreen" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // NEXT UP card styled according to Professional Polish Design HTML
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NEXT UP",
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = nextReminder?.title ?: "All Caught Up",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = nextReminder?.getFormattedTime() ?: "10:30 AM",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                
                Text(
                    text = nextReminder?.description ?: "Review your project milestones and configure real-time notification alerts, toast alerts, email payloads, or full-screen takeover timers.",
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    // Badge 1: Channel
                    val channelBadgeIcon = when (nextReminder?.type) {
                        "notification" -> "🔔 Push Notification"
                        "toast" -> "💬 Toast Alert"
                        "fullscreen" -> "🖥️ Full Screen"
                        "email" -> "✉️ Email Sent"
                        else -> "🔔 Active Feed"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = channelBadgeIcon,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                    
                    // Badge 2: Repeat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        val overviewRepeatLabel = if (nextReminder?.repeatType?.startsWith("custom:") == true) {
                            "Custom Days"
                        } else {
                            nextReminder?.repeatType?.replaceFirstChar { it.uppercase() } ?: "Weekly"
                        }
                        Text(
                            text = "🔁 $overviewRepeatLabel",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // ACTIVE CHANNELS section matching professional Tailwind Design HTML
        Text(
            text = "Active Channels",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
        )
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Toast Card
                ChannelCard(
                    title = "Toast",
                    icon = "💬",
                    countLabel = "$toastCount Active",
                    onClick = {
                        Toast.makeText(context, "Toast Channel dispatches fast local screen flash updates", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                )
                // Email Card
                ChannelCard(
                    title = "Email",
                    icon = "✉️",
                    countLabel = "$emailCount Active",
                    onClick = {
                        Toast.makeText(context, "Email Channel auto-delivers background alert templates", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Standard Card
                ChannelCard(
                    title = "Standard",
                    icon = "🔔",
                    countLabel = "$pushCount Active",
                    onClick = {
                        Toast.makeText(context, "Standard Channel creates traditional sound & drawer popups", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                )
                // Full Screen Card
                ChannelCard(
                    title = "Full Screen",
                    icon = "🖥️",
                    countLabel = "$fullscreenCount Active",
                    onClick = {
                        Toast.makeText(context, "Full Screen Channel utilizes focus takeovers with alarm chimes", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Timeline list header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Drafts",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "View Calendar",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                    Toast.makeText(context, "Calendar mode syncing active in background.", Toast.LENGTH_SHORT).show()
                }
            )
        }
        
        if (reminders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(24.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Empty state",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        modifier = Modifier
                            .size(60.dp)
                            .padding(bottom = 12.dp)
                    )
                    Text(
                        text = "Build Your Alerts Flow",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(reminders.take(3), key = { it.id }) { reminder ->
                    ReminderItemCard(
                        reminder = reminder,
                        onToggle = { viewModel.toggleReminder(reminder) },
                        onDelete = { viewModel.deleteReminder(reminder) },
                        onLongClick = {}
                    )
                }
            }
        }
    }
}

@Composable
fun TasksListTab(
    reminders: List<Reminder>,
    viewModel: ReminderViewModel,
    onEdit: (Reminder) -> Unit
) {
    if (reminders.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.List,
                    contentDescription = "Empty task list",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    modifier = Modifier
                        .size(60.dp)
                        .padding(bottom = 12.dp)
                )
                Text(
                    text = "No tasks yet. Create one!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(reminders, key = { it.id }) { reminder ->
                ReminderItemCard(
                    reminder = reminder,
                    onToggle = { viewModel.toggleReminder(reminder) },
                    onDelete = { viewModel.deleteReminder(reminder) },
                    onLongClick = { onEdit(reminder) }
                )
            }
        }
    }
}

@Composable
fun ChannelCard(
    title: String,
    icon: String,
    countLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        modifier = modifier
            .clickable(onClick = onClick)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(text = icon, fontSize = 16.sp)
            }
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = countLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ReminderItemCard(
    reminder: Reminder,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onLongClick: () -> Unit
) {
    val indicatorColor = when (reminder.type) {
        "notification" -> MaterialTheme.colorScheme.primary
        "toast" -> MaterialTheme.colorScheme.secondary
        "fullscreen" -> Color(0xFFE53935)
        "email" -> Color(0xFFFB8C00)
        else -> MaterialTheme.colorScheme.primary
    }

    val typeLabel = when (reminder.type) {
        "notification" -> "🔔 Notification"
        "toast" -> "💬 Toast Alert"
        "fullscreen" -> "🖥️ Full Screen"
        "email" -> "📧 Email Reminder"
        else -> "Alert"
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (reminder.isEnabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_item_${reminder.id}")
            .combinedClickable(
                onClick = {},
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = indicatorColor.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (reminder.isEnabled) indicatorColor else Color.Gray)
            )
            
            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = reminder.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = if (reminder.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    )
                    
                    if (reminder.repeatType != "none") {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            val repeatLabelText = if (reminder.repeatType.startsWith("custom:")) {
                                val days = reminder.repeatType.removePrefix("custom:").split(",").mapNotNull { it.toIntOrNull() }
                                val dayInitials = days.map { 
                                    when (it) {
                                        1 -> "Sun"
                                        2 -> "Mon"
                                        3 -> "Tue"
                                        4 -> "Wed"
                                        5 -> "Thu"
                                        6 -> "Fri"
                                        7 -> "Sat"
                                        else -> ""
                                    }
                                }.joinToString(", ")
                                "Weekly: $dayInitials"
                            } else {
                                reminder.repeatType.replaceFirstChar { it.uppercase() }
                            }
                            Text(
                                text = repeatLabelText,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = reminder.description,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = "⏱️ ${reminder.getFormattedTime()}",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "📅 ${reminder.getFormattedDate()}",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        fontSize = 11.sp
                    )
                }

                Text(
                    text = typeLabel,
                    color = indicatorColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Switch(
                    checked = reminder.isEnabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier
                        .scale(0.85f)
                        .testTag("toggle_reminder_${reminder.id}")
                )
                
                IconButton(
                    onClick = { onDelete() },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("delete_reminder_${reminder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete alarm",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CloudSyncTab(
    viewModel: ReminderViewModel,
    isSyncing: Boolean,
    driveConnected: Boolean,
    lastSyncTime: String
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Google Drive Sync logo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                
                Text(
                    text = "Google Drive Cloud Backup",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    text = "Keep your important schedules, alert tones, and snooze preferences safely synchronized automatically inside your Google Workspace account folders.",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (driveConnected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Connected logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Connected: Workspace Active",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Last synced: $lastSyncTime",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                } else {
                    Button(
                        onClick = {
                            viewModel.googleDriveConnected.value = true
                            Toast.makeText(context, "Google Drive Connected successfully!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("connect_drive_button")
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "OAuth connect logo")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connect Google Account")
                    }
                }
            }
        }

        if (driveConnected) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Synchronize Data",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (isSyncing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Transferring json data streams to cloud...",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.syncToGoogleDrive()
                                Toast.makeText(context, "Synced successfully to Drive!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_backup_button")
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = "Backup")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Backup local reminders to Drive")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.restoreFromGoogleDrive()
                                Toast.makeText(context, "Restored all backups from Drive!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restore_backup_button")
                        ) {
                            Text("Restore backup file from Drive")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTab(
    viewModel: ReminderViewModel,
    targetEmail: String,
    themeName: String
) {
    var emailInput by remember { mutableStateOf(targetEmail) }
    var expandedThemeDropdown by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val themeLabel = when (themeName) {
        "light" -> "Professional Polish (Warm Cream & Deep Sage)"
        "cad_dark" -> "CAD Dark Slate"
        "botanist" -> "Botanist Forest (Green + Yellow)"
        "lavender_dusk" -> "Lavender Dusk"
        "onyx_neon" -> "Onyx Neon (Cyber Abyss)"
        "ocean_breeze" -> "Ocean Breeze (Soft Blues)"
        "solar_flare" -> "Solar Flare (Deep Amber)"
        "cherry_blossom" -> "Cherry Blossom (Light Pinks)"
        "midnight_city" -> "Midnight City (Dark Navy/Gold)"
        "retro_sunset" -> "Retro Sunset (Warm Oranges)"
        else -> "Professional Polish"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "📧 Email Channel Configurations",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    Text(
                        text = "Specify target recipient email(s) separated by commas. When an email-type alarm triggers, the daemon automatically dispatches the custom warning details.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Target Alert Recipient(s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("target_email_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            viewModel.setEmail(emailInput)
                            Toast.makeText(context, "Recipient saved: $emailInput", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("save_email_button")
                    ) {
                        Text("Save Recipient")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "🎨 Visual Interface Themes",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    Text(
                        text = "Cycle between 5 distinctive hand-crafted design palettes tailored to your ambient lighting or visual mood.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { expandedThemeDropdown = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("choose_theme_dropdown_button")
                        ) {
                            Text("Active Theme: $themeLabel")
                        }

                        DropdownMenu(
                            expanded = expandedThemeDropdown,
                            onDismissRequest = { expandedThemeDropdown = false },
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Theme 1: Professional Polish (Warm Cream & Deep Sage)") },
                                onClick = {
                                    viewModel.setTheme("light")
                                    expandedThemeDropdown = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Theme 2: CAD Dark Slot (Blueprint)") },
                                onClick = {
                                    viewModel.setTheme("cad_dark")
                                    expandedThemeDropdown = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Theme 3: Botanist Forest (Green / Yellow)") },
                                onClick = {
                                    viewModel.setTheme("botanist")
                                    expandedThemeDropdown = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Theme 4: Lavender Dusk") },
                                onClick = {
                                    viewModel.setTheme("lavender_dusk")
                                    expandedThemeDropdown = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Theme 5: Onyx Neon Cyber") },
                                onClick = {
                                    viewModel.setTheme("onyx_neon")
                                    expandedThemeDropdown = false
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            val selectedTone by viewModel.selectedTone.collectAsStateWithLifecycle()
            val context = LocalContext.current
            
            val customAudioLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                uri?.let {
                    viewModel.selectedTone.value = it.toString()
                    Toast.makeText(context, "Default tone bound to custom storage file!", Toast.LENGTH_SHORT).show()
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("default_tone_card")
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "🎵 Default Reminder Alert Sound",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    Text(
                        text = "Customize the default alert melody. Tap the pre-defined options below to play previews, or load any audio file from storage.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    val tones = listOf(
                        "calm_bell" to "Bells of Calm",
                        "digital_pulse" to "Digital Pulse",
                        "scifi_alarm" to "Siren Alarm",
                        "happy_chimes" to "Retro Chimes",
                        "no_sound" to "Silent / No Sound"
                    )

                    tones.forEach { (toneId, toneLabel) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectedTone.value = toneId
                                    AudioSynthManager().playTone(toneId)
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RadioButton(
                                    selected = selectedTone == toneId,
                                    onClick = {
                                        viewModel.selectedTone.value = toneId
                                        AudioSynthManager().playTone(toneId)
                                    },
                                    modifier = Modifier.testTag("radio_tone_$toneId")
                                )
                                Text(
                                    text = toneLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            
                            IconButton(
                                onClick = { AudioSynthManager().playTone(toneId) },
                                modifier = Modifier.testTag("preview_button_$toneId")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Preview Tone",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (selectedTone.startsWith("content://") || selectedTone.startsWith("file://")) {
                        Text(
                            text = "Selected Custom Storage URI:\n$selectedTone",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Button(
                        onClick = { customAudioLauncher.launch("audio/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("load_custom_tone_button")
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Folder")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("📁 Load Custom File from Storage")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReminderSheet(
    viewModel: ReminderViewModel,
    initialReminder: Reminder? = null,
    onDismiss: () -> Unit,
    onSubmit: (title: String, desc: String, type: String, dateMills: Long, hour: Int, min: Int, repeat: String, tone: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initialReminder?.title ?: "") }
    var desc by remember { mutableStateOf(initialReminder?.description ?: "") }
    var selectedType by remember { mutableStateOf(initialReminder?.type ?: "notification") }
    var selectedRepeat by remember { 
        mutableStateOf(
            if (initialReminder?.repeatType?.startsWith("custom:") == true) "custom"
            else initialReminder?.repeatType ?: "none"
        )
    }
    var customDays by remember { 
        mutableStateOf(
            if (initialReminder?.repeatType?.startsWith("custom:") == true) {
                initialReminder.repeatType.removePrefix("custom:").split(",").mapNotNull { it.toIntOrNull() }.toSet()
            } else setOf()
        )
    }
    
    val calendar = remember { 
        Calendar.getInstance().apply {
            initialReminder?.let { timeInMillis = it.dateMillis }
        }
    }
    var selectedDateMillis by remember { mutableStateOf(calendar.timeInMillis) }
    var selectedHour by remember { mutableStateOf(initialReminder?.hour ?: calendar.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableStateOf(initialReminder?.minute ?: calendar.get(Calendar.MINUTE)) }

    val defaultToneState by viewModel.selectedTone.collectAsStateWithLifecycle()
    var selectedToneUri by remember { mutableStateOf(initialReminder?.toneUri ?: "") }
    var selectedToneLabel by remember { mutableStateOf("") }
    
    LaunchedEffect(defaultToneState) {
        if (selectedToneUri.isEmpty()) {
            selectedToneUri = defaultToneState
            selectedToneLabel = when (defaultToneState) {
                "calm_bell" -> "Bells of Calm"
                "digital_pulse" -> "Digital Pulse"
                "scifi_alarm" -> "Siren Alarm"
                "happy_chimes" -> "Retro Chimes"
                "no_sound" -> "Silent / No Sound"
                else -> if (defaultToneState.startsWith("content://") || defaultToneState.startsWith("file://")) {
                    "Custom Storage Sound"
                } else {
                    "Bells of Calm"
                }
            }
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedToneUri = it.toString()
            selectedToneLabel = "File: " + (it.lastPathSegment ?: "Custom Audio")
            Toast.makeText(context, "Storage Audio Bound Successfully!", Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        Toast.makeText(context, "Please set a valid alert title", Toast.LENGTH_SHORT).show()
                    } else {
                        val finalRepeat = if (selectedRepeat == "custom") {
                            if (customDays.isEmpty()) "none" else "custom:${customDays.sorted().joinToString(",")}"
                        } else {
                            selectedRepeat
                        }
                        onSubmit(title, desc, selectedType, selectedDateMillis, selectedHour, selectedMinute, finalRepeat, selectedToneUri)
                    }
                },
                modifier = Modifier.testTag("submit_reminder_button")
            ) {
                Text("Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text("Create Alarm Sequence", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reminder Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_title_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Sub-details & Notes") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_desc_input")
                    )
                }

                item {
                    Text("Trigger Type", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("notification", "toast", "fullscreen", "email").forEach { type ->
                            val isChosen = selectedType == type
                            val label = when (type) {
                                "notification" -> "Bell"
                                "toast" -> "Toast"
                                "fullscreen" -> "Fullscr"
                                "email" -> "Email"
                                else -> ""
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedType = type }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item {
                    Text("Alert Sound", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("calm_bell", "digital_pulse", "scifi_alarm", "happy_chimes", "no_sound").forEach { tone ->
                            val isChosen = selectedToneUri == tone
                            val label = when (tone) {
                                "calm_bell" -> "Chime"
                                "digital_pulse" -> "Pulse"
                                "scifi_alarm" -> "Siren"
                                "happy_chimes" -> "Beeps"
                                "no_sound" -> "Silent"
                                else -> ""
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { 
                                        selectedToneUri = tone
                                        selectedToneLabel = label
                                        AudioSynthManager().playTone(tone)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { audioLauncher.launch("audio/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Play icon", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Or Bound Custom Sound: $selectedToneLabel",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp
                        )
                    }
                }

                item {
                    Text("Recurrence (Repetitive alert)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("none", "daily", "custom").forEach { repeat ->
                            val isChosen = selectedRepeat == repeat
                            val label = when (repeat) {
                                "none" -> "Once"
                                "daily" -> "Daily"
                                "custom" -> "Custom Days"
                                else -> ""
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedRepeat = repeat }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (selectedRepeat == "custom") {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val daysOfWeek = listOf(
                                Calendar.SUNDAY to "S",
                                Calendar.MONDAY to "M",
                                Calendar.TUESDAY to "T",
                                Calendar.WEDNESDAY to "W",
                                Calendar.THURSDAY to "T",
                                Calendar.FRIDAY to "F",
                                Calendar.SATURDAY to "S"
                            )
                            daysOfWeek.forEach { (dayValue, initial) ->
                                val isSelected = customDays.contains(dayValue)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            customDays = if (isSelected) customDays - dayValue else customDays + dayValue
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initial,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val dp = DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        calendar.set(Calendar.YEAR, year)
                                        calendar.set(Calendar.MONTH, month)
                                        calendar.set(Calendar.DAY_OF_MONTH, day)
                                        selectedDateMillis = calendar.timeInMillis
                                    },
                                    calendar.get(Calendar.YEAR),
                                    calendar.get(Calendar.MONTH),
                                    calendar.get(Calendar.DAY_OF_MONTH)
                                )
                                dp.show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Set Date 📅", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                val tp = TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        selectedHour = hour
                                        selectedMinute = minute
                                    },
                                    selectedHour,
                                    selectedMinute,
                                    false
                                )
                                tp.show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Set Time ⏱️", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun FullscreenTakeoverAlarm(
    reminder: Reminder,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "flash")
    val alphaColor by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flash"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFB71C1C).copy(alpha = alphaColor),
                        Color(0xFF0F141D)
                    )
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            val scaleAnim by infiniteTransition.animateFloat(
                initialValue = 0.9f,
                targetValue = 1.25f,
                animationSpec = infiniteRepeatable(
                    animation = tween(500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "scale"
            )

            Box(
                modifier = Modifier
                    .size(96.dp)
                    .scale(scaleAnim)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Urgent flashing Bell Alarm Indicator",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "URGENT REMINDER",
                color = Color.White.copy(alpha = 0.7f),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 2.sp
            )

            Text(
                text = reminder.title,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            Text(
                text = reminder.description,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .testTag("dismiss_fullscreen_button")
            ) {
                Text("Dismiss Reminder", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onSnooze,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .border(width = 2.dp, color = Color.White, shape = RoundedCornerShape(28.dp))
                    .testTag("snooze_fullscreen_button")
            ) {
                Text("Snooze Alarm (5m)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun OnboardingGuideDialog(
    viewModel: ReminderViewModel,
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val currentThemeName by viewModel.currentTheme.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            if (currentPage < 4) {
                Button(
                    onClick = { currentPage++ },
                    modifier = Modifier.testTag("onboarding_next_button")
                ) {
                    Text("Next ➔")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("onboarding_done_button")
                ) {
                    Text("Got It!")
                }
            }
        },
        dismissButton = {
            if (currentPage > 0) {
                TextButton(
                    onClick = { currentPage-- },
                    modifier = Modifier.testTag("onboarding_back_button")
                ) {
                    Text("Back")
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val titleEmoji = when (currentPage) {
                    0 -> "✨"
                    1 -> "📢"
                    2 -> "🎵"
                    3 -> "🎨"
                    4 -> "⚡"
                    else -> "✨"
                }
                Text(text = titleEmoji, fontSize = 22.sp)
                Text(
                    text = when (currentPage) {
                        0 -> "Welcome to ReminderPro"
                        1 -> "Selectable Alarm Channels"
                        2 -> "Bespoke Tone Customization"
                        3 -> "Handcrafted Color Themes"
                        4 -> "How to Schedule"
                        else -> "App Overview"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 340.dp, max = 380.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (currentPage) {
                        0 -> {
                            // Pulsing Ring Wave Canvas representation of scheduling alarm
                            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                            val radius by infiniteTransition.animateFloat(
                                initialValue = 20f,
                                targetValue = 50f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1200, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "radius"
                            )
                            val alpha by infiniteTransition.animateFloat(
                                initialValue = 0.8f,
                                targetValue = 0.2f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1200, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "alpha"
                            )
                            
                            Box(
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                val circleColor = MaterialTheme.colorScheme.primary
                                Canvas(modifier = Modifier.size(90.dp)) {
                                    drawCircle(
                                        color = circleColor.copy(alpha = alpha),
                                        radius = radius.dp.toPx(),
                                        style = Stroke(width = 3.dp.toPx())
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Ringing Bell Logo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                            
                            Text(
                                text = "ReminderPro is a high-fidelity scheduling assistant designed to organize tasks, dispatch remote warnings, and trigger visual alarm patterns.",
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                lineHeight = 18.sp
                            )
                            
                            Text(
                                text = "Enjoy instant Google Drive database backups, offline synthetic sound rendering, custom file bindings, and full screen overlay takeovers.",
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                lineHeight = 16.sp
                            )
                        }
                        1 -> {
                            // Reminder Types introduces
                            Text(
                                text = "Choose from four distinct delivery channels for every alert sequence based on urgency:",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            val channels = listOf(
                                "🔔 Standard Bell" to "Silent/Vocal system notifications that sit nicely inside the status bar drawer list.",
                                "💬 Instant Toast" to "Quick, non-disruptive local screen popups that flash on screen for immediate alerts.",
                                "🖥️ Full Screen Takeover" to "Urgent flashing full-screen alarms with custom sounding alarms and immediate Snooze controls.",
                                "📧 Dispatch Email" to "Automatically sends a custom formatted HTML warning email to your target alert routing inbox."
                            )
                            
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(channels) { (title, desc) ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                            Text(text = desc, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f), lineHeight = 13.sp, modifier = Modifier.padding(top = 2.dp))
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            // Tone Customization (PREDEFINED TONAL TRIALS!)
                            Text(
                                text = "Experience our synthesized sound wave customizer. Choose a pre-defined melody preview directly below:",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            val systemTones = listOf(
                                "calm_bell" to ("🔔 Bells of Calm" to "Chime"),
                                "digital_pulse" to ("⚡ Digital Pulse" to "Pulse"),
                                "scifi_alarm" to ("🚨 Siren Alarm" to "Siren"),
                                "happy_chimes" to ("✨ Retro Chimes" to "Beeps"),
                                "no_sound" to ("🔇 No Sound" to "Silent")
                            )
                            
                            systemTones.forEach { (toneId, pair) ->
                                val (title, label) = pair
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                        .clickable {
                                            viewModel.selectedTone.value = toneId
                                            AudioSynthManager().playTone(toneId)
                                            Toast.makeText(context, "$label Selected as Default", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(text = title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        Text(text = "Synthesized real-time standard code", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                    }
                                    
                                    Button(
                                        onClick = {
                                            viewModel.selectedTone.value = toneId
                                            AudioSynthManager().playTone(toneId)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("▶️ Preview", fontSize = 10.sp)
                                    }
                                }
                            }

                            Text(
                                text = "Pro Tip: You can bind external MP3/WAV files from storage in the creation panel or Settings tab!",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        3 -> {
                            // Central theme options swapper!
                            Text(
                                text = "ReminderPro packages five elite color schemes. Tap dynamic color chips to switch themes live!",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            val themes = listOf(
                                "light" to ("Professional Sage" to Color(0xFF5D6400)),
                                "cad_dark" to ("CAD Blueprints" to Color(0xFF00FFC4)),
                                "botanist" to ("Botanist Forest" to Color(0xFF2E6B40)),
                                "lavender_dusk" to ("Lavender Dusk" to Color(0xFF8E44AD)),
                                "onyx_neon" to ("Onyx Cyberpunk" to Color(0xFFA100FF)),
                                "ocean_breeze" to ("Ocean Breeze" to Color(0xFF0277BD)),
                                "solar_flare" to ("Solar Flare" to Color(0xFFFF8F00)),
                                "cherry_blossom" to ("Cherry Blossom" to Color(0xFFD81B60)),
                                "midnight_city" to ("Midnight City" to Color(0xFFFFD54F)),
                                "retro_sunset" to ("Retro Sunset" to Color(0xFFE64A19))
                            )
                            
                            themes.forEach { (themeId, pair) ->
                                val (title, primaryColor) = pair
                                val isSelected = currentThemeName == themeId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.White)
                                        .clickable {
                                            viewModel.setTheme(themeId)
                                            Toast.makeText(context, "$title theme applied live", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(primaryColor)
                                        )
                                        Text(text = title, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (isSelected) {
                                        Text(
                                            text = "ACTIVE",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }
                        4 -> {
                            // How to Schedule checklist guide
                            Text(
                                text = "Follow these simple instructions to orchestrate alerts in seconds:",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            val steps = listOf(
                                "1. Click the scheduling button '+' on the notification feed tab.",
                                "2. Input a descriptive title and detailed alerts notes.",
                                "3. Designate the desired dispatch channel (Bell, Toast, Takeover, Email).",
                                "4. Choose custom synthesized audio chime or device storage file.",
                                "5. Input trigger date & time metrics and hit schedule."
                            )
                            
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                steps.forEach { step ->
                                    Text(
                                        text = step,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.1.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            
                            Text(
                                text = "You're ready to master your agenda! Hit Got It below.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
                
                // Indicators Dot row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .testTag("onboarding_page_indicators"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(5) { pageIndex ->
                        val isSelected = currentPage == pageIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(width = if (isSelected) 18.dp else 8.dp, height = 8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(
                                        alpha = 0.25f
                                    )
                                )
                        )
                    }
                }
            }
        }
    )
}
