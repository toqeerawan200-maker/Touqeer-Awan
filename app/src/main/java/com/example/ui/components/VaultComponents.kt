package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch

private fun findFragmentActivity(context: Context): FragmentActivity? {
    var cur: Context? = context
    while (cur is ContextWrapper) {
        if (cur is FragmentActivity) return cur
        cur = cur.baseContext
    }
    return cur as? FragmentActivity
}

fun canUseBiometrics(context: Context): Boolean {
    return runCatching {
        val mgr = BiometricManager.from(context)
        val res = mgr.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK,
        )
        res == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    title: String = "Unlock Private Vault",
    subtitle: String = "Use fingerprint or face to view locked media",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    runCatching {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        onError(errString.toString())
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }.onFailure { err ->
        onError(err.localizedMessage ?: "Biometric unlock unavailable on this device.")
    }
}

@Composable
fun VaultPinDialog(
    isSettingUp: Boolean,
    biometricEnabled: Boolean,
    onSetPin: suspend (String) -> Unit,
    onVerifyPin: suspend (String) -> Boolean,
    onBiometricUnlocked: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { findFragmentActivity(context) }
    val scope = rememberCoroutineScope()
    val biometricsAvailable = remember { !isSettingUp && biometricEnabled && canUseBiometrics(context) }

    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (biometricsAvailable && activity != null) {
            launchBiometricPrompt(
                activity = activity,
                onSuccess = onBiometricUnlocked,
                onError = { errorMsg = it },
            )
        }
    }

    fun submitDigit(digit: String) {
        if (pin.length >= 4) return
        errorMsg = null
        pin += digit
        if (pin.length == 4) {
            val entered = pin
            if (isSettingUp) {
                if (firstPin == null) {
                    firstPin = entered
                    pin = ""
                } else if (firstPin == entered) {
                    scope.launch {
                        onSetPin(entered)
                        onDismiss()
                    }
                } else {
                    errorMsg = "PINs did not match. Try again."
                    firstPin = null
                    pin = ""
                }
            } else {
                scope.launch {
                    val ok = onVerifyPin(entered)
                    if (ok) {
                        onDismiss()
                    } else {
                        errorMsg = "Incorrect PIN"
                        pin = ""
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                text = when {
                    isSettingUp && firstPin == null -> "Create Vault PIN"
                    isSettingUp -> "Confirm Vault PIN"
                    else -> "Unlock Private Vault"
                },
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isSettingUp) "Enter a 4-digit PIN to protect private videos and audio."
                    else "Enter your 4-digit PIN to access locked files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                // 4 PIN Dots
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < pin.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        )
                    }
                }
                errorMsg?.let { err ->
                    Spacer(Modifier.height(10.dp))
                    Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(18.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        r.forEach { d ->
                            KeypadButton(label = d, onClick = { submitDigit(d) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    if (biometricsAvailable && activity != null) {
                        IconButton(
                            onClick = {
                                launchBiometricPrompt(activity, onSuccess = onBiometricUnlocked, onError = { errorMsg = it })
                            },
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("vault_biometric_btn"),
                        ) {
                            Icon(Icons.Rounded.Fingerprint, "Fingerprint unlock", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                        }
                    } else {
                        Spacer(Modifier.size(56.dp))
                    }
                    KeypadButton(label = "0", onClick = { submitDigit("0") })
                    IconButton(
                        onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, "Backspace")
                    }
                }
            }
        },
        confirmButton = {
            if (biometricsAvailable && activity != null) {
                OutlinedButton(
                    onClick = { launchBiometricPrompt(activity, onSuccess = onBiometricUnlocked, onError = { errorMsg = it }) },
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Biometric")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun KeypadButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(56.dp)
            .testTag("vault_key_$label"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
