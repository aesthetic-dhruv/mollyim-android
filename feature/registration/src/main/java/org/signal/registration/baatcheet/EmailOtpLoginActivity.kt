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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
    val initialMode = intent.getStringExtra("mello_login_mode") ?: "email"
    setContent {
      SignalTheme(incognitoKeyboardEnabled = false) {
        EmailOtpLoginScreen(
          initialMode = initialMode,
          onLogin = {
            startActivity(Intent(this, BaatCheetHomeActivity::class.java))
            finish()
          }
        )
      }
    }
  }
}

/**
 * Clean email login, in the same style as the phone-number screen.
 * Skip code fields only appear after choosing Skip email / Skip number
 * from the 3-dot menu; nothing extra is shown upfront.
 */
@Composable
private fun EmailOtpLoginScreen(initialMode: String, onLogin: () -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val serverUrl = remember { BaatCheetAccountStore.serverUrl(context) }
  var mode by remember { mutableStateOf(initialMode) }
  var menuOpen by remember { mutableStateOf(false) }
  var email by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var otp by remember { mutableStateOf("") }
  var otpSent by remember { mutableStateOf(false) }
  var emailSkipCode by remember { mutableStateOf("") }
  var phoneSkipCode by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var handle by remember { mutableStateOf("") }
  var status by remember { mutableStateOf<String?>(null) }
  var busy by remember { mutableStateOf(false) }

  fun run(block: suspend () -> String) {
    busy = true
    status = null
    scope.launch {
      try {
        status = block()
      } catch (e: Exception) {
        status = e.message ?: "Something went wrong. Try again."
      } finally {
        busy = false
      }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Text(
        text = when (mode) {
          "skip_email" -> "Skip email"
          "skip_number" -> "Skip number"
          else -> "Email"
        },
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.weight(1f)
      )
      Box {
        IconButton(onClick = { menuOpen = true }) {
          Text(text = "\u22EE", style = MaterialTheme.typography.headlineSmall)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          DropdownMenuItem(
            text = { Text("Skip email") },
            onClick = { mode = "skip_email"; otpSent = false; menuOpen = false }
          )
          DropdownMenuItem(
            text = { Text("Skip number") },
            onClick = { mode = "skip_number"; otpSent = false; menuOpen = false }
          )
        }
      }
    }
    Text(
      text = when (mode) {
        "skip_email" -> "Enter your number and the email skip code."
        "skip_number" -> "Enter your email and the number skip code. We will email you a verification code."
        else -> "You will receive a verification code by email."
      },
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(20.dp))

    if (mode != "skip_email") {
      LoginField(email, { email = it }, "Email", KeyboardType.Email)
    }
    if (mode == "email" || mode == "skip_email") {
      LoginField(phone, { phone = it }, "Phone number", KeyboardType.Phone)
    }
    if (mode == "skip_number") {
      LoginField(phoneSkipCode, { phoneSkipCode = it }, "Number skip code", KeyboardType.Text)
    }
    if (mode == "skip_email") {
      LoginField(emailSkipCode, { emailSkipCode = it }, "Email skip code", KeyboardType.Text)
      LoginField(handle, { handle = it }, "Handle", KeyboardType.Text)
      LoginField(name, { name = it }, "Name (optional)", KeyboardType.Text)
    }

    if (otpSent && mode != "skip_email") {
      LoginField(otp, { otp = it }, "Verification code", KeyboardType.Number)
      LoginField(handle, { handle = it }, "Handle (optional)", KeyboardType.Text)
      LoginField(name, { name = it }, "Name (optional)", KeyboardType.Text)
    }

    status?.let {
      Text(text = it, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Button(
      onClick = {
        when {
          mode == "skip_email" -> run {
            val session = BaatCheetApi.secretCodeLogin(serverUrl, phone, "", emailSkipCode, name, handle)
            BaatCheetAccountStore.save(context, serverUrl, session)
            onLogin()
            ""
          }
          !otpSent -> run {
            BaatCheetApi.sendOtp(serverUrl, email, if (mode == "skip_number") "" else phone, if (mode == "skip_number") phoneSkipCode else "")
            otpSent = true
            "Code sent to your email."
          }
          else -> run {
            val session = BaatCheetApi.verifyOtp(serverUrl, email, otp, if (mode == "skip_number") "" else phone, if (mode == "skip_number") phoneSkipCode else "", name, handle)
            BaatCheetAccountStore.save(context, serverUrl, session)
            onLogin()
            ""
          }
        }
      },
      enabled = !busy,
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
    ) {
      if (busy) {
        CircularProgressIndicator(modifier = Modifier.height(24.dp), strokeWidth = 3.dp)
      } else {
        Text(
          when {
            mode == "skip_email" -> "Continue"
            otpSent -> "Verify"
            else -> "Send code"
          }
        )
      }
    }
  }
}

@Composable
private fun LoginField(value: String, onValueChange: (String) -> Unit, label: String, keyboardType: KeyboardType) {
  TextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    colors = TextFieldDefaults.colors(
      unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
      focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
    ),
    modifier = Modifier.fillMaxWidth()
  )
}
