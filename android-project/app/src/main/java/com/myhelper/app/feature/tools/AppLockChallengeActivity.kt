package com.myhelper.app.feature.tools

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.myhelper.app.R
import com.myhelper.app.ui.theme.MyHelperTheme

class AppLockChallengeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val targetPkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()

        val pm = packageManager
        val appLabel = runCatching {
            val ai = pm.getApplicationInfo(targetPkg, 0)
            pm.getApplicationLabel(ai).toString()
        }.getOrDefault(targetPkg.ifBlank { "Locked App" })
        val appIconBmp = runCatching {
            pm.getApplicationIcon(targetPkg).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()

        val pinHash = AppLockPrefs.getPinHash(this)
        val allowBio = AppLockPrefs.useBiometric(this) &&
            BiometricManager.from(this).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            ) == BiometricManager.BIOMETRIC_SUCCESS

        fun onUnlockSuccess() {
            AppLockPrefs.markTemporarilyUnlocked(targetPkg)
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }

        fun goHomeScreen() {
            val home = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(home)
            finish()
        }

        fun triggerBiometric() {
            if (!allowBio) return
            val prompt = BiometricPrompt(
                this,
                ContextCompat.getMainExecutor(this),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onUnlockSuccess()
                    }
                }
            )
            val isBn = resources.configuration.locales[0]?.language == "bn"
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(appLabel)
                .setSubtitle(if (isBn) "অ্যাপটি খুলতে ফিঙ্গারপ্রিন্ট দিন" else "Verify fingerprint to open $appLabel")
                .setNegativeButtonText(if (isBn) "PIN ব্যবহার করুন" else "Use PIN")
                .build()
            runCatching { prompt.authenticate(info) }
        }

        setContent {
            MyHelperTheme(themeMode = "dark") {
                BackHandler { goHomeScreen() }
                AppLockChallengeContent(
                    appLabel = appLabel,
                    appIcon = appIconBmp,
                    allowBio = allowBio,
                    pinHash = pinHash,
                    onBioClick = { triggerBiometric() },
                    onUnlocked = { onUnlockSuccess() },
                    onCancelToHome = { goHomeScreen() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_pkg"
    }
}

@Composable
private fun AppLockChallengeContent(
    appLabel: String,
    appIcon: androidx.compose.ui.graphics.ImageBitmap?,
    allowBio: Boolean,
    pinHash: String,
    onBioClick: () -> Unit,
    onUnlocked: () -> Unit,
    onCancelToHome: () -> Unit
) {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    var enteredPin by remember { mutableStateOf("") }
    var wrongShake by remember { mutableStateOf(false) }

    LaunchedEffect(allowBio) {
        if (allowBio) onBioClick()
    }

    fun verifyAndUnlock(candidate: String) {
        if (pinHash.isNotBlank() && AppLockPrefs.hashPin(candidate) == pinHash) {
            onUnlocked()
        } else {
            wrongShake = true
            enteredPin = ""
            Toast.makeText(context, if (isBn) "ভুল PIN" else "Incorrect PIN", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 24.dp)) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = appLabel,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                )
            } else {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(appLabel, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
            Text(
                text = if (isBn) "এই অ্যাপটি My Helper দ্বারা লক করা আছে" else "Protected by My Helper App Lock",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val dots = maxOf(4, enteredPin.length)
                repeat(dots) { idx ->
                    val filled = idx < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    wrongShake -> Color(0xFFEF4444)
                                    filled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                }
            }
        }

        // Numeric keypad
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { digit ->
                        KeypadCircle(label = digit) {
                            wrongShake = false
                            if (enteredPin.length < 8) {
                                val next = enteredPin + digit
                                enteredPin = next
                                if (pinHash.isNotBlank() && AppLockPrefs.hashPin(next) == pinHash) {
                                    onUnlocked()
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable {
                            wrongShake = false
                            if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurface)
                }
                KeypadCircle(label = "0") {
                    wrongShake = false
                    if (enteredPin.length < 8) {
                        val next = enteredPin + "0"
                        enteredPin = next
                        if (pinHash.isNotBlank() && AppLockPrefs.hashPin(next) == pinHash) {
                            onUnlocked()
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { verifyAndUnlock(enteredPin) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Unlock", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (allowBio) {
                OutlinedButton(onClick = onBioClick) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "ফিঙ্গারপ্রিন্ট" else "Fingerprint")
                }
                Spacer(Modifier.width(12.dp))
            }
            OutlinedButton(onClick = onCancelToHome) {
                Text(if (isBn) "হোমে ফিরুন" else "Cancel")
            }
        }
    }
}

@Composable
private fun KeypadCircle(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
