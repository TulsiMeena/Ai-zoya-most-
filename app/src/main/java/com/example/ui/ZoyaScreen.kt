package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.ZoyaForegroundService
import com.example.accessibility.ZoyaAccessibilityService
import com.example.live.ZoyaState
import android.provider.Settings
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanBright
import com.example.ui.theme.JarvisCyanDim
import com.example.ui.theme.JarvisDeepBlue
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisGold
import com.example.ui.theme.JarvisGoldDim
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisObsidianCard
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextGlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

data class VoiceOption(
    val id: String,
    val name: String,
    val description: String,
    val style: String,
    val defaultPitch: Float = 1.0f,
    val defaultSpeed: Float = 1.0f
)

val JARVIS_VOICE_LIST = listOf(
    VoiceOption("Puck", "J.A.R.V.I.S. (Classic British)", "Crisp, refined, witty butler & tactical AI", "Original JARVIS", 1.0f, 1.05f),
    VoiceOption("Charon", "J.A.R.V.I.S. (Deep Command)", "Deep, authoritative, tactical battle matrix", "Deep Baritone", 0.9f, 1.0f),
    VoiceOption("Kore", "Quantum Analytical", "Warm, ultra-precise, crystal-clear intellect", "Analytical AI", 1.05f, 1.0f),
    VoiceOption("Fenrir", "Titan War Machine", "Heavy resonance, bold robotic defense core", "Titan Heavy", 0.85f, 0.95f),
    VoiceOption("Aoede", "F.R.I.D.A.Y. Protocol", "Melodic, elegant, sophisticated companion", "Cyber Elegant", 1.15f, 1.05f)
)

