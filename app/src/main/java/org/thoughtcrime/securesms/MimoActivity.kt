package org.thoughtcrime.securesms

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

// Mimo AI (Meta-AI-style assistant). No API key in the app or repo:
// replies come only from the BaatCheet server, where the key stays.
object MimoEntry {
  fun attach(activity: Activity) {
    val root = activity.window.decorView as? ViewGroup ?: return
    if (root.findViewWithTag<View>("mimo_entry") != null) return
    val button = Button(activity).apply {
      tag = "mimo_entry"
      text = "\u2726 Mimo AI"
      setTextColor(Color.WHITE)
      textSize = 15f
      background = GradientDrawable().apply {
        cornerRadius = 60f
        setColor(Color.parseColor("#2C6BED"))
      }
      setPadding(36, 18, 36, 18)
      setOnClickListener { activity.startActivity(Intent(activity, MimoActivity::class.java)) }
    }
    val params = FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,
      ViewGroup.LayoutParams.WRAP_CONTENT,
      Gravity.BOTTOM or Gravity.START
    )
    params.setMargins(36, 0, 0, 210)
    root.post { root.addView(button, params) }
  }
}

class MimoActivity : Activity() {
  private lateinit var messages: LinearLayout
  private lateinit var scroll: ScrollView
  private lateinit var input: EditText
  private val history = JSONArray()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setBackgroundColor(Color.WHITE)
    }
    root.addView(TextView(this).apply {
      text = "\u2726 Mimo AI"
      textSize = 22f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#1B1B3A"))
      setPadding(40, 48, 40, 8)
    })
    root.addView(TextView(this).apply {
      text = "Ask Mimo anything"
      textSize = 14f
      setTextColor(Color.GRAY)
      setPadding(40, 0, 40, 16)
    })
    scroll = ScrollView(this)
    messages = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(32, 16, 32, 16)
    }
    scroll.addView(messages)
    root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("Ek kahani sunao", "Homework me madad karo", "Aaj ka plan banao", "Ek joke sunao").forEach { chip ->
      chips.addView(Button(this).apply {
        text = chip
        textSize = 12f
        setOnClickListener { send(chip) }
      })
    }
    root.addView(HorizontalScrollView(this).apply { addView(chips) })
    val bar = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(24, 8, 24, 32)
    }
    input = EditText(this).apply { hint = "Message Mimo AI..." }
    bar.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    bar.addView(Button(this).apply {
      text = "Send"
      setOnClickListener {
        val text = input.text.toString().trim()
        if (text.isNotEmpty()) {
          input.setText("")
          send(text)
        }
      }
    })
    root.addView(bar)
    setContentView(root)
    addBubble("Hi! Main Mimo AI hoon. Kuch bhi poochho.", false)
  }

  private fun addBubble(text: String, mine: Boolean) {
    val bubble = TextView(this).apply {
      this.text = text
      textSize = 16f
      setPadding(32, 20, 32, 20)
      setTextColor(if (mine) Color.WHITE else Color.parseColor("#1B1B3A"))
      background = GradientDrawable().apply {
        cornerRadius = 36f
        setColor(Color.parseColor(if (mine) "#2C6BED" else "#EEF1F8"))
      }
    }
    val params = LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,
      ViewGroup.LayoutParams.WRAP_CONTENT
    )
    params.gravity = if (mine) Gravity.END else Gravity.START
    params.setMargins(0, 8, 0, 8)
    messages.addView(bubble, params)
    scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
  }

  private fun send(text: String) {
    addBubble(text, true)
    history.put(JSONObject().put("role", "user").put("content", text))
    val typing = TextView(this).apply {
      this.text = "Mimo soch raha hai..."
      setTextColor(Color.GRAY)
      setPadding(32, 12, 32, 12)
    }
    messages.addView(typing)
    Thread {
      var reply: String? = null
      var notReady = false
      try {
        val conn = URL("https://baatcheetserver.pythonanywhere.com/api/mimo/chat")
          .openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 30000
        conn.readTimeout = 60000
        conn.setRequestProperty("Content-Type", "application/json")
        val payload = JSONObject().put("messages", history).toString()
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.readText() ?: ""
        if (code == 503 || code == 404) {
          notReady = true
        } else if (code in 200..299) {
          reply = JSONObject(body).optString("reply")
        }
      } catch (e: Exception) {
        // Handled below with an honest message, never a fake reply.
      }
      runOnUiThread {
        messages.removeView(typing)
        when {
          notReady -> addBubble("AI abhi taiyaar ho raha hai. Thodi der baad phir try karo.", false)
          !reply.isNullOrBlank() -> {
            history.put(JSONObject().put("role", "assistant").put("content", reply))
            addBubble(reply, false)
          }
          else -> addBubble("AI se abhi jawab nahi mil paya. Internet check karke phir try karo.", false)
        }
      }
    }.start()
  }
}
