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

internal const val DEFAULT_BAATCHEET_SERVER_URL = "https://baatcheetserver.pythonanywhere.com"

internal data class BaatCheetUser(
  val id: String,
  val email: String?,
  val phone: String? = null,
  val phoneSkipped: Boolean = false,
  val emailSkipped: Boolean = false,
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
  private const val KEY_PHONE = "phone"
  private const val KEY_PHONE_SKIPPED = "phone_skipped"
  private const val KEY_EMAIL_SKIPPED = "email_skipped"
  private const val KEY_PHONE_REQUIREMENT_SATISFIED = "phone_requirement_satisfied"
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
    val email = preferences.getString(KEY_EMAIL, null)?.takeIf(String::isNotBlank)
    if (!preferences.getBoolean(KEY_PHONE_REQUIREMENT_SATISFIED, false)) return null
    val phone = preferences.getString(KEY_PHONE, null)?.takeIf(String::isNotBlank)
    val phoneSkipped = preferences.getBoolean(KEY_PHONE_SKIPPED, false)
    if (phone == null && !phoneSkipped && !preferences.getBoolean(KEY_PHONE_REQUIREMENT_SATISFIED, false)) return null
    return BaatCheetSession(
      serverUrl = serverUrl(context),
      token = token,
      user = BaatCheetUser(
        id = userId,
        email = email,
        phone = phone,
        phoneSkipped = phoneSkipped,
        emailSkipped = preferences.getBoolean(KEY_EMAIL_SKIPPED, false),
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
      .putString(KEY_PHONE, session.user.phone)
      .putBoolean(KEY_PHONE_SKIPPED, session.user.phoneSkipped)
      .putBoolean(KEY_EMAIL_SKIPPED, session.user.emailSkipped)
      .putBoolean(KEY_PHONE_REQUIREMENT_SATISFIED, true)
      .putString(KEY_NAME, session.user.name)
      .putString(KEY_HANDLE, session.user.handle)
      .apply()
  }

  fun clearSession(context: Context) {
    preferences(context).edit()
      .remove(KEY_TOKEN)
      .remove(KEY_USER_ID)
      .remove(KEY_EMAIL)
      .remove(KEY_PHONE)
      .remove(KEY_PHONE_SKIPPED)
      .remove(KEY_EMAIL_SKIPPED)
      .remove(KEY_PHONE_REQUIREMENT_SATISFIED)
      .remove(KEY_NAME)
      .remove(KEY_HANDLE)
      .apply()
  }

  private fun preferences(context: Context) =
    context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}

internal object BaatCheetApi {
  suspend fun sendOtp(serverUrl: String, email: String, phone: String?, phoneSkipCode: String?) {
    val body = JSONObject().put("email", email.trim().lowercase())
    putPhoneOrSkipCode(body, phone, phoneSkipCode)
    post(serverUrl, "/auth/email-otp/send", body)
  }

  suspend fun verifyOtp(serverUrl: String, email: String, phone: String?, phoneSkipCode: String?, code: String, name: String?, handle: String?): BaatCheetSession {
    val body = JSONObject().put("email", email.trim().lowercase()).put("code", code.trim())
    val normalizedPhone = putPhoneOrSkipCode(body, phone, phoneSkipCode)
    if (!name.isNullOrBlank()) body.put("name", name.trim())
    if (!handle.isNullOrBlank()) body.put("handle", handle.trim().removePrefix("@").lowercase())
    return parseSession(serverUrl, post(serverUrl, "/auth/email-otp/verify", body), normalizedPhone)
  }

  suspend fun secretCodeLogin(serverUrl: String, handle: String, name: String?, phone: String?, phoneSkipCode: String?, emailSkipCode: String): BaatCheetSession {
    val normalizedEmailSkipCode = emailSkipCode.trim().uppercase()
    require(normalizedEmailSkipCode.matches(Regex("[0-9]{4}[A-Z]{2}"))) { "Email skip code ka format galat hai (jaise 1234AB)." }
    val body = JSONObject().put("handle", handle.trim().removePrefix("@").lowercase()).put("email_skip_code", normalizedEmailSkipCode)
    val normalizedPhone = putPhoneOrSkipCode(body, phone, phoneSkipCode)
    if (!name.isNullOrBlank()) body.put("name", name.trim())
    return parseSession(serverUrl, post(serverUrl, "/auth/secret-code/login", body), normalizedPhone)
  }

  private fun putPhoneOrSkipCode(body: JSONObject, phone: String?, phoneSkipCode: String?): String? {
    val normalizedPhone = phone?.trim()?.replace(" ", "")?.replace("-", "")?.takeIf(String::isNotBlank)
    val normalizedCode = phoneSkipCode?.trim()?.uppercase()?.takeIf(String::isNotBlank)
    require((normalizedPhone == null) != (normalizedCode == null)) { "Phone number ya Raj ka phone-skip secret code, dono me se ek zaroor daalein." }
    if (normalizedPhone != null) {
      require(normalizedPhone.matches(Regex("[+]?[0-9]{7,15}"))) { "Sahi phone number daalein." }
      body.put("phone", normalizedPhone)
    }
    if (normalizedCode != null) {
      require(normalizedCode.matches(Regex("[A-Z]{3}[0-9]{3}[A-Z]{2}"))) { "Phone-skip code ka format galat hai (jaise ABC123DE)." }
      body.put("phone_skip_code", normalizedCode)
    }
    return normalizedPhone
  }

  private fun parseSession(serverUrl: String, response: JSONObject, fallbackPhone: String?): BaatCheetSession {
    val user = response.optJSONObject("user") ?: throw BaatCheetApiException("Server response did not include a user.")
    val token = response.optString("token").takeIf(String::isNotBlank) ?: throw BaatCheetApiException("Server response did not include a login token.")
    val userId = user.optString("id").takeIf(String::isNotBlank) ?: throw BaatCheetApiException("Server response did not include a user ID.")
    return BaatCheetSession(serverUrl = normalizeServerUrl(serverUrl), token = token, user = BaatCheetUser(id = userId, email = user.optString("email").takeIf(String::isNotBlank), phone = user.optString("phone").takeIf(String::isNotBlank) ?: fallbackPhone, phoneSkipped = user.optBoolean("phone_skipped"), emailSkipped = user.optBoolean("email_skipped"), name = user.optString("name").takeIf(String::isNotBlank), handle = user.optString("handle").takeIf(String::isNotBlank)))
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
          email = user.optString("email").takeIf(String::isNotBlank),
          phone = user.optString("phone").takeIf(String::isNotBlank),
          name = user.optString("name").takeIf(String::isNotBlank),
          handle = user.optString("handle").takeIf(String::isNotBlank)
        )
      }
    }
  }
}
