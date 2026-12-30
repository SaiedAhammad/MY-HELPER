package com.myhelper.app.feature.tools

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.myhelper.app.R
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import kotlinx.coroutines.launch
import java.security.MessageDigest

private fun hashPin(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(("myhelper_lock:$pin").toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

@Composable
fun AppLockToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()
    val store = remember { SettingsDataStore(context) }
    val settings by store.settingsFlow.collectAsState(initial = UserSettings())

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var testPin by remember { mutableStateOf("") }
    var unlockedTest by remember { mutableStateOf(false) }

    val biometricAvailable = remember {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun triggerBiometric() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            Toast.makeText(context, if (isBn) "ফিঙ্গারপ্রিন্ট এখন উপলব্ধ নয়" else "Biometric unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlockedTest = true
                Toast.makeText(context, if (isBn) "ফিঙ্গারপ্রিন্ট সফলভাবে যাচাই হয়েছে" else "Fingerprint verified", Toast.LENGTH_SHORT).show()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                Toast.makeText(context, errString.toString(), Toast.LENGTH_SHORT).show()
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (isBn) "My Helper অ্যাপ লক" else "My Helper App Lock")
            .setSubtitle(if (isBn) "আনলক করতে ফিঙ্গারপ্রিন্ট দিন" else "Touch sensor to unlock")
            .setNegativeButtonText(if (isBn) "বাতিল" else "Cancel")
            .build()
        prompt.authenticate(info)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাপ লক স্ট্যাটাস" else "App Lock Status",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (settings.appLockEnabled) {
                            if (isBn) "চালু (PIN ও ফিঙ্গারপ্রিন্ট সুরক্ষিত)" else "Enabled (PIN protected)"
                        } else {
                            if (isBn) "বন্ধ আছে" else "Disabled"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    if (settings.appLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (!settings.appLockEnabled) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text(if (isBn) "৪-৮ সংখ্যার PIN দিন" else "Enter 4-8 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) confirmPin = it },
                    label = { Text(if (isBn) "PIN নিশ্চিত করুন" else "Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isBn) "ফিঙ্গারপ্রিন্ট আনলক ব্যবহার করুন" else "Use Fingerprint Unlock",
                        fontSize = 13.sp
                    )
                    Switch(
                        checked = settings.appLockUseBiometric && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                store.setAppLock(settings.appLockEnabled, settings.appLockPinHash, enabled)
                            }
                        }
                    )
                }
                Button(
                    onClick = {
                        if (pin.length < 4) {
                            Toast.makeText(context, if (isBn) "কমপক্ষে ৪ সংখ্যার PIN দিন" else "Use at least 4 digits", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (pin != confirmPin) {
                            Toast.makeText(context, if (isBn) "PIN মিলছে না" else "PINs do not match", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        scope.launch {
                            store.setAppLock(true, hashPin(pin), biometricAvailable)
                            pin = ""
                            confirmPin = ""
                            Toast.makeText(context, if (isBn) "অ্যাপ লক চালু হয়েছে" else "App Lock enabled", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isBn) "অ্যাপ লক চালু করুন" else "Enable App Lock")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isBn) "ফিঙ্গারপ্রিন্ট" else "Fingerprint", fontSize = 13.sp)
                    Switch(
                        checked = settings.appLockUseBiometric && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                store.setAppLock(true, settings.appLockPinHash, enabled)
                            }
                        }
                    )
                }

                OutlinedTextField(
                    value = testPin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) testPin = it },
                    label = { Text(if (isBn) "বন্ধ করতে বর্তমান PIN দিন" else "Enter PIN to test or disable") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (hashPin(testPin) == settings.appLockPinHash) {
                                unlockedTest = true
                                scope.launch {
                                    store.setAppLock(false, "", false)
                                    testPin = ""
                                    Toast.makeText(context, if (isBn) "অ্যাপ লক বন্ধ হয়েছে" else "App Lock disabled", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, if (isBn) "ভুল PIN" else "Wrong PIN", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isBn) "লক বন্ধ করুন" else "Disable Lock")
                    }
                    if (biometricAvailable) {
                        OutlinedButton(onClick = { triggerBiometric() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Fingerprint, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "টেস্ট" else "Test")
                        }
                    }
                }
            }
        }
    }
}
