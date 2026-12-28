package org.thoughtcrime.securesms
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
object MelloUpdateChecker {
  private var checked = false
  fun check(activity: Activity) {
    if (checked) return
    checked = true
    Handler(Looper.getMainLooper()).postDelayed({ fetch(activity) }, 1500)
  }
  private fun fetch(activity: Activity) {
    Thread {
      try {
        val conn = URL("https://api.github.com/repos/aesthetic-dhruv/mollyim-android/releases/tags/nightly").openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "Mello-Android")
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        val json = JSONObject(conn.inputStream.bufferedReader().readText())
        val body = json.optString("body")
        val remote = Regex("Mello-Build: *([0-9]+)").find(body)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val id = activity.resources.getIdentifier("mello_build_id", "string", activity.packageName)
        val local = if (id != 0) activity.getString(id).toLongOrNull() ?: 0L else 0L
        if (remote <= local) return@Thread
        var apkUrl = "https://github.com/aesthetic-dhruv/mollyim-android/releases/download/nightly/Mello-nightly.apk"
        val assets = json.optJSONArray("assets")
        if (assets != null) {
          for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name") == "Mello-nightly.apk") apkUrl = a.optString("browser_download_url", apkUrl)
          }
        }
        val whatsNew = body.replace(Regex("Mello-Build: *[0-9]+"), "").trim().take(4000)
        activity.runOnUiThread {
          if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
          AlertDialog.Builder(activity)
            .setTitle("New update aa gaya hai")
            .setMessage("What's new: " + whatsNew)
            .setPositiveButton("Download & Install") { _, _ -> download(activity, apkUrl, remote) }
            .setNegativeButton("Later", null)
            .show()
        }
      } catch (e: Exception) {
        // Offline or no release yet: stay silent on app open.
      }
    }.start()
  }
  private fun download(activity: Activity, apkUrl: String, build: Long) {
    val dir = activity.getExternalFilesDir(null) ?: activity.filesDir
    val file = File(dir, "mello-update-$build.apk")
    if (file.exists() && file.length() > 1000000) { install(activity, file); return }
    Toast.makeText(activity, "Downloading Mello update...", Toast.LENGTH_LONG).show()
    Thread {
      try {
        val conn = URL(apkUrl).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "Mello-Android")
        conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
        activity.runOnUiThread { install(activity, file) }
      } catch (e: Exception) {
        activity.runOnUiThread { Toast.makeText(activity, "Update download failed. Try again later.", Toast.LENGTH_LONG).show() }
      }
    }.start()
  }
  private fun install(activity: Activity, file: File) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
      AlertDialog.Builder(activity)
        .setTitle("Allow Mello to install updates")
        .setMessage("Android needs your permission once. Turn on 'Allow from this source' for Mello, then open Mello again and tap Download & Install.")
        .setPositiveButton("Open settings") { _, _ ->
          activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.packageName)))
        }
        .setNegativeButton("Later", null)
        .show()
      return
    }
    val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    activity.startActivity(intent)
  }
}
