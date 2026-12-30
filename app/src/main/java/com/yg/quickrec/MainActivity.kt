package com.yg.quickrec

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.yg.quickrec.ui.Accent
import com.yg.quickrec.ui.GlassBackground
import com.yg.quickrec.ui.GlassCard
import com.yg.quickrec.ui.HomeScreen
import com.yg.quickrec.ui.QuickRecTheme
import com.yg.quickrec.ui.RecordingsScreen
import com.yg.quickrec.ui.SettingsScreen

class MainActivity : FragmentActivity() {
    private var pausedAt = 0L
    private var firstResume = true
    private val locked = mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locked.value = SettingsStore(this).snapshot().appLock
        setContent {
            QuickRecTheme {
                val store = remember { SettingsStore(this) }
                val settings by store.settings.collectAsState()
                LaunchedEffect(settings.appLock) {
                    if (!settings.appLock) locked.value = false
                }
                if (settings.appLock && locked.value) {
                    LockScreen(onUnlock = { authenticate() })
                } else {
                    AppRoot(store, settings)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val lockOn = SettingsStore(this).snapshot().appLock
        if (lockOn) {
            if (firstResume || SystemClock.elapsedRealtime() - pausedAt > 30_000L) {
                locked.value = true
                window.decorView.postDelayed({
                    if (locked.value && SettingsStore(this).snapshot().appLock) authenticate()
                }, 450L)
            }
        } else {
            locked.value = false
        }
        firstResume = false
    }

    override fun onPause() {
        super.onPause()
        pausedAt = SystemClock.elapsedRealtime()
    }

    private fun authenticate() {
        try {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val can = getSystemService(BiometricManager::class.java).canAuthenticate(authenticators)
            Log.d("QuickRec", "platform biometric canAuthenticate=$can")
            if (can != BiometricManager.BIOMETRIC_SUCCESS) {
                locked.value = false
                return
            }
            val signal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(this)
                .setTitle(getString(R.string.lock_prompt_title))
                .setSubtitle(getString(R.string.lock_prompt_sub, getString(R.string.app_name)))
                .setAllowedAuthenticators(authenticators)
                .build()
            prompt.authenticate(signal, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    locked.value = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    Log.d("QuickRec", "platform biometric error $errorCode $errString")
                }

                override fun onAuthenticationFailed() {
                    Log.d("QuickRec", "platform biometric failed (retry allowed)")
                }
            })
        } catch (e: Exception) {
            Log.d("QuickRec", "biometric exception ${e.message}")
        }
    }
}

@Composable
private fun AppRoot(store: SettingsStore, settings: AppSettings) {
    val ctx = LocalContext.current
    val status by RecorderState.status.collectAsState()
    val elapsed by RecorderState.elapsedSeconds.collectAsState()
    val message by RecorderState.message.collectAsState()
    val segmentFallback by RecorderState.segmentFallback.collectAsState()
    var screen by remember { mutableStateOf("home") }
    var pendingStart by remember { mutableStateOf(false) }
    var showSegmentTip by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val cur = store.snapshot()
        val camOk = result[Manifest.permission.CAMERA] == true
        val micOk = !cur.recordAudio || result[Manifest.permission.RECORD_AUDIO] == true
        if (pendingStart && camOk && micOk) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, QuickRecService::class.java).setAction(QuickRecService.ACTION_START))
        } else if (pendingStart) {
            RecorderState.message.value = if (cur.recordAudio) ctx.getString(R.string.perm_need_mic) else ctx.getString(R.string.perm_need)
        }
        pendingStart = false
    }
    LaunchedEffect(Unit) {
        val prefs = ctx.applicationContext.getSharedPreferences("quickrec", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("permAsked", false)) {
            prefs.edit().putBoolean("permAsked", true).apply()
            val cur = store.snapshot()
            val need = mutableListOf<String>()
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA)
            if (cur.recordAudio && ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO)
            if (need.isNotEmpty()) {
                pendingStart = false
                permissionLauncher.launch(need.toTypedArray())
            }
        }
    }
    LaunchedEffect(Unit) {
        val prefs = ctx.applicationContext.getSharedPreferences("quickrec", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("segmentTipShown", false)) showSegmentTip = true
    }
    LaunchedEffect(message) {
        val m = message
        if (m != null) {
            Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()
            RecorderState.message.value = null
        }
    }
    fun start() {
        val need = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA)
        if (settings.recordAudio && ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO)
        if (need.isEmpty()) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, QuickRecService::class.java).setAction(QuickRecService.ACTION_START))
        } else {
            pendingStart = true
            permissionLauncher.launch(need.toTypedArray())
        }
    }
    fun stop() {
        try {
            ctx.startService(Intent(ctx, QuickRecService::class.java).setAction(QuickRecService.ACTION_STOP))
        } catch (_: Exception) {
        }
    }
    BackHandler(enabled = screen != "home") { screen = "home" }
    if (showSegmentTip) {
        val prefs = ctx.applicationContext.getSharedPreferences("quickrec", Context.MODE_PRIVATE)
        AlertDialog(
            onDismissRequest = {
                prefs.edit().putBoolean("segmentTipShown", true).apply()
                showSegmentTip = false
            },
            title = { Text(stringResource(R.string.segment_tip_title)) },
            text = { Text(stringResource(R.string.segment_tip_body)) },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("segmentTipShown", true).apply()
                    showSegmentTip = false
                }) { Text(stringResource(R.string.segment_tip_ok)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("segmentTipShown", true).apply()
                    showSegmentTip = false
                    screen = "settings"
                }) { Text(stringResource(R.string.segment_tip_settings)) }
            }
        )
    }
    GlassBackground {
        when (screen) {
            "settings" -> SettingsScreen(settings, store) { screen = "home" }
            "recordings" -> RecordingsScreen { screen = "home" }
            else -> HomeScreen(
                settings = settings,
                status = status,
                elapsed = elapsed,
                segmentFallback = segmentFallback,
                onStart = { start() },
                onStop = { stop() },
                onOpenSettings = { screen = "settings" },
                onOpenRecordings = { screen = "recordings" }
            )
        }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val textColor = if (dark) Color.White else Color(0xFF0E1422)
    GlassBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Accent, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.lock_title, stringResource(R.string.app_name)), color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.lock_sub), color = textColor.copy(alpha = 0.65f), fontSize = 13.sp)
                Spacer(Modifier.height(18.dp))
                GlassCard(Modifier.fillMaxWidth(), corner = 18.dp, contentPadding = 14.dp, onClick = onUnlock) {
                    Text(stringResource(R.string.lock_button), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
