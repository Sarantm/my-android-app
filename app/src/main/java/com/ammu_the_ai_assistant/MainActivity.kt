package com.ammu_the_ai_assistant

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// ─── Design tokens ───────────────────────────────────────────────
private val BG_COLOR   = Color(0xFF000000)
private val CARD_COLOR = Color(0xFF0A0A0F)
private val SURFACE    = Color(0xFF12121A)
private val ACCENT     = Color(0xFF7C5CBF)
private val ACCENT_DIM = Color(0xFF2A1F50)
private val GREEN      = Color(0xFF4CAF82)
private val DIVIDER    = Color(0xFF1C1C26)
private val RED_DIM    = Color(0xFF7A2222)

// ─── Mode data ───────────────────────────────────────────────────
private val DEFAULT_MODES = listOf("Office", "Driving", "Meeting", "Busy", "Sleep")
private const val EMERGENCY_SUFFIX = ". If it's an emergency, reply with 'URGENT'."
private val MODE_PRESETS = mapOf(
    "Office"  to "I am currently at work, respond only if it's an emergency$EMERGENCY_SUFFIX",
    "Driving" to "I'm driving right now$EMERGENCY_SUFFIX",
    "Meeting" to "In a meeting right now$EMERGENCY_SUFFIX",
    "Busy"    to "I'm currently occupied$EMERGENCY_SUFFIX",
    "Sleep"   to "I'm resting$EMERGENCY_SUFFIX"
)

sealed class Screen { object Home : Screen(); object Modes : Screen() }

// ─── Activity ────────────────────────────────────────────────────
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkAndRequestPermissions()
        setContent { HomeScreen() }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter {
            ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty())
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
    }
}

