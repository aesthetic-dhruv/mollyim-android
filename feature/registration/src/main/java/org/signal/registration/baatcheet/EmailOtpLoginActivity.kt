/*
 * Copyright 2026 Molly
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package org.signal.registration.baatcheet

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.signal.core.ui.compose.theme.SignalTheme

class EmailOtpLoginActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (BaatCheetAccountStore.session(this) != null) {
      startActivity(Intent(this, BaatCheetHomeActivity::class.java))
      finish()
      return
    }
    setContent {
      SignalTheme(incognitoKeyboardEnabled = false) {
        EmailOtpLoginScreen(
          onBack = { finish() },
          onLogin = {
            startActivity(Intent(this, BaatCheetHomeActivity::class.java))
            finish()
          }
        )
      }
    }
  }
}

@Composable
private fun EmailOtpLoginScreen(onBack: () -> Unit, onLogin: () -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var serverUrl by remember { mutableStateOf(BaatCheetAccountStore.serverUrl(context)) }
  var email by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var phoneSkipCode by remember { mutableStateOf("") }
  var emailSkipCode by remember { mutableStateOf("") }
  var handle by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var code by remember { mutableStateOf("") }
  var codeSent by remember { mutableStateOf(false) }
  var loading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var successMessage by remember { mutableStateOf<String?>(null) }
  var resendDeadline by remember { mutableLongStateOf(0L) }
  var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val resendSeconds = ((resendDeadline - currentTime).coerceAtLeast(0) / 1000L).toInt()
  val phoneRequirementMet = phone.isNotBlank() != phoneSkipCode.isNotBlank()

  LaunchedEffect(resendDeadline) {
    while (System.currentTimeMillis() < resendDeadline) {
      currentTime = System.currentTimeMillis()
      kotlinx.coroutines.delay(1_000)
    }
    currentTime = System.currentTimeMillis()
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Text("BaatCheet email login", style = MaterialTheme.typography.headlineSmall)
    Text(
      "Email aur phone number dono zaroori hain. Number nahi dena to Raj/Angel ka one-time phone-skip code daalein; email nahi dena to alag one-time email-skip code aur handle daalein. Har login par naya code lagega.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(4.dp))
    OutlinedTextField(
      value = serverUrl,
      onValueChange = {
        serverUrl = it
        BaatCheetAccountStore.saveServerUrl(context, it)
      },
      modifier = Modifier.fillMaxWidth(),
      label = { Text("BaatCheet server URL") },
      placeholder = { Text("https://your-server.example (set your server URL)") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
    )
    OutlinedTextField(
      value = email,
      onValueChange = { email = it },
      modifier = Modifier.fillMaxWidth(),
      label = { Text("Email address (email-skip code ho to khali chhodein)") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
    )
    OutlinedTextField(value = phone, onValueChange = { phone = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Phone number (zaroori, ya phone-skip code daalein)") }, placeholder = { Text("+91...") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
    OutlinedTextField(value = phoneSkipCode, onValueChange = { phoneSkipCode = it.uppercase().filter { character -> character.isLetterOrDigit() }.take(8) }, modifier = Modifier.fillMaxWidth(), label = { Text("Phone-skip secret code (Raj/Angel se, one-time)") }, placeholder = { Text("ABC123DE") }, singleLine = true)
    OutlinedTextField(value = emailSkipCode, onValueChange = { emailSkipCode = it.uppercase().filter { character -> character.isLetterOrDigit() }.take(6) }, modifier = Modifier.fillMaxWidth(), label = { Text("Email-skip secret code (Raj/Angel se, one-time)") }, placeholder = { Text("1234AB") }, singleLine = true)
    OutlinedTextField(value = handle, onValueChange = { handle = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Handle (email skip par zaroori)") }, placeholder = { Text("@yourhandle") }, singleLine = true)
    OutlinedTextField(
      value = name,
      onValueChange = { name = it },
      modifier = Modifier.fillMaxWidth(),
      label = { Text("Display name (optional)") },
      singleLine = true
    )
    OutlinedTextField(
      value = code,
      onValueChange = { code = it.filter { character -> character in '0'..'9' }.take(6) },
      modifier = Modifier.fillMaxWidth(),
      label = { Text("6-digit OTP code") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )

    Button(
      onClick = {
        loading = true
        errorMessage = null
        successMessage = null
        scope.launch {
          try {
            BaatCheetApi.sendOtp(serverUrl, email.trim(), phone, phoneSkipCode)
            codeSent = true
            successMessage = "OTP email par bheja gaya."
            resendDeadline = System.currentTimeMillis() + RESEND_DELAY_MILLIS
          } catch (exception: Exception) {
            errorMessage = exception.message ?: "OTP send nahi ho saka."
            if (exception is BaatCheetApiException && exception.retryAfterSeconds != null) {
              resendDeadline = System.currentTimeMillis() + exception.retryAfterSeconds * 1_000L
            }
          } finally {
            loading = false
          }
        }
      },
      enabled = !loading && email.isNotBlank() && emailSkipCode.isBlank() && phoneRequirementMet && resendSeconds == 0,
      modifier = Modifier.fillMaxWidth()
    ) {
      Text("OTP bhejo")
    }
    if (codeSent && resendSeconds > 0) {
      Text("Dobara OTP bhejne ke liye $resendSeconds sec rukhein.")
    }
    successMessage?.let {
      Text(it, color = MaterialTheme.colorScheme.primary)
    }
    Button(
      onClick = {
        loading = true
        errorMessage = null
        successMessage = null
        scope.launch {
          try {
            val session = BaatCheetApi.verifyOtp(serverUrl, email.trim(), phone, phoneSkipCode, code, name, handle)
            BaatCheetAccountStore.saveSession(context, session)
            onLogin()
          } catch (exception: Exception) {
            errorMessage = exception.message ?: "Login verify nahi ho saka."
          } finally {
            loading = false
          }
        }
      },
      enabled = !loading && code.length == 6 && email.isNotBlank() && emailSkipCode.isBlank() && phoneRequirementMet,
      modifier = Modifier.fillMaxWidth()
    ) {
      Text("Verify karke login karo")
    }
    Button(onClick = { if (email.isNotBlank()) { errorMessage = "Email-skip login ke liye email wala khana khali chhodein." } else { loading = true; errorMessage = null; successMessage = null; scope.launch { try { val session = BaatCheetApi.secretCodeLogin(serverUrl, handle, name, phone, phoneSkipCode, emailSkipCode); BaatCheetAccountStore.saveSession(context, session); onLogin() } catch (exception: Exception) { errorMessage = exception.message ?: "Secret code se login nahi ho saka." } finally { loading = false } } } }, enabled = !loading && handle.isNotBlank() && emailSkipCode.length == 6 && phoneRequirementMet, modifier = Modifier.fillMaxWidth()) { Text("Email-skip code se login karo") }
    errorMessage?.let {
      Text(it, color = MaterialTheme.colorScheme.error)
    }
    if (loading) {
      CircularProgressIndicator()
    }
    TextButton(onClick = onBack) {
      Text("Back")
    }
  }
}

private const val RESEND_DELAY_MILLIS = 60_000L
