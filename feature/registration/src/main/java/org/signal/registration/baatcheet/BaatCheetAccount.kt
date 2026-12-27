/*
 * Copyright 2026 Molly
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package org.signal.registration.baatcheet

import android.content.Context
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal const val DEFAULT_BAATCHEET_SERVER_URL = ""

internal data class BaatCheetUser(
  val id: String,
  val email: String,
  val name: String?,
  val handle: String?
)

internal data class BaatCheetSession(
  val serverUrl: String,
  val token: String,
  val user: BaatCheetUser
)

internal data class BaatCheetMessage(
  val senderId: String,
  val text: String
)

internal class BaatCheetApiException(
  message: String,
  val retryAfterSeconds: Int? = null
) : Exception(message)

internal object BaatCheetAccountStore {
  private const val PREFERENCES_NAME = "baatcheet_email_account"
  private const val KEY_SERVER_URL = "server_url"
  private const val KEY_TOKEN = "token"
  private const val KEY_USER_ID = "user_id"
  private const val KEY_EMAIL = "email"
  private const val KEY_NAME = "name"
  private const val KEY_HANDLE = "handle"

  fun serverUrl(context: Context): String =
    preferences(context).getString(KEY_SERVER_URL, DEFAULT_BAATCHEET_SERVER_URL) ?: DEFAULT_BAATCHEET_SERVER_URL

  fun saveServerUrl(context: Context, serverUrl: String) {
    preferences(context).edit().putString(KEY_SERVER_URL, serverUrl).apply()
  }

  fun session(context: Context): BaatCheetSession? {
    val preferences = preferences(context)
    val token = preferences.getString(KEY_TOKEN, null) ?: return null
    val userId = preferences.getString(KEY_USER_ID, null) ?: return null
    val email = preferences.getString(KEY_EMAIL, null) ?: return null
    return BaatCheetSession(
      serverUrl = serverUrl(context),
      token = token,
      user = BaatCheetUser(
        id = userId,
        email = email,
        name = preferences.getString(KEY_NAME, null),
        handle = preferences.getString(KEY_HANDLE, null)
      )
    )
  }

  fun saveSession(context: Context, session: BaatCheetSession) {
    saveServerUrl(context, session.serverUrl)
    preferences(context).edit()
      .putString(KEY_TOKEN, session.token)
      .putString(KEY_USER_ID, session.user.id)
      .putString(KEY_EMAIL, session.user.email)
      .putString(KEY_NAME, session.user.name)
      .putString(KEY_HANDLE, session.user.handle)
      .apply()
  }

  fun clearSession(context: Context) {
    preferences(context).edit()
      .remove(KEY_TOKEN)
      .remove(KEY_USER_ID)
      .remove(KEY_EMAIL)
      .remove(KEY_NAME)
      .remove(KEY_HANDLE)
      .apply()
  }

  private fun preferences(context: Context) =
    context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}

internal object BaatCheetApi {
  suspend fun sendOtp(serverUrl: String, email: String) {
    post(serverUrl, "/auth/email-otp/send", JSONObject().put("email", email))
  }

  suspend fun verifyOtp(serverUrl: String, email: String, code: String, name: String?): BaatCheetSession {
    val body = JSONObject()
      .put("email", email)
      .put("code", code)
    if (!name.isNullOrBlank()) {
      body.put("name", name.trim())
    }

    val response = post(serverUrl, "/auth/email-otp/verify", body)
    val user = response.optJSONObject("user") ?: throw BaatCheetApiException("Server response did not include a user.")
    val token = response.optString("token").takeIf(String::isNotBlank)
      ?: throw BaatCheetApiException("Server response did not include a login token.")
    val userId = user.optString("id").takeIf(String::isNotBlank)
      ?: throw BaatCheetApiException("Server response did not include a user ID.")
    return BaatCheetSession(
      serverUrl = normalizeServerUrl(serverUrl),
      token = token,
      user = BaatCheetUser(
        id = userId,
        email = user.optString("email", email),
        name = user.optString("name").takeIf(String::isNotBlank),
        handle = user.optString("handle").takeIf(String::isNotBlank)
      )
    )
  }

  suspend fun chats(session: BaatCheetSession): List<BaatCheetUser> {
    val response = request(session, "GET", "/chats")
    return response.optJSONArray("chats").asUserList()
  }

  suspend fun conversation(session: BaatCheetSession, userId: String): List<BaatCheetMessage> {
    val encodedId = URLEncoder.encode(userId, StandardCharsets.UTF_8.name())
    val response = request(session, "GET", "/messages?with=$encodedId")
    val messages = response.optJSONArray("messages") ?: JSONArray()
    return (0 until messages.length()).mapNotNull { index ->
      messages.optJSONObject(index)?.let { message ->
        BaatCheetMessage(
          senderId = message.optString("sender_id"),
          text = message.optString("text")
        )
      }
    }
  }

  suspend fun sendMessage(session: BaatCheetSession, handle: String, text: String) {
    post(
      session,
      "/messages",
      JSONObject()
        .put("to_handle", handle.trim().removePrefix("@"))
        .put("text", text.trim())
    )
  }

  private suspend fun post(serverUrl: String, path: String, body: JSONObject): JSONObject =
    request(normalizeServerUrl(serverUrl), null, "POST", path, body)

  private suspend fun post(session: BaatCheetSession, path: String, body: JSONObject): JSONObject =
    request(session.serverUrl, session.token, "POST", path, body)

  private suspend fun request(session: BaatCheetSession, method: String, path: String): JSONObject =
    request(session.serverUrl, session.token, method, path, null)

  private suspend fun request(
    serverUrl: String,
    token: String?,
    method: String,
    path: String,
    body: JSONObject?
  ): JSONObject = withContext(Dispatchers.IO) {
    val normalizedUrl = normalizeServerUrl(serverUrl)
    val connection = (URL(normalizedUrl + path).openConnection() as? HttpsURLConnection)
      ?: throw BaatCheetApiException("BaatCheet server URL must use HTTPS.")

    try {
      connection.requestMethod = method
      connection.connectTimeout = 15_000
      connection.readTimeout = 20_000
      connection.instanceFollowRedirects = false
      connection.setRequestProperty("Accept", "application/json")
      token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
      if (body != null) {
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.outputStream.use { output ->
          output.write(body.toString().toByteArray(StandardCharsets.UTF_8))
        }
      }

      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val responseText = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
      val response = if (responseText.isBlank()) JSONObject() else JSONObject(responseText)
      if (status !in 200..299) {
        val message = response.optString("message").takeIf(String::isNotBlank)
          ?: response.optString("error").takeIf(String::isNotBlank)?.replace('_', ' ')
          ?: "Server request failed (HTTP $status)."
        val retryAfter = response.optInt("retry_after").takeIf { it > 0 }
        throw BaatCheetApiException(message, retryAfter)
      }
      response
    } finally {
      connection.disconnect()
    }
  }

  private fun normalizeServerUrl(serverUrl: String): String {
    val trimmedUrl = serverUrl.trim().trimEnd('/')
    val parsedUrl = runCatching { URL(trimmedUrl) }.getOrElse {
      throw BaatCheetApiException("Enter a valid HTTPS BaatCheet server URL.")
    }
    if (parsedUrl.protocol != "https" || parsedUrl.host.isBlank()) {
      throw BaatCheetApiException("BaatCheet server URL must start with https://.")
    }
    return trimmedUrl
  }

  private fun JSONArray?.asUserList(): List<BaatCheetUser> {
    val array = this ?: return emptyList()
    return (0 until array.length()).mapNotNull { index ->
      array.optJSONObject(index)?.let { user ->
        BaatCheetUser(
          id = user.optString("id"),
          email = user.optString("email"),
          name = user.optString("name").takeIf(String::isNotBlank),
          handle = user.optString("handle").takeIf(String::isNotBlank)
        )
      }
    }
  }
}
