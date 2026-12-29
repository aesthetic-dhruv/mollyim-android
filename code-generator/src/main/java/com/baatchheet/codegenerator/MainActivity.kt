package com.baatchheet.codegenerator

import android.app.Activity
import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The Code Generator - Mello-style professional design.
 * Deep navy background, violet-to-blue gradient, rounded cards.
 * Updates install over the old version (same package + signing key +
 * increasing versionCode), so app data and the saved lock stay intact.
 */
class MainActivity : Activity() {
    private val serverUrl = "https://baatcheetserver.pythonanywhere.com"
    private var password: String = ""
    private var lastShareText: String = ""
    private lateinit var status: TextView
    private lateinit var result: TextView
    private lateinit var boundEmail: EditText
    private lateinit var boundHandle: EditText
    private lateinit var expiryDays: EditText

    companion object { private var updateChecked = false }

    // ---- Mello palette ----
    private fun c(hex: String) = Color.parseColor(hex)
    private val navy = "#0A0522"
    private val cardBg = "#171038"
    private val inputBg = "#0F0A2E"
    private val stroke = "#3D2A7A"
    private val violet = "#8B5CF6"
    private val blue = "#2563EB"
    private val cyan = "#38BDF8"
    private val muted = "#B9B4E8"
    private val faint = "#8E8AB8"

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(fill: String, radius: Int, strokeColor: String? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radius).toFloat()
            setColor(c(fill))
            if (strokeColor != null) setStroke(dp(1), c(strokeColor))
        }

    private fun gradient(radius: Int): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(c("#7C3AED"), c(violet), c(blue), c("#0EA5E9"))
        ).apply { cornerRadius = dp(radius).toFloat() }

    private fun lp(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { setMargins(0, dp(top), 0, dp(bottom)) }

    private fun text(parent: LinearLayout, s: String, size: Float, color: String,
                     bold: Boolean = false, center: Boolean = false, top: Int = 0): TextView {
        val t = TextView(this).apply {
            text = s; textSize = size; setTextColor(c(color))
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            if (center) gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
        }
        parent.addView(t, lp(top)); return t
    }

    private fun card(parent: LinearLayout, top: Int = 18): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 24, stroke)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            elevation = dp(6).toFloat()
        }
        parent.addView(box, lp(top)); return box
    }

    private fun label(parent: LinearLayout, s: String, top: Int = 14) {
        text(parent, s.uppercase(Locale.US), 11f, faint, bold = true, top = top)
            .apply { letterSpacing = 0.12f }
    }

    private fun field(parent: LinearLayout, hint: String, inputType: Int): EditText {
        val e = EditText(this).apply {
            this.hint = hint; this.inputType = inputType
            textSize = 16f; setTextColor(Color.WHITE); setHintTextColor(c(faint))
            background = rounded(inputBg, 16, stroke)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isSingleLine = true
        }
        parent.addView(e, lp(8)); return e
    }

    private fun primary(parent: LinearLayout, s: String, top: Int = 18, onClick: () -> Unit): Button {
        val b = Button(this).apply {
            text = s; textSize = 16f; isAllCaps = false
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.WHITE); background = gradient(18)
            setPadding(dp(16), dp(14), dp(16), dp(14)); elevation = dp(4).toFloat()
            setOnClickListener { onClick() }
        }
        parent.addView(b, lp(top)); return b
    }

    private fun secondary(parent: LinearLayout, s: String, top: Int = 12, onClick: () -> Unit): Button {
        val b = Button(this).apply {
            text = s; textSize = 15f; isAllCaps = false
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(c(cyan)); background = rounded("#120B33", 18, "#2E4A8F")
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { onClick() }
        }
        parent.addView(b, lp(top)); return b
    }

    /** Screen shell: gradient background, logo, title, chip. Returns content column. */
    private fun shell(subtitle: String): LinearLayout {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(34), dp(22), dp(30))
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_code_generator)
            contentDescription = "The Code Generator logo"
            elevation = dp(10).toFloat()
        }
        content.addView(logo, LinearLayout.LayoutParams(dp(96), dp(96))
            .apply { gravity = Gravity.CENTER_HORIZONTAL })
        text(content, "The Code Generator", 29f, "#FFFFFF", bold = true, center = true, top = 18)
        text(content, subtitle, 14f, muted, center = true, top = 6)
        val chip = TextView(this).apply {
            text = "  MELLO  \u2022  ADMIN ONLY  \u2022  ONE-TIME CODES  "
            textSize = 10.5f; setTextColor(c(cyan)); gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.14f
            background = rounded("#120B33", 50, "#2E4A8F")
            setPadding(dp(14), dp(7), dp(14), dp(7))
        }
        content.addView(chip, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, dp(14), 0, 0) })
        val scroll = ScrollView(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(c(navy), c("#160B3D"), c("#0B1E5B")))
            isFillViewport = true
            addView(content)
        }
        setContentView(scroll)
        return content
    }

    private fun footer(parent: LinearLayout) {
        secondary(parent, "\u27F3  Check for updates", top = 22) { checkForUpdates(manual = true) }
        text(parent, "Version ${BuildConfig.VERSION_NAME}  \u2022  Mello  \u2022  Updates keep your data",
            12f, faint, center = true, top = 14)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        showLock()
        if (!updateChecked) { updateChecked = true; checkForUpdates(manual = false) }
    }

    // ================= In-app update =================
    private fun checkForUpdates(manual: Boolean) {
        thread {
            try {
                val conn = URL("https://api.github.com/repos/aesthetic-dhruv/mollyim-android/releases/tags/nightly")
                    .openConnection() as HttpURLConnection
                conn.setRequestProperty("User-Agent", "CodeGenerator")
                conn.connectTimeout = 10000; conn.readTimeout = 10000
                val body = conn.inputStream.bufferedReader().readText()
                val remote = Regex("Mello-Build:\\s*(\\d+)").find(body)
                    ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                runOnUiThread {
                    if (remote > BuildConfig.BUILD_ID && !isFinishing) {
                        AlertDialog.Builder(this)
                            .setTitle("Update available")
                            .setMessage("A new version of The Code Generator is available.\n\nIt will install over this version - your lock and data will stay safe, no need to delete the app.")
                            .setPositiveButton("Update now") { _, _ -> downloadUpdate() }
                            .setNegativeButton("Later", null)
                            .show()
                    } else if (manual) {
                        Toast.makeText(this, "You are on the latest version", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                if (manual) runOnUiThread {
                    Toast.makeText(this, "Update check failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun downloadUpdate() {
        if (!packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow installs from this app, then tap Update again", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")))
            return
        }
        val dialog = ProgressDialog(this).apply {
            setTitle("Downloading update")
            setMessage("Please wait...")
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            setCancelable(false); show()
        }
        thread {
            try {
                val dir = File(cacheDir, "updates").apply { mkdirs() }
                val apk = File(dir, "The-Code-Generator.apk")
                val conn = URL("https://github.com/aesthetic-dhruv/mollyim-android/releases/download/nightly/The-Code-Generator.apk")
                    .openConnection() as HttpURLConnection
                conn.setRequestProperty("User-Agent", "CodeGenerator")
                conn.instanceFollowRedirects = true
                val total = conn.contentLengthLong
                conn.inputStream.use { input ->
                    apk.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024); var done = 0L
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); done += n
                            if (total > 0) runOnUiThread { dialog.progress = (done * 100 / total).toInt() }
                        }
                    }
                }
                if (apk.length() < 100_000) throw Exception("Download incomplete")
                runOnUiThread {
                    dialog.dismiss()
                    val uri = Uri.parse("content://com.baatchheet.codegenerator.fileprovider/The-Code-Generator.apk")
                    startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            } catch (e: Exception) {
                runOnUiThread {
                    dialog.dismiss()
                    Toast.makeText(this, "Update failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ================= Lock screen =================
    private fun showLock() {
        val root = shell("Secure one-time registration codes for Mello")
        val box = card(root, top = 24)
        text(box, "\uD83D\uDD12  Admin unlock", 18f, "#FFFFFF", bold = true)
        text(box, "Enter your 6-digit password to continue.", 13.5f, muted, top = 6)
        label(box, "Password")
        val pin = field(box, "\u2022\u2022\u2022\u2022\u2022\u2022",
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        pin.gravity = Gravity.CENTER; pin.textSize = 22f; pin.letterSpacing = 0.4f
        status = text(box, "", 13.5f, "#FCA5A5", center = true, top = 10)
        primary(box, "Unlock") {
            val p = pin.text.toString().trim()
            if (p.length != 6) { status.text = "Password 6 digit ka hona chahiye"; return@primary }
            status.setTextColor(c(muted)); status.text = "Checking..."
            post("/v1/admin/login", JSONObject().put("password", p)) { ok, json, err ->
                if (ok && json?.optBoolean("ok") == true) { password = p; showMain() }
                else status.text = json?.optString("error")?.ifEmpty { err } ?: err
            }
        }
        footer(root)
    }

    // ================= Main screen =================
    private fun showMain() {
        val root = shell("Generate a one-time code for a new Mello user")
        val box = card(root, top = 24)
        text(box, "\u2728  New registration code", 18f, "#FFFFFF", bold = true)
        text(box, "Code sirf ek baar chalega aur neeche wale email / phone se bound rahega.",
            13.5f, muted, top = 6)
        label(box, "Bound email (optional)")
        boundEmail = field(box, "user@example.com",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        label(box, "Bound phone / handle (optional)")
        boundHandle = field(box, "+91... ya @handle", InputType.TYPE_CLASS_TEXT)
        label(box, "Expiry (days)")
        expiryDays = field(box, "7", InputType.TYPE_CLASS_NUMBER).apply { setText("7") }
        primary(box, "Generate code", top = 22) { generate() }
        status = text(box, "", 13.5f, muted, center = true, top = 12)

        val resultCard = card(root)
        label(resultCard, "Your code", top = 0)
        result = TextView(this).apply {
            text = "- - - - - -"; textSize = 30f; setTextColor(c(cyan))
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; letterSpacing = 0.18f
            background = rounded(inputBg, 16, stroke)
            setPadding(dp(12), dp(18), dp(12), dp(18))
            setTextIsSelectable(true)
        }
        resultCard.addView(result, lp(10))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        resultCard.addView(row, lp(14))
        val copyBtn = Button(this).apply {
            text = "Copy"; isAllCaps = false; textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(c(cyan)); background = rounded("#120B33", 16, "#2E4A8F")
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener {
                if (lastShareText.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Pehle code generate karo", Toast.LENGTH_SHORT).show()
                } else {
                    val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("code", result.text.toString()))
                    Toast.makeText(this@MainActivity, "Code copy ho gaya", Toast.LENGTH_SHORT).show()
                }
            }
        }
        row.addView(copyBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            .apply { setMargins(0, 0, dp(6), 0) })
        val shareBtn = Button(this).apply {
            text = "Share"; isAllCaps = false; textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.WHITE); background = gradient(16)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener {
                if (lastShareText.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Pehle code generate karo", Toast.LENGTH_SHORT).show()
                } else {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, lastShareText)
                    }
                    startActivity(Intent.createChooser(send, "Code share karo"))
                }
            }
        }
        row.addView(shareBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            .apply { setMargins(dp(6), 0, 0, 0) })
        secondary(root, "\uD83D\uDD12  Lock app", top = 20) { password = ""; showLock() }
        footer(root)
    }

    private fun generate() {
        val email = boundEmail.text.toString().trim()
        val handle = boundHandle.text.toString().trim()
        val days = expiryDays.text.toString().trim().toIntOrNull() ?: 7
        status.setTextColor(c(muted)); status.text = "Generating..."
        val body = JSONObject()
            .put("password", password)
            .put("bound_email", email)
            .put("bound_handle", handle)
            .put("expiry_days", days)
        post("/v1/admin/codes", body) { ok, json, err ->
            if (ok && json != null && json.optString("code").isNotEmpty()) {
                val code = json.optString("code")
                val expiresAt = json.optLong("expires_at", 0L)
                val dateText = if (expiresAt > 0) SimpleDateFormat("dd MMM yyyy", Locale.US)
                    .format(Date(expiresAt * 1000)) else ""
                result.text = code
                status.setTextColor(c("#6EE7B7"))
                status.text = if (dateText.isNotEmpty()) "\u2713 Code ready - expires $dateText" else "\u2713 Code ready"
                lastShareText = buildString {
                    append("Mello registration code: ").append(code)
                    if (dateText.isNotEmpty()) append("\nValid till: ").append(dateText)
                    append("\nYe code sirf ek baar chalega.")
                }
            } else {
                status.setTextColor(c("#FCA5A5"))
                status.text = json?.optString("error")?.ifEmpty { err } ?: err
            }
        }
    }

    private fun post(path: String, body: JSONObject,
                     cb: (Boolean, JSONObject?, String) -> Unit) {
        thread {
            try {
                val conn = URL(serverUrl + path).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 15000; conn.readTimeout = 15000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.readText() ?: ""
                val json = try { JSONObject(text) } catch (e: Exception) { null }
                runOnUiThread { cb(code in 200..299, json, "Server error ($code)") }
            } catch (e: Exception) {
                runOnUiThread { cb(false, null, "Network error: ${e.message}") }
            }
        }
    }
}