@Composable
fun ZoyaScreen() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            JarvisHomeScreen(
                onNavigateToChat = { navController.navigate("chat") },
                onNavigateToVoice = { navController.navigate("voice_changer") }
            )
        }
        composable("chat") {
            JarvisConsoleScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("voice_changer") {
            JarvisVoiceChangerScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JarvisHomeScreen(
    onNavigateToChat: () -> Unit,
    onNavigateToVoice: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE) }
    val oldPrefs = remember { context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE) }

    fun getEffectiveKey(): String {
        val savedKey = prefs.getString("api_key", "")?.trim() ?: ""
        if (savedKey.isNotEmpty() && savedKey != "MY_GEMINI_API_KEY" && savedKey != "YOUR_API_KEY") {
            return savedKey
        }
        val oldSavedKey = oldPrefs.getString("api_key", "")?.trim() ?: ""
        if (oldSavedKey.isNotEmpty() && oldSavedKey != "MY_GEMINI_API_KEY" && oldSavedKey != "YOUR_API_KEY") {
            return oldSavedKey
        }
        val buildKey = try { BuildConfig.GEMINI_API_KEY.trim() } catch (e: Exception) { "" }
        if (buildKey.isNotEmpty() && buildKey != "MY_GEMINI_API_KEY" && buildKey != "YOUR_API_KEY") {
            return buildKey
        }
        return ""
    }

    var apiKey by remember { mutableStateOf(getEffectiveKey()) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var jarvisState by remember { mutableStateOf(ZoyaForegroundService.currentState) }
    var serviceStarted by remember { mutableStateOf(ZoyaForegroundService.activeService != null) }
    var showMenu by remember { mutableStateOf(false) }
    var promptText by remember { mutableStateOf("") }
    var isSmartUnlockEnabled by remember {
        mutableStateOf(prefs.getBoolean("smart_unlock_briefing", oldPrefs.getBoolean("smart_unlock_briefing", true)))
    }
    val currentVoiceId = remember {
        mutableStateOf(prefs.getString("selected_voice", "Puck") ?: "Puck")
    }
    val userSalutation = remember {
        mutableStateOf(prefs.getString("user_salutation", "Sir") ?: "Sir")
    }

    val isKeyConfigured = apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY" && apiKey != "YOUR_API_KEY"

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[android.Manifest.permission.RECORD_AUDIO] == true) {
            val intent = Intent(context, ZoyaForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
            serviceStarted = true
        } else {
            android.widget.Toast.makeText(context, "Microphone permission required for J.A.R.V.I.S. neural link!", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun startServiceWithPermissions() {
        val hasMic = ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasContacts = ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasPhone = ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (hasMic && hasContacts && hasPhone) {
            val intent = Intent(context, ZoyaForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
            serviceStarted = true
        } else {
            permissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.RECORD_AUDIO,
                    android.Manifest.permission.READ_CONTACTS,
                    android.Manifest.permission.CALL_PHONE
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        serviceStarted = (ZoyaForegroundService.activeService != null)
        jarvisState = ZoyaForegroundService.currentState
        ZoyaForegroundService.onStateChange = { state ->
            jarvisState = state
            serviceStarted = (ZoyaForegroundService.activeService != null)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    if (serviceStarted) JarvisCyanBright else Color.Gray,
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "J.A.R.V.I.S.",
                                    color = JarvisCyanBright,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp,
                                    letterSpacing = 2.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "MARK LXXXV",
                                    color = JarvisGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .background(JarvisGold.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = if (isKeyConfigured) "● Neural Link Online • Voice: ${currentVoiceId.value}" else "⚠ API Key Configuration Needed",
                                color = if (isKeyConfigured) JarvisCyanDim else JarvisGoldDim,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                actions = {
                    // Voice quick button
                    IconButton(
                        onClick = onNavigateToVoice,
                        modifier = Modifier
                            .background(JarvisCyan.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .border(1.dp, JarvisCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = "Change Voice", tint = JarvisCyanBright)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = { showMenu = !showMenu },
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Color.White)
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier
                            .background(JarvisObsidianCard)
                            .border(1.dp, JarvisCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("🎙️ Voice & Persona Matrix (वॉयस बदलें)", color = Color.White)
                                }
                            },
                            onClick = {
                                showMenu = false
                                onNavigateToVoice()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Chat, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("💻 Tactical Logs & Console", color = Color.White)
                                }
                            },
                            onClick = {
                                showMenu = false
                                onNavigateToChat()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Key, contentDescription = null, tint = JarvisGold, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("🔑 Gemini API Key Setup", color = Color.White)
                                }
                            },
                            onClick = {
                                showMenu = false
                                showApiKeyDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = JarvisGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("⚡ Accessibility Auto-Automation", color = Color.White)
                                }
                            },
                            onClick = {
                                showMenu = false
                                val intent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            JarvisObsidian,
                            Color(0xFF07101E),
                            JarvisObsidian
                        )
                    )
                )
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Top Tactical Status Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(JarvisDeepBlue.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .border(1.dp, JarvisCyan.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SYS: ACTIVE",
                            color = JarvisCyanBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "FREQ: 16.0 kHz PCM",
                            color = JarvisCyanDim,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    
                    Row(
                        modifier = Modifier
                            .clickable { onNavigateToVoice() }
                            .background(JarvisCyan.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("VOICE: ${currentVoiceId.value.uppercase()}", color = JarvisGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = JarvisGold, modifier = Modifier.size(12.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // The Central J.A.R.V.I.S. Arc Reactor
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!serviceStarted) {
                                startServiceWithPermissions()
                            } else if (jarvisState == ZoyaState.IDLE) {
                                val service = ZoyaForegroundService.activeService
                                if (service != null) service.reconnectSession() else startServiceWithPermissions()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    JarvisArcReactor(state = jarvisState)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // State Indicator Pill
                Box(
                    modifier = Modifier
                        .background(
                            when (jarvisState) {
                                ZoyaState.SPEAKING -> JarvisGreen.copy(alpha = 0.2f)
                                ZoyaState.LISTENING -> JarvisCyan.copy(alpha = 0.2f)
                                ZoyaState.THINKING -> JarvisGold.copy(alpha = 0.2f)
                                else -> Color.White.copy(alpha = 0.08f)
                            },
                            RoundedCornerShape(20.dp)
                        )
                        .border(
                            1.dp,
                            when (jarvisState) {
                                ZoyaState.SPEAKING -> JarvisGreen
                                ZoyaState.LISTENING -> JarvisCyanBright
                                ZoyaState.THINKING -> JarvisGold
                                else -> Color.White.copy(alpha = 0.2f)
                            },
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = when (jarvisState) {
                            ZoyaState.LISTENING -> "🎤 J.A.R.V.I.S. IS LISTENING • SPEAK NOW"
                            ZoyaState.THINKING -> "⚡ PROCESSING QUANTUM ALGORITHMS..."
                            ZoyaState.SPEAKING -> "🔊 J.A.R.V.I.S. TRANSMITTING AUDIO..."
                            else -> if (serviceStarted) "● CORE IDLE • READY FOR COMMANDS" else "○ J.A.R.V.I.S. CORE OFFLINE • TAP TO ENGAGE"
                        },
                        color = when (jarvisState) {
                            ZoyaState.SPEAKING -> JarvisGreen
                            ZoyaState.LISTENING -> JarvisCyanBright
                            ZoyaState.THINKING -> JarvisGold
                            else -> JarvisTextGlow
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Power Action Buttons
                if (!serviceStarted) {
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_jarvis_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisCyan.copy(alpha = 0.25f),
                            contentColor = JarvisCyanBright
                        ),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, JarvisCyanBright),
                        onClick = { startServiceWithPermissions() }
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = JarvisCyanBright)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "INITIALIZE J.A.R.V.I.S. (जार्विस शुरू करें)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            letterSpacing = 1.sp
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisCyan.copy(alpha = 0.2f),
                                contentColor = JarvisCyanBright
                            ),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, JarvisCyan),
                            onClick = {
                                val service = ZoyaForegroundService.activeService
                                if (service != null) service.reconnectSession() else startServiceWithPermissions()
                            }
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = JarvisCyanBright, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reconnect Core", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisRed.copy(alpha = 0.2f),
                                contentColor = Color(0xFFFF8A80)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, JarvisRed.copy(alpha = 0.6f)),
                            onClick = {
                                val intent = Intent(context, ZoyaForegroundService::class.java)
                                context.stopService(intent)
                                serviceStarted = false
                            }
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, tint = Color(0xFFFF8A80), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Power Down", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Voice Changer Shortcut Banner
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToVoice() },
                    colors = CardDefaults.cardColors(containerColor = JarvisDeepBlue.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(JarvisCyan.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = JarvisCyanBright)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    "JARVIS Voice Matrix (वॉयस चेंज)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    "Active: ${JARVIS_VOICE_LIST.find { it.id == currentVoiceId.value }?.name ?: currentVoiceId.value}",
                                    color = JarvisGold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Button(
                            onClick = onNavigateToVoice,
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan.copy(alpha = 0.25f)),
                            border = BorderStroke(1.dp, JarvisCyan),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Change", color = JarvisCyanBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tactical Command Direct Prompt
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = JarvisObsidianCard),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "TACTICAL COMMAND PROTOCOL",
                            color = JarvisCyanDim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Quick Chips
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "🔦 Flashlight" to "Turn on torch",
                                "🔋 Power Matrix" to "What is my battery level?",
                                "⏰ 7 AM Alarm" to "Set alarm for 7:00 AM",
                                "⏱️ 10m Timer" to "Set a timer for 10 minutes",
                                "▶ AC/DC Music" to "Play AC DC on YouTube",
                                "⚡ Who Made You?" to "Tumhe kisne banaya hai?"
                            ).forEach { (label, command) ->
                                Box(
                                    modifier = Modifier
                                        .background(JarvisDeepBlue, RoundedCornerShape(8.dp))
                                        .border(1.dp, JarvisCyan.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (!serviceStarted) {
                                                startServiceWithPermissions()
                                            }
                                            ZoyaForegroundService.activeService?.sendTextMessage(command)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(label, color = JarvisTextGlow, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = promptText,
                                onValueChange = { promptText = it },
                                placeholder = { Text("Enter tactical command...", fontSize = 12.sp, color = Color.Gray) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = JarvisDeepBlue,
                                    unfocusedContainerColor = JarvisDeepBlue,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedIndicatorColor = JarvisCyan,
                                    unfocusedIndicatorColor = Color.White.copy(alpha = 0.2f)
                                ),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (promptText.isNotBlank()) {
                                        if (!serviceStarted) startServiceWithPermissions()
                                        ZoyaForegroundService.activeService?.sendTextMessage(promptText.trim())
                                        promptText = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                            ) {
                                Icon(Icons.Filled.Send, contentDescription = "Send", tint = Color.Black)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // In-App Mobile Automation HUD (Accessibility & Display Over Apps Engine)
                val isAccessibilityActive = ZoyaAccessibilityService.isServiceActive()
                val isOverlayAllowed = Settings.canDrawOverlays(context)
                val isFullyArmed = isAccessibilityActive && isOverlayAllowed

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = JarvisObsidianCard),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, if (isFullyArmed) JarvisCyan.copy(alpha = 0.5f) else JarvisGold.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.TouchApp,
                                    contentDescription = null,
                                    tint = if (isFullyArmed) JarvisCyanBright else JarvisGold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "In-App Full Control & Automation",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        if (isFullyArmed) "सभी परमिशन्स सक्रिय (Full In-App Control Enabled)"
                                        else "Enable Accessibility & Display Over Apps",
                                        color = if (isFullyArmed) JarvisGreen else JarvisGold,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            if (isFullyArmed) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Active", tint = JarvisGreen, modifier = Modifier.size(22.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Permission Badges & Triggers
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // 1. Accessibility Service
                            Button(
                                onClick = {
                                    if (!isAccessibilityActive) {
                                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAccessibilityActive) JarvisGreen.copy(alpha = 0.15f) else JarvisGold.copy(alpha = 0.18f)
                                ),
                                border = BorderStroke(1.dp, if (isAccessibilityActive) JarvisGreen.copy(alpha = 0.6f) else JarvisGold),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (isAccessibilityActive) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = if (isAccessibilityActive) JarvisGreen else JarvisGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (isAccessibilityActive) "1. Accessibility ✓" else "1. Accessibility (चालू करें)",
                                        color = if (isAccessibilityActive) JarvisGreen else JarvisGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 2. Display Over Other Apps (Overlay)
                            Button(
                                onClick = {
                                    if (!isOverlayAllowed) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            android.net.Uri.parse("package:${context.packageName}")
                                        ).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isOverlayAllowed) JarvisGreen.copy(alpha = 0.15f) else JarvisGold.copy(alpha = 0.18f)
                                ),
                                border = BorderStroke(1.dp, if (isOverlayAllowed) JarvisGreen.copy(alpha = 0.6f) else JarvisGold),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (isOverlayAllowed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = if (isOverlayAllowed) JarvisGreen else JarvisGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (isOverlayAllowed) "2. Display Over Apps ✓" else "2. Display Over Apps",
                                        color = if (isOverlayAllowed) JarvisGreen else JarvisGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // In-App Action Quick Test Chips
                        Text(
                            "IN-APP ACTIONS (एप्स के अंदर कंट्रोल):",
                            color = JarvisCyanDim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "▶ Auto-Play YouTube" to "YouTube par koi gaana chalao aur automatically play karo",
                                "💬 WhatsApp Message" to "WhatsApp par message type karke auto send karo",
                                "📜 Scroll Down" to "Niche scroll karo",
                                "🔍 Read Screen" to "Screen par kya likha hai padh kar batao",
                                "⬅ Back Navigation" to "Back jao",
                                "🏠 Home Screen" to "Home screen par jao"
                            ).forEach { (label, command) ->
                                Box(
                                    modifier = Modifier
                                        .background(JarvisDeepBlue, RoundedCornerShape(8.dp))
                                        .border(1.dp, JarvisCyan.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (!serviceStarted) {
                                                startServiceWithPermissions()
                                            }
                                            ZoyaForegroundService.activeService?.sendTextMessage(command)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                  ) {
                                    Text(label, color = JarvisTextGlow, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = JarvisObsidianCard),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = JarvisGold, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Smart Unlock Tactical Briefing",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        "फोन अनलॉक करते ही जार्विस वॉयस ब्रीफिंग देगा",
                                        color = JarvisCyanDim,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Switch(
                                checked = isSmartUnlockEnabled,
                                onCheckedChange = {
                                    isSmartUnlockEnabled = it
                                    prefs.edit().putBoolean("smart_unlock_briefing", it).apply()
                                    oldPrefs.edit().putBoolean("smart_unlock_briefing", it).apply()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = JarvisCyanBright,
                                    checkedTrackColor = JarvisCyan.copy(alpha = 0.3f),
                                    uncheckedThumbColor = Color.Gray,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.1f)
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (!serviceStarted) {
                                    val intent = Intent(context, ZoyaForegroundService::class.java)
                                    ContextCompat.startForegroundService(context, intent)
                                    serviceStarted = true
                                    android.widget.Toast.makeText(context, "J.A.R.V.I.S. Core Online... Briefing Initializing", android.widget.Toast.LENGTH_SHORT).show()
                                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                        delay(1200)
                                        ZoyaForegroundService.activeService?.triggerExecutiveBriefing(forced = true)
                                    }
                                } else {
                                    ZoyaForegroundService.activeService?.triggerExecutiveBriefing(forced = true)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisCyan.copy(alpha = 0.15f),
                                contentColor = JarvisCyanBright
                            ),
                            border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = JarvisCyanBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("🔊 Test Executive Briefing (ब्रीफिंग टेस्ट)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showApiKeyDialog) {
        var tempKey by remember { mutableStateOf(apiKey) }
        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            containerColor = JarvisObsidianCard,
            title = {
                Text("Gemini API Key Configuration", color = JarvisCyanBright, fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        "Paste your Google Gemini API key to power J.A.R.V.I.S. Live voice interactions:",
                        color = JarvisTextGlow,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = tempKey,
                        onValueChange = { tempKey = it },
                        placeholder = { Text("AIzaSy...") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = JarvisDeepBlue,
                            unfocusedContainerColor = JarvisDeepBlue,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        trailingIcon = {
                            if (tempKey.isNotEmpty()) {
                                IconButton(onClick = { tempKey = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = Color.Gray)
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "🔗 Free Gemini API Key generate karein (Google AI Studio)",
                        color = JarvisCyanBright,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                            context.startActivity(intent)
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = tempKey.trim()
                        prefs.edit().putString("api_key", cleaned).apply()
                        oldPrefs.edit().putString("api_key", cleaned).apply()
                        apiKey = cleaned
                        showApiKeyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                ) {
                    Text("Save & Apply", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun JarvisVoiceChangerScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE) }
    val oldPrefs = remember { context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE) }

    var selectedVoice by remember {
        mutableStateOf(prefs.getString("selected_voice", oldPrefs.getString("selected_voice", "Puck")) ?: "Puck")
    }
    var voicePitch by remember {
        mutableFloatStateOf(prefs.getFloat("voice_pitch", oldPrefs.getFloat("voice_pitch", 1.0f)))
    }
    var voiceSpeed by remember {
        mutableFloatStateOf(prefs.getFloat("voice_speed", oldPrefs.getFloat("voice_speed", 1.0f)))
    }
    var userSalutation by remember {
        mutableStateOf(prefs.getString("user_salutation", "Sir") ?: "Sir")
    }
    var languageMode by remember {
        mutableStateOf(prefs.getString("language_mode", "shuddh_hindi") ?: "shuddh_hindi")
    }

    fun saveAndApplyVoice(voice: String, pitch: Float, speed: Float, salutation: String, lang: String = languageMode) {
        prefs.edit()
            .putString("selected_voice", voice)
            .putFloat("voice_pitch", pitch)
            .putFloat("voice_speed", speed)
            .putString("user_salutation", salutation)
            .putString("language_mode", lang)
            .apply()

        oldPrefs.edit()
            .putString("selected_voice", voice)
            .putFloat("voice_pitch", pitch)
            .putFloat("voice_speed", speed)
            .putString("user_salutation", salutation)
            .putString("language_mode", lang)
            .apply()

        ZoyaForegroundService.activeService?.applyVoiceSettings(pitch, speed)
    }

    fun testSpokenSample(voice: String, pitch: Float, speed: Float, salutation: String, lang: String = languageMode) {
        val testText = if (lang == "shuddh_hindi") {
            "नमस्ते $salutation! जार्विस की सभी प्रणालियाँ पूर्णतः सक्रिय हैं। मैं आपकी सेवा में तत्पर हूँ।"
        } else if (lang == "hinglish") {
            "Hello $salutation! JARVIS online hai, sabhi systems active hain. Bataiye kya karna hai."
        } else {
            when (voice) {
                "Puck" -> "At your service, $salutation. J.A.R.V.I.S. core is fully online. All protocols operational."
                "Charon" -> "Command acknowledged, $salutation. Sub-zero tactical matrix armed and listening."
                "Kore" -> "Quantum analytics initialized, $salutation. Ready to assist with maximum precision."
                "Fenrir" -> "Titan defense protocol active, $salutation. Heavy systems nominal."
                "Aoede" -> "F.R.I.D.A.Y. online, $salutation. All audio frequencies calibrated and ready."
                else -> "At your service, $salutation. J.A.R.V.I.S. online."
            }
        }

        val service = ZoyaForegroundService.activeService
        if (service != null) {
            service.applyVoiceSettings(pitch, speed)
            service.speakViaTts(testText)
        } else {
            // Start service and speak
            val intent = Intent(context, ZoyaForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                delay(800)
                ZoyaForegroundService.activeService?.applyVoiceSettings(pitch, speed)
                ZoyaForegroundService.activeService?.speakViaTts(testText)
            }
        }
    }

    Scaffold(
        containerColor = JarvisObsidian,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onNavigateBack,
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisDeepBlue),
                    border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("← Back", color = JarvisCyanBright)
                }

                Text(
                    text = "VOICE MATRIX",
                    color = JarvisCyanBright,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 2.sp
                )

                Button(
                    onClick = {
                        saveAndApplyVoice(selectedVoice, voicePitch, voiceSpeed, userSalutation)
                        // Reconnect active session if open so new voice takes effect in Gemini Live
                        ZoyaForegroundService.activeService?.reconnectSession()
                        android.widget.Toast.makeText(context, "Voice Matrix Updated to $selectedVoice!", android.widget.Toast.LENGTH_SHORT).show()
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Header banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = JarvisDeepBlue.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = JarvisCyanBright, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            "AI Persona & Voice Selector (वॉयस चुनें)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            "Choose your preferred J.A.R.V.I.S. voice model & acoustic tuning",
                            color = JarvisCyanDim,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "AVAILABLE AI VOICES",
                color = JarvisGold,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            JARVIS_VOICE_LIST.forEach { voice ->
                val isSelected = selectedVoice == voice.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable {
                            selectedVoice = voice.id
                            voicePitch = voice.defaultPitch
                            voiceSpeed = voice.defaultSpeed
                            saveAndApplyVoice(voice.id, voice.defaultPitch, voice.defaultSpeed, userSalutation)
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) JarvisDeepBlue else JarvisObsidianCard
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) JarvisCyanBright else Color.White.copy(alpha = 0.1f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    voice.name,
                                    color = if (isSelected) JarvisCyanBright else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    voice.style,
                                    color = JarvisGold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .background(JarvisGold.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                voice.description,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }

                        Button(
                            onClick = {
                                selectedVoice = voice.id
                                saveAndApplyVoice(voice.id, voicePitch, voiceSpeed, userSalutation)
                                testSpokenSample(voice.id, voicePitch, voiceSpeed, userSalutation)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) JarvisCyan else JarvisCyan.copy(alpha = 0.15f),
                                contentColor = if (isSelected) Color.Black else JarvisCyanBright
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Test", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Language & Hindi Mode Selector Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = JarvisObsidianCard),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "LANGUAGE & HINDI DIALECT (भाषा और शैली)",
                            color = JarvisCyanBright,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            when (languageMode) {
                                "shuddh_hindi" -> "शुद्ध हिंदी"
                                "hinglish" -> "Hinglish"
                                else -> "English"
                            },
                            color = JarvisGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    listOf(
                        Triple("shuddh_hindi", "शुद्ध हिंदी (Pure & Fluent Hindi)", "स्पष्ट, धाराप्रवाह, मधुर और शुद्ध हिंदी (Zero Stutter, Instant Response)"),
                        Triple("hinglish", "हिंग्लिश (Hinglish / Hybrid)", "Natural conversational mix of Hindi & English tech terminology"),
                        Triple("english", "English (Stark AI Edition)", "Crisp, sophisticated British tech AI assistant dialect")
                    ).forEach { (modeKey, title, subtitle) ->
                        val isLangSelected = languageMode == modeKey
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    languageMode = modeKey
                                    saveAndApplyVoice(selectedVoice, voicePitch, voiceSpeed, userSalutation, modeKey)
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isLangSelected) JarvisDeepBlue else JarvisObsidianCard
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                if (isLangSelected) 1.5.dp else 1.dp,
                                if (isLangSelected) JarvisCyanBright else Color.White.copy(alpha = 0.08f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLangSelected) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = JarvisCyanBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .border(1.5.dp, Color.Gray.copy(alpha = 0.6f), CircleShape)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        title,
                                        color = if (isLangSelected) JarvisCyanBright else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        subtitle,
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User Title / Salutation Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = JarvisObsidianCard),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "AI SALUTATION / TITLE (जार्विस आपको क्या बुलाए)",
                        color = JarvisCyanDim,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Sir", "Boss", "Mr. Stark", "Madam", "Commander").forEach { title ->
                            val isTitleSelected = userSalutation == title
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (isTitleSelected) JarvisCyan.copy(alpha = 0.25f) else JarvisDeepBlue,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isTitleSelected) JarvisCyanBright else Color.White.copy(alpha = 0.15f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        userSalutation = title
                                        saveAndApplyVoice(selectedVoice, voicePitch, voiceSpeed, title, languageMode)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    title,
                                    color = if (isTitleSelected) JarvisCyanBright else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Voice Pitch & Speed Fine-Tuning
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = JarvisObsidianCard),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "ACOUSTIC FREQUENCY FINE-TUNING",
                        color = JarvisCyanDim,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Pitch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Voice Pitch: ${String.format("%.2f", voicePitch)}x", color = Color.White, fontSize = 12.sp)
                        Text(if (voicePitch < 1.0f) "Deep" else if (voicePitch > 1.0f) "Crisp" else "Standard", color = JarvisGold, fontSize = 11.sp)
                    }
                    Slider(
                        value = voicePitch,
                        onValueChange = {
                            voicePitch = it
                            saveAndApplyVoice(selectedVoice, it, voiceSpeed, userSalutation)
                        },
                        valueRange = 0.75f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = JarvisCyanBright,
                            activeTrackColor = JarvisCyan,
                            inactiveTrackColor = JarvisDeepBlue
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Speed
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Speech Cadence: ${String.format("%.2f", voiceSpeed)}x", color = Color.White, fontSize = 12.sp)
                        Text(if (voiceSpeed < 1.0f) "Deliberate" else if (voiceSpeed > 1.0f) "Rapid" else "Standard", color = JarvisGold, fontSize = 11.sp)
                    }
                    Slider(
                        value = voiceSpeed,
                        onValueChange = {
                            voiceSpeed = it
                            saveAndApplyVoice(selectedVoice, voicePitch, it, userSalutation)
                        },
                        valueRange = 0.8f..1.3f,
                        colors = SliderDefaults.colors(
                            thumbColor = JarvisCyanBright,
                            activeTrackColor = JarvisCyan,
                            inactiveTrackColor = JarvisDeepBlue
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            testSpokenSample(selectedVoice, voicePitch, voiceSpeed, userSalutation)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan.copy(alpha = 0.2f)),
                        border = BorderStroke(1.dp, JarvisCyan)
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = JarvisCyanBright)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sample Live Voice Tuning", color = JarvisCyanBright, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

@Composable
fun JarvisArcReactor(state: ZoyaState) {
    val corePulse = remember { Animatable(1f) }
    val outerRingAngle = remember { Animatable(0f) }
    val innerRingAngle = remember { Animatable(0f) }
    val segmentedArcAngle = remember { Animatable(0f) }
    val fluxAlpha = remember { Animatable(0.5f) }

    LaunchedEffect(state) {
        when (state) {
            ZoyaState.IDLE -> {
                corePulse.animateTo(1f, tween(1000))
                fluxAlpha.animateTo(
                    0.5f,
                    infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse)
                )
            }
            ZoyaState.LISTENING -> {
                corePulse.animateTo(1.15f, tween(500))
                fluxAlpha.animateTo(
                    0.9f,
                    infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse)
                )
            }
            ZoyaState.THINKING -> {
                corePulse.animateTo(1.08f, tween(400))
                fluxAlpha.animateTo(
                    0.75f,
                    infiniteRepeatable(tween(400, easing = FastOutSlowInEasing), RepeatMode.Reverse)
                )
            }
            ZoyaState.SPEAKING -> {
                corePulse.animateTo(1.22f, tween(250))
                fluxAlpha.animateTo(
                    1.0f,
                    infiniteRepeatable(tween(300, easing = FastOutSlowInEasing), RepeatMode.Reverse)
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        launch {
            outerRingAngle.animateTo(
                360f,
                infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart)
            )
        }
        launch {
            innerRingAngle.animateTo(
                -360f,
                infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart)
            )
        }
        launch {
            segmentedArcAngle.animateTo(
                360f,
                infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart)
            )
        }
    }

    val speedMult = when (state) {
        ZoyaState.SPEAKING -> 2.2f
        ZoyaState.THINKING -> 1.8f
        ZoyaState.LISTENING -> 1.4f
        else -> 1.0f
    }

    Box(
        modifier = Modifier.size(300.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerOffset = center
            val baseRadius = size.minDimension / 2.6f
            val currentRadius = baseRadius * corePulse.value

            val primaryColor = when (state) {
                ZoyaState.SPEAKING -> JarvisGreen
                ZoyaState.LISTENING -> JarvisCyanBright
                ZoyaState.THINKING -> JarvisGold
                else -> JarvisCyan
            }

            val secondaryColor = when (state) {
                ZoyaState.SPEAKING -> Color(0xFF00B0FF)
                ZoyaState.LISTENING -> JarvisElectricBlue
                ZoyaState.THINKING -> Color(0xFFFF9100)
                else -> JarvisCyanDim
            }

            // 1. Ambient Background Radiation Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = fluxAlpha.value * 0.45f),
                        secondaryColor.copy(alpha = fluxAlpha.value * 0.15f),
                        Color.Transparent
                    ),
                    center = centerOffset,
                    radius = currentRadius * 1.8f
                ),
                radius = currentRadius * 1.8f
            )

            // 2. Outer Technical HUD Ring with Degrees & Tick Marks
            rotate(outerRingAngle.value * speedMult, centerOffset) {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.35f),
                    radius = currentRadius * 1.35f,
                    style = Stroke(width = 1.5f)
                )

                // 24 Tactical ticks along circumference
                val tickRadius = currentRadius * 1.35f
                for (i in 0 until 24) {
                    val angleRad = Math.toRadians((i * 15).toDouble())
                    val isMajor = i % 6 == 0
                    val tickLen = if (isMajor) 12f else 6f
                    val startX = (centerOffset.x + (tickRadius - tickLen) * cos(angleRad)).toFloat()
                    val startY = (centerOffset.y + (tickRadius - tickLen) * sin(angleRad)).toFloat()
                    val endX = (centerOffset.x + tickRadius * cos(angleRad)).toFloat()
                    val endY = (centerOffset.y + tickRadius * sin(angleRad)).toFloat()

                    drawLine(
                        color = if (isMajor) JarvisGold else primaryColor.copy(alpha = 0.6f),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = if (isMajor) 2.5f else 1.2f
                    )
                }
            }

            // 3. Middle Counter-Rotating Segmented Arcs
            rotate(innerRingAngle.value * speedMult, centerOffset) {
                val arcRadius = currentRadius * 1.18f
                for (i in 0 until 4) {
                    val startAngle = i * 90f + 10f
                    drawArc(
                        color = primaryColor.copy(alpha = 0.8f),
                        startAngle = startAngle,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(centerOffset.x - arcRadius, centerOffset.y - arcRadius),
                        size = Size(arcRadius * 2, arcRadius * 2),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Stark 10-Node Power Generator Coils
            rotate(segmentedArcAngle.value * speedMult, centerOffset) {
                val coilRadius = currentRadius * 0.95f
                for (i in 0 until 10) {
                    val angleRad = Math.toRadians((i * 36).toDouble())
                    val nodeX = (centerOffset.x + coilRadius * cos(angleRad)).toFloat()
                    val nodeY = (centerOffset.y + coilRadius * sin(angleRad)).toFloat()

                    // Copper / Gold Node
                    drawCircle(
                        color = JarvisGold,
                        center = Offset(nodeX, nodeY),
                        radius = 4.5f
                    )

                    // Node Energy Beam to Core
                    drawLine(
                        color = primaryColor.copy(alpha = 0.4f),
                        start = Offset(nodeX, nodeY),
                        end = centerOffset,
                        strokeWidth = 1.2f
                    )
                }
            }

            // 5. Heavy Armored Inner Ring
            drawCircle(
                color = JarvisDeepBlue,
                radius = currentRadius * 0.78f
            )
            drawCircle(
                color = primaryColor,
                radius = currentRadius * 0.78f,
                style = Stroke(width = 3.5f)
            )

            // 6. Central Arc Reactor Quantum Core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        primaryColor,
                        secondaryColor,
                        JarvisDeepBlue
                    ),
                    center = centerOffset,
                    radius = currentRadius * 0.65f
                ),
                radius = currentRadius * 0.65f
            )

            // 7. Center Triangle Matrix
            val triSize = currentRadius * 0.35f
            val triPath = Path().apply {
                moveTo(centerOffset.x, centerOffset.y - triSize)
                lineTo(centerOffset.x + triSize * 0.866f, centerOffset.y + triSize * 0.5f)
                lineTo(centerOffset.x - triSize * 0.866f, centerOffset.y + triSize * 0.5f)
                close()
            }
            drawPath(
                path = triPath,
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 2.5f)
            )

            // 8. Core Center Flare Node
            drawCircle(
                color = Color.White,
                center = centerOffset,
                radius = currentRadius * 0.12f
            )
        }
    }
}

@Composable
fun JarvisConsoleScreen(onNavigateBack: () -> Unit) {
    val liveSessionManager = ZoyaForegroundService.activeService?.liveSessionManager
    val messages = liveSessionManager?.messages?.collectAsState(initial = emptyList())?.value ?: emptyList()
    var inputText by remember { mutableStateOf("") }

    Scaffold(
        containerColor = JarvisObsidian,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onNavigateBack,
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisDeepBlue),
                    border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("← HUD", color = JarvisCyanBright)
                }

                Text(
                    text = "TACTICAL CONSOLE",
                    color = JarvisCyanBright,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    letterSpacing = 1.5.sp
                )

                Button(
                    onClick = { ZoyaForegroundService.activeService?.reconnectSession() },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reconnect", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // State indicator
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = JarvisDeepBlue),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CORE STATUS: ${ZoyaForegroundService.currentState.name}",
                        color = JarvisCyanBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            text = "Tactical logs initialized. Speak to J.A.R.V.I.S. or enter commands below.",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    items(messages) { message ->
                        val isUser = message.startsWith("You:")
                        val isJarvis = message.startsWith("Zoya:") || message.startsWith("JARVIS:")
                        val isBriefing = message.contains("Briefing")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    when {
                                        isUser -> JarvisDeepBlue.copy(alpha = 0.8f)
                                        isBriefing -> JarvisGold.copy(alpha = 0.12f)
                                        isJarvis -> JarvisCyan.copy(alpha = 0.12f)
                                        else -> Color.White.copy(alpha = 0.05f)
                                    },
                                    RoundedCornerShape(10.dp)
                                )
                                .border(
                                    1.dp,
                                    when {
                                        isUser -> JarvisCyanDim.copy(alpha = 0.5f)
                                        isBriefing -> JarvisGold.copy(alpha = 0.4f)
                                        isJarvis -> JarvisCyan.copy(alpha = 0.3f)
                                        else -> Color.White.copy(alpha = 0.1f)
                                    },
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp)
                        ) {
                            Text(
                                text = message,
                                color = when {
                                    isUser -> JarvisCyanBright
                                    isBriefing -> JarvisGold
                                    isJarvis -> JarvisGreen
                                    else -> Color.White.copy(alpha = 0.85f)
                                },
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Enter prompt...", fontSize = 13.sp, color = Color.Gray) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = JarvisDeepBlue,
                        unfocusedContainerColor = JarvisDeepBlue,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            ZoyaForegroundService.activeService?.sendTextMessage(inputText.trim())
                            inputText = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                ) {
                    Icon(Icons.Filled.Send, contentDescription = "Send", tint = Color.Black)
                }
            }
        }
    }
}