// ─── Root composable ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val context     = LocalContext.current
    val prefs       = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    val scope       = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
    var selectedTab   by remember { mutableIntStateOf(0) }

    var selectedMode by remember { mutableStateOf(prefs.getString("selected_mode", "Office") ?: "Office") }
    var modesList    by remember {
        mutableStateOf(
            prefs.getString("modes_list", null)
                ?.split("|")?.filter { it.isNotEmpty() }
                ?: DEFAULT_MODES
        )
    }
    var modeEnabled     by remember { mutableStateOf(prefs.getBoolean("mode_enabled", false)) }
    var autoReply       by remember { mutableStateOf(prefs.getString("auto_reply", MODE_PRESETS["Office"]) ?: "") }
    var allowedContacts by remember {
        mutableStateOf(prefs.getString("allowed_contacts", "")?.split("|")?.filter { it.isNotEmpty() } ?: emptyList())
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var newModeName   by remember { mutableStateOf("") }
    var addModeError  by remember { mutableStateOf("") }
    var modeToDelete  by remember { mutableStateOf<String?>(null) }

    // ── Helpers ──────────────────────────────────────────────────
    fun selectMode(mode: String) {
        selectedMode = mode
        autoReply    = MODE_PRESETS[mode] ?: "Currently in $mode mode$EMERGENCY_SUFFIX"
        prefs.edit().putString("selected_mode", mode).putString("auto_reply", autoReply).apply()
        currentScreen = Screen.Home
    }

    fun deleteCustomMode(mode: String) {
        val updated = modesList.toMutableList().also { it.remove(mode) }
        modesList = updated
        prefs.edit().putString("modes_list", updated.joinToString("|")).apply()
        if (selectedMode == mode) selectMode(DEFAULT_MODES.first())
    }

    // ── Contact picker ───────────────────────────────────────────
    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri: Uri? ->
        uri?.let { contactUri ->
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null,
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactUri.lastPathSegment), null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name   = cursor.getString(cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME))
                    val number = cursor.getString(cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER))
                        .replace(Regex("[^0-9+]"), "")
                    val entry  = "$name:$number"
                    val updated = allowedContacts.toMutableList().apply { if (!contains(entry)) add(entry) }
                    allowedContacts = updated
                    prefs.edit().putString("allowed_contacts", updated.joinToString("|")).apply()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(1001)
    }

    // ─── Add Mode Dialog ──────────────────────────────────────────
    if (showAddDialog) {
        Dialog(onDismissRequest = { showAddDialog = false; newModeName = ""; addModeError = "" }) {
            Surface(shape = RoundedCornerShape(20.dp), color = SURFACE,
                modifier = Modifier.border(1.dp, DIVIDER, RoundedCornerShape(20.dp))) {
                Column(Modifier.padding(24.dp)) {
                    Text("New Mode", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Give your custom mode a name", color = Color.Gray, fontSize = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    StyledTextField(newModeName, { newModeName = it; addModeError = "" }, 1)
                    AnimatedVisibility(visible = addModeError.isNotEmpty()) {
                        Text(addModeError, color = Color(0xFFCF6679), fontSize = 12.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showAddDialog = false; newModeName = ""; addModeError = "" }) {
                            Text("Cancel", color = Color.Gray)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val trimmed = newModeName.trim()
                                when {
                                    trimmed.isEmpty() -> addModeError = "Name cannot be empty"
                                    modesList.any { it.equals(trimmed, ignoreCase = true) } ->
                                        addModeError = "Mode already exists"
                                    else -> {
                                        val updated = modesList.toMutableList().also { it.add(trimmed) }
                                        modesList = updated
                                        prefs.edit().putString("modes_list", updated.joinToString("|")).apply()
                                        showAddDialog = false; newModeName = ""; addModeError = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ACCENT),
                            shape  = RoundedCornerShape(10.dp)
                        ) { Text("Save Mode") }
                    }
                }
            }
        }
    }

    // ─── Long-press delete confirmation ───────────────────────────
    modeToDelete?.let { mode ->
        AlertDialog(
            onDismissRequest = { modeToDelete = null },
            containerColor   = SURFACE,
            title   = { Text("Delete \"$mode\"?", color = Color.White, fontWeight = FontWeight.Bold) },
            text    = { Text("This custom mode will be permanently removed.", color = Color.Gray) },
            confirmButton = {
                Button(onClick = { deleteCustomMode(mode); modeToDelete = null },
                    colors = ButtonDefaults.buttonColors(containerColor = RED_DIM),
                    shape  = RoundedCornerShape(8.dp)) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { modeToDelete = null }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    // ─── Drawer + Scaffold ────────────────────────────────────────
    ModalNavigationDrawer(
        drawerState   = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = CARD_COLOR,
                modifier = Modifier.fillMaxWidth(0.75f)) {
                Spacer(Modifier.height(40.dp))
                Text("Ammu Agent", color = Color.White, fontSize = 24.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(24.dp))

                HorizontalDivider(color = DIVIDER, modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(8.dp))

                NavigationDrawerItem(
                    label    = { Text("Dashboard", color = Color.White) },
                    icon     = { Icon(Icons.Default.Dashboard, null, tint = Color.Gray) },
                    selected = selectedTab == 0 && currentScreen == Screen.Home,
                    onClick  = { selectedTab = 0; currentScreen = Screen.Home; scope.launch { drawerState.close() } },
                    colors   = NavigationDrawerItemDefaults.colors(selectedContainerColor = ACCENT_DIM)
                )
                NavigationDrawerItem(
                    label    = { Text("Call Logs", color = Color.White) },
                    icon     = { Icon(Icons.Default.Phone, null, tint = Color.Gray) },
                    selected = selectedTab == 1 && currentScreen == Screen.Home,
                    onClick  = { selectedTab = 1; currentScreen = Screen.Home; scope.launch { drawerState.close() } },
                    colors   = NavigationDrawerItemDefaults.colors(selectedContainerColor = ACCENT_DIM)
                )
                NavigationDrawerItem(
                    label    = { Text("Message Logs", color = Color.White) },
                    icon     = { Icon(Icons.Default.Message, null, tint = Color.Gray) },
                    selected = selectedTab == 2 && currentScreen == Screen.Home,
                    onClick  = { selectedTab = 2; currentScreen = Screen.Home; scope.launch { drawerState.close() } },
                    colors   = NavigationDrawerItemDefaults.colors(selectedContainerColor = ACCENT_DIM)
                )

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = DIVIDER, modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(8.dp))

                // ── MODES entry in drawer ──────────────────────────
                NavigationDrawerItem(
                    label  = { Text("Modes", color = Color.White) },
                    icon   = { Icon(Icons.Default.Tune, null, tint = ACCENT) },
                    badge  = {
                        Box(modifier = Modifier
                            .background(ACCENT_DIM, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(selectedMode, color = ACCENT, fontSize = 10.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    },
                    selected = currentScreen == Screen.Modes,
                    onClick  = { currentScreen = Screen.Modes; scope.launch { drawerState.close() } },
                    colors   = NavigationDrawerItemDefaults.colors(selectedContainerColor = ACCENT_DIM)
                )
            }
        }
    ) {
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = CARD_COLOR, contentColor = ACCENT) {
                    NavigationBarItem(
                        selected = selectedTab == 0 && currentScreen == Screen.Home,
                        onClick  = { selectedTab = 0; currentScreen = Screen.Home },
                        icon     = { Icon(Icons.Default.Dashboard, null) },
                        label    = { Text("Status") },
                        colors   = NavigationBarItemDefaults.colors(
                            selectedIconColor = ACCENT, unselectedIconColor = Color.Gray, indicatorColor = ACCENT_DIM)
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1 && currentScreen == Screen.Home,
                        onClick  = { selectedTab = 1; currentScreen = Screen.Home },
                        icon     = { Icon(Icons.Default.Phone, null) },
                        label    = { Text("Calls") },
                        colors   = NavigationBarItemDefaults.colors(
                            selectedIconColor = ACCENT, unselectedIconColor = Color.Gray, indicatorColor = ACCENT_DIM)
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2 && currentScreen == Screen.Home,
                        onClick  = { selectedTab = 2; currentScreen = Screen.Home },
                        icon     = { Icon(Icons.Default.Message, null) },
                        label    = { Text("Messages") },
                        colors   = NavigationBarItemDefaults.colors(
                            selectedIconColor = ACCENT, unselectedIconColor = Color.Gray, indicatorColor = ACCENT_DIM)
                    )
                    NavigationBarItem(
                        selected = currentScreen == Screen.Modes,
                        onClick  = { currentScreen = Screen.Modes },
                        icon     = { Icon(Icons.Default.Tune, null) },
                        label    = { Text("Modes") },
                        colors   = NavigationBarItemDefaults.colors(
                            selectedIconColor = ACCENT, unselectedIconColor = Color.Gray, indicatorColor = ACCENT_DIM)
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().background(BG_COLOR).padding(innerPadding)) {

                AnimatedVisibility(
                    visible = currentScreen == Screen.Home,
                    enter   = fadeIn(tween(200)), exit = fadeOut(tween(150))
                ) {
                    when (selectedTab) {
                        0 -> DashboardTab(
                            context, prefs, scope, drawerState,
                            selectedMode, modeEnabled,
                            onModeEnabledChange = { v ->
                                modeEnabled = v
                                prefs.edit().putBoolean("mode_enabled", v).apply()
                                // AgentService is a CallScreeningService — it is bound automatically
                                // by the Android Telecom framework when set as the default screening app.
                                // Calling startForegroundService() on it crashes the app.
                                // The toggle only saves the enabled state to SharedPreferences;
                                // AgentService reads prefs.getBoolean("mode_enabled") on each call.
                            },
                            autoReply,
                            onAutoReplyChange = { autoReply = it; prefs.edit().putString("auto_reply", it).apply() },
                            allowedContacts,
                            onRemoveContact   = { entry ->
                                val updated = allowedContacts.toMutableList().also { it.remove(entry) }
                                allowedContacts = updated
                                prefs.edit().putString("allowed_contacts", updated.joinToString("|")).apply()
                            },
                            onAddContact  = { contactPicker.launch(null) },
                            onOpenModes   = { currentScreen = Screen.Modes }
                        )
                        1 -> LogScreen(context, "CALL")
                        2 -> LogScreen(context, "SMS")
                    }
                }

                AnimatedVisibility(
                    visible = currentScreen == Screen.Modes,
                    enter   = slideInHorizontally(tween(280)) { it / 4 } + fadeIn(tween(200)),
                    exit    = slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(150))
                ) {
                    ModesScreen(
                        modesList         = modesList,
                        selectedMode      = selectedMode,
                        onSelect          = { selectMode(it) },
                        onLongPressCustom = { modeToDelete = it },
                        onAddClick        = { showAddDialog = true },
                        onBack            = { currentScreen = Screen.Home }
                    )
                }
            }
        }
    }
}

// ─── Modes full screen ────────────────────────────────────────────
@Composable
fun ModesScreen(
    modesList: List<String>,
    selectedMode: String,
    onSelect: (String) -> Unit,
    onLongPressCustom: (String) -> Unit,
    onAddClick: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BG_COLOR)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        // Header — back button + title only, no redundant Add button here
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, "Back", tint = Color.White)
            }
            Spacer(Modifier.width(4.dp))
            Text("Modes", color = Color.White, fontSize = 22.sp,
                fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(8.dp))

        // Default modes
        SectionLabel("DEFAULT MODES")
        Spacer(Modifier.height(8.dp))
        DEFAULT_MODES.forEach { mode ->
            ModeCard(
                mode        = mode,
                isSelected  = mode == selectedMode,
                isDefault   = true,
                onTap       = { onSelect(mode) },
                onLongPress = {}
            )
        }

        Spacer(Modifier.height(20.dp))

        // Custom modes section label — show + icon only when list is non-empty
        val customModes = modesList.filter { it !in DEFAULT_MODES }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("CUSTOM MODES", modifier = Modifier.weight(1f))
            if (customModes.isNotEmpty()) {
                Text("Long press to delete", color = Color(0xFF555565), fontSize = 10.sp)
                Spacer(Modifier.width(10.dp))
                IconButton(
                    onClick  = onAddClick,
                    modifier = Modifier
                        .size(28.dp)
                        .background(ACCENT_DIM, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Add, "Add custom mode", tint = ACCENT,
                        modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (customModes.isEmpty()) {
            // Tappable empty state — single clear CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CARD_COLOR, RoundedCornerShape(12.dp))
                    .border(1.dp, ACCENT_DIM, RoundedCornerShape(12.dp))
                    .clickable { onAddClick() }
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AddCircleOutline, null, tint = ACCENT,
                        modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Add Custom Mode", color = Color.White, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap here to create your own mode", color = Color(0xFF555565),
                        fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
        } else {
            customModes.forEach { mode ->
                ModeCard(
                    mode        = mode,
                    isSelected  = mode == selectedMode,
                    isDefault   = false,
                    onTap       = { onSelect(mode) },
                    onLongPress = { onLongPressCustom(mode) }
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

// ─── Mode card with long-press support ───────────────────────────
@Composable
fun ModeCard(
    mode: String,
    isSelected: Boolean,
    isDefault: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val bg     = if (isSelected) ACCENT_DIM else CARD_COLOR
    val border = if (isSelected) ACCENT     else DIVIDER

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .pointerInput(mode) {
                detectTapGestures(
                    onTap       = { onTap() },
                    onLongPress = { if (!isDefault) onLongPress() }
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape)
            .background(if (isSelected) ACCENT else Color(0xFF2A2A3A)))
        Spacer(Modifier.width(12.dp))
        Text(mode,
            color      = if (isSelected) Color.White else Color.Gray,
            fontSize   = 16.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            modifier   = Modifier.weight(1f))
        if (isSelected)
            Icon(Icons.Default.Check, null, tint = ACCENT, modifier = Modifier.size(18.dp))
        else if (!isDefault)
            Icon(Icons.Default.TouchApp, "Long press to delete", tint = Color(0xFF2A2A3A),
                modifier = Modifier.size(16.dp))
    }
}

// ─── Dashboard tab ───────────────────────────────────────────────
@Composable
fun DashboardTab(
    context: Context,
    prefs: android.content.SharedPreferences,
    scope: kotlinx.coroutines.CoroutineScope,
    drawerState: DrawerState,
    selectedMode: String,
    modeEnabled: Boolean,
    onModeEnabledChange: (Boolean) -> Unit,
    autoReply: String,
    onAutoReplyChange: (String) -> Unit,
    allowedContacts: List<String>,
    onRemoveContact: (String) -> Unit,
    onAddContact: () -> Unit,
    onOpenModes: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(modifier = Modifier.padding(top = 24.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                Icon(Icons.Default.Menu, null, tint = Color.White)
            }
            Text("AI Agent Status", color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
        }

        SectionCard {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column {
                    Text(selectedMode, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(if (modeEnabled) "Agent is Filtering Calls" else "Agent is Sleeping",
                        color = if (modeEnabled) GREEN else Color.Gray)
                }
                Switch(checked = modeEnabled, onCheckedChange = onModeEnabledChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = ACCENT))
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onOpenModes, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ACCENT_DIM),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                Icon(Icons.Default.Tune, null, tint = ACCENT, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Change Mode", color = ACCENT, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(16.dp))

        SectionCard {
            LabelText("AUTO-REPLY MESSAGE")
            StyledTextField(autoReply, onAutoReplyChange, 3)
        }

        Spacer(Modifier.height(16.dp))

        SectionCard {
            LabelText("WHITELISTED VIPs")
            allowedContacts.forEach { entry ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, null, tint = ACCENT)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        val parts = entry.split(":")
                        Text(parts.getOrElse(0) { "Unknown" }, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(parts.getOrElse(1) { "" }, color = Color.Gray, fontSize = 12.sp)
                    }
                    IconButton(onClick = { onRemoveContact(entry) }) {
                        Icon(Icons.Default.Delete, null, tint = RED_DIM)
                    }
                }
            }
            OutlinedButton(onClick = onAddContact, modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, ACCENT_DIM)) {
                Icon(Icons.Default.Add, null, tint = ACCENT)
                Text(" Add VIP Contact", color = ACCENT)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ─── Log screen ──────────────────────────────────────────────────
@Composable
fun LogScreen(context: Context, type: String) {
    val db   = AppDatabase.getDatabase(context)
    val logs by db.logDao().getLogsByType(type).collectAsState(initial = emptyList())
    val fmt  = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(if (type == "CALL") "Screened Calls" else "Urgent Messages",
            color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        if (logs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No activity detected yet.", color = Color.Gray)
            }
        } else {
            LazyColumn {
                items(logs) { log ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (type == "CALL") Icons.Default.PhoneCallback else Icons.Default.Sms,
                                null, tint = if (type == "CALL") Color.Red else ACCENT,
                                modifier = Modifier.size(24.dp))
                            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                                Text(log.sender, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(log.content, color = Color.Gray, fontSize = 14.sp)
                                Text(fmt.format(Date(log.timestamp)), color = ACCENT, fontSize = 11.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

// ─── Shared helpers ───────────────────────────────────────────────
@Composable
fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = CARD_COLOR, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp, modifier = modifier)
}

@Composable
fun LabelText(text: String) {
    Text(text, color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
fun StyledTextField(v: String, onV: (String) -> Unit, l: Int) {
    BasicTextField(
        value = v, onValueChange = onV,
        textStyle   = TextStyle(color = Color.White, fontSize = 15.sp),
        cursorBrush = SolidColor(ACCENT),
        modifier    = Modifier.fillMaxWidth()
            .background(BG_COLOR, RoundedCornerShape(12.dp))
            .border(1.dp, DIVIDER, RoundedCornerShape(12.dp))
            .padding(16.dp),
        minLines = l
    )
}
