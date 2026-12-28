package com.baatchheet.codegenerator

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {
  private val serverUrl = "https://baatcheetserver.pythonanywhere.com"
  private var password: String = ""
  private var lastShareText: String = ""
  private lateinit var status: TextView
  private lateinit var result: TextView
  private lateinit var boundEmail: EditText
  private lateinit var boundHandle: EditText
  private lateinit var expiryDays: EditText

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    showLock()
  }

  override fun onDestroy() {
    password = ""
    super.onDestroy()
  }

  private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

  private fun root(): LinearLayout {
    val layout = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(24), dp(32), dp(24), dp(32))
    }
    setContentView(ScrollView(this).apply { addView(layout) })
    return layout
  }

  private fun title(layout: LinearLayout, text: String) {
    layout.addView(TextView(this).apply {
      this.text = text
      textSize = 28f
      gravity = Gravity.CENTER
      setPadding(0, 0, 0, dp(16))
    })
  }

  private fun field(layout: LinearLayout, hint: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText {
    val edit = EditText(this).apply {
      this.hint = hint
      this.inputType = inputType
      setSingleLine(true)
    }
    layout.addView(edit)
    return edit
  }

  private fun button(layout: LinearLayout, text: String, action: () -> Unit): Button {
    val button = Button(this).apply {
      this.text = text
      setOnClickListener { action() }
    }
    layout.addView(button)
    return button
  }

  private fun showLock() {
    password = ""
    lastShareText = ""
    val layout = root()
    title(layout, "The Code Generator")
    layout.addView(TextView(this).apply {
      text = "Sirf Raj/Angel ke liye. Apna 6-digit secret password daalein. Galat password par code nahi banega."
      gravity = Gravity.CENTER
      setPadding(0, 0, 0, dp(16))
    })
    val passwordField = field(layout, "6-digit secret password", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    status = TextView(this).apply { gravity = Gravity.CENTER }
    button(layout, "Unlock karo") {
      val entered = passwordField.text.toString().trim()
      if (entered.length != 6 || !entered.all { it.isDigit() }) {
        status.text = "Password 6 digit ka hona chahiye."
        return@button
      }
      status.text = "Password check ho raha hai..."
      post("/admin/verify-password", JSONObject().put("password", entered)) { ok, json, error ->
        if (ok) {
          password = entered
          showGenerator()
        } else {
          status.text = errorMessage(json, error)
        }
      }
    }
    layout.addView(status)
  }

  private fun showGenerator() {
    val layout = root()
    title(layout, "The Code Generator")
    layout.addView(TextView(this).apply {
      text = "One-time code server par banta hai, ek baar use hote hi khatm. Bound email/handle bharne se code sirf usi account ke liye chalega (recommended)."
      setPadding(0, 0, 0, dp(12))
    })
    boundEmail = field(layout, "Bound email (optional)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
    boundHandle = field(layout, "Bound handle (optional, @ bina)")
    expiryDays = field(layout, "Expiry din (1-30, default 7)", InputType.TYPE_CLASS_NUMBER).apply { setText("7") }
    button(layout, "Phone-skip code banao (ABC123DE)") { generate("phone") }
    button(layout, "Email-skip code banao (1234AB)") { generate("email") }
    result = TextView(this).apply {
      textSize = 22f
      gravity = Gravity.CENTER
      setPadding(0, dp(20), 0, dp(12))
      setTextIsSelectable(true)
    }
    layout.addView(result)
    status = TextView(this).apply { gravity = Gravity.CENTER }
    layout.addView(status)
    button(layout, "Code share karo") {
      if (lastShareText.isBlank()) {
        Toast.makeText(this, "Pehle code banao", Toast.LENGTH_SHORT).show()
      } else {
        val intent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, lastShareText)
        }
        startActivity(Intent.createChooser(intent, "Code share karo"))
      }
    }
    button(layout, "Code copy karo") {
      if (lastShareText.isNotBlank()) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("BaatCheet one-time code", lastShareText))
        Toast.makeText(this, "Copy ho gaya", Toast.LENGTH_SHORT).show()
      }
    }
    button(layout, "Lock karo") { showLock() }
  }

  private fun generate(kind: String) {
    val days = expiryDays.text.toString().trim().toIntOrNull() ?: 7
    val body = JSONObject()
      .put("password", password)
      .put("kind", kind)
      .put("expires_in_days", days.coerceIn(1, 30))
    boundEmail.text.toString().trim().takeIf { it.isNotEmpty() }?.let { body.put("bound_email", it.lowercase()) }
    boundHandle.text.toString().trim().removePrefix("@").takeIf { it.isNotEmpty() }?.let { body.put("bound_handle", it.lowercase()) }
    status.text = "Code ban raha hai..."
    post("/admin/skip-codes", body) { ok, json, error ->
      if (ok && json != null) {
        val code = json.optString("code")
        val expires = json.optLong("expires_at") * 1000L
        val date = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(expires))
        val label = if (kind == "phone") "Phone-skip" else "Email-skip"
        result.text = code
        status.text = "$label one-time code. Expiry: $date. Ek baar use hote hi khatm ho jayega."
        lastShareText = "BaatCheet $label one-time secret code: $code\nExpiry: $date\nYe code sirf ek baar chalega. Agli baar login ke liye naya code lagega."
      } else {
        result.text = ""
        lastShareText = ""
        status.text = errorMessage(json, error)
        if (json?.optString("error") == "wrong_admin_password") showLock()
      }
    }
  }

  private fun errorMessage(json: JSONObject?, fallback: String?): String {
    return when (json?.optString("error")) {
      "wrong_admin_password" -> "Galat password. Code nahi bana."
      "too_many_attempts" -> "Bahut baar galat koshish hui. Kuch der ruk kar phir try karein."
      "admin_password_not_configured" -> "Server par admin password abhi set nahi hai."
      "invalid_bound_email" -> "Bound email galat hai."
      "invalid_bound_handle" -> "Bound handle galat hai."
      else -> fallback ?: "Server se code nahi ban saka."
    }
  }

  private fun post(path: String, body: JSONObject, callback: (Boolean, JSONObject?, String?) -> Unit) {
    thread {
      var connection: HttpURLConnection? = null
      try {
        connection = (URL(serverUrl + path).openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 15000
          readTimeout = 20000
          doOutput = true
          setRequestProperty("Content-Type", "application/json")
        }
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        val json = runCatching { JSONObject(text) }.getOrNull()
        runOnUiThread { callback(code in 200..299, json, if (code in 200..299) null else "Server error ($code)") }
      } catch (exception: Exception) {
        runOnUiThread { callback(false, null, exception.message ?: "Network error") }
      } finally {
        connection?.disconnect()
      }
    }
  }
}
