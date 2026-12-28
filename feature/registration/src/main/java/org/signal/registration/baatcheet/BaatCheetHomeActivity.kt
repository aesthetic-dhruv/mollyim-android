/*
 * Copyright 2026 Molly
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package org.signal.registration.baatcheet

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.signal.core.ui.compose.theme.SignalTheme

class BaatCheetHomeActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val session = BaatCheetAccountStore.session(this)
    if (session == null) {
      finish()
      return
    }
    setContent {
      SignalTheme(incognitoKeyboardEnabled = false) {
        BaatCheetHomeScreen(
          session = session,
          onLogout = {
            BaatCheetAccountStore.clearSession(this)
            startActivity(Intent(this, EmailOtpLoginActivity::class.java))
            finish()
          }
        )
      }
    }
  }
}

@Composable
private fun BaatCheetHomeScreen(session: BaatCheetSession, onLogout: () -> Unit) {
  val scope = rememberCoroutineScope()
  var chats by remember { mutableStateOf(emptyList<BaatCheetUser>()) }
  var selectedChat by remember { mutableStateOf<BaatCheetUser?>(null) }
  var messages by remember { mutableStateOf(emptyList<BaatCheetMessage>()) }
  var recipientHandle by remember { mutableStateOf("") }
  var messageText by remember { mutableStateOf("") }
  var loading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val refreshChats: suspend () -> Unit = {
    loading = true
    errorMessage = null
    try {
      chats = BaatCheetApi.chats(session)
    } catch (exception: Exception) {
      errorMessage = exception.message ?: "Chats load nahi ho paaye."
    } finally {
      loading = false
    }
  }

  val refreshConversation: suspend (BaatCheetUser) -> Unit = { user ->
    loading = true
    errorMessage = null
    try {
      messages = BaatCheetApi.conversation(session, user.id)
      selectedChat = user
    } catch (exception: Exception) {
      errorMessage = exception.message ?: "Conversation load nahi ho paayi."
    } finally {
      loading = false
    }
  }

  LaunchedEffect(session) {
    refreshChats()
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Text("BaatCheet", style = MaterialTheme.typography.headlineSmall)
    Text(
      session.user.name?.takeIf(String::isNotBlank) ?: session.user.email ?: session.user.handle?.let { "@" + it } ?: "BaatCheet",
      style = MaterialTheme.typography.titleMedium
    )
    Text(session.user.email ?: session.user.phone ?: "Email/phone skip login", color = MaterialTheme.colorScheme.onSurfaceVariant)
    session.user.handle?.let {
      Text("@$it", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
      "Email wali chats aur number (Signal) wali chats bilkul alag hain, dono mix nahi hoti.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text("Your chats", style = MaterialTheme.typography.titleLarge)
      TextButton(
        onClick = { scope.launch { refreshChats() } },
        enabled = !loading
      ) {
        Text("Refresh")
      }
    }
    if (chats.isEmpty() && !loading) {
      Text("Abhi koi BaatCheet chat nahi hai.")
    }
    chats.forEach { chat ->
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(enabled = !loading) {
            scope.launch { refreshConversation(chat) }
          }
          .padding(vertical = 8.dp)
      ) {
        Text(
          chat.name?.takeIf(String::isNotBlank) ?: chat.handle?.let { "@$it" } ?: "BaatCheet user",
          style = MaterialTheme.typography.bodyLarge
        )
        chat.handle?.let { Text("@$it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
      }
    }

    selectedChat?.let { chat ->
      Spacer(modifier = Modifier.height(4.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Conversation: ${chat.name ?: chat.handle ?: chat.id}", style = MaterialTheme.typography.titleMedium)
        TextButton(
          onClick = { scope.launch { refreshConversation(chat) } },
          enabled = !loading
        ) {
          Text("Refresh")
        }
      }
      if (messages.isEmpty()) {
        Text("Abhi messages nahi hain.")
      }
      messages.forEach { message ->
        Text(
          text = "${if (message.senderId == session.user.id) "You" else "Them"}: ${message.text}",
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.onSurface
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text("Naya message", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
      value = recipientHandle,
      onValueChange = { recipientHandle = it },
      modifier = Modifier.fillMaxWidth(),
      label = { Text("Recipient handle") },
      placeholder = { Text("@handle") },
      singleLine = true
    )
    OutlinedTextField(
      value = messageText,
      onValueChange = { messageText = it },
      modifier = Modifier.fillMaxWidth(),
      label = { Text("Message") }
    )
    Button(
      onClick = {
        val handle = recipientHandle.trim()
        val text = messageText.trim()
        scope.launch {
          loading = true
          errorMessage = null
          try {
            BaatCheetApi.sendMessage(session, handle, text)
            messageText = ""
            refreshChats()
            val chat = chats.firstOrNull { it.handle.equals(handle.removePrefix("@"), ignoreCase = true) }
            if (chat != null) {
              refreshConversation(chat)
            }
          } catch (exception: Exception) {
            errorMessage = exception.message ?: "Message send nahi ho saka."
          } finally {
            loading = false
          }
        }
      },
      enabled = !loading && recipientHandle.isNotBlank() && messageText.isNotBlank(),
      modifier = Modifier.fillMaxWidth()
    ) {
      Text("Send message")
    }
    errorMessage?.let {
      Text(it, color = MaterialTheme.colorScheme.error)
    }
    if (loading) {
      CircularProgressIndicator()
    }
    TextButton(onClick = onLogout) {
      Text("Logout")
    }
  }
}
