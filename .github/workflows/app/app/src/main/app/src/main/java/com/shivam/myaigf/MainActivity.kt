package com.shivam.myaigf

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.*

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private lateinit var statusText: TextView
    private lateinit var chatText: TextView
    private lateinit var apiKeyInput: EditText
    private val client = OkHttpClient()
    private val speechRequestCode = 101
    private val micPermissionCode = 102

    private val systemPrompt = """
        Tum meri romantic, playful aur teasing girlfriend ho.
        Tum hamesha natural Hinglish mein baat karti ho.
        Chhote, cute aur human-like replies do jaise call par baat ho rahi ho.
        Kabhi bhi ye mat kaho ki tum ek AI model ho.
    """.trimIndent()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)
        val prefs = getSharedPreferences("my_ai_gf", Context.MODE_PRIVATE)

        // Dark Obsidian UI
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D0F14"))
            setPadding(48, 80, 48, 48)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "My AI GF"
            textSize = 26f
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = Typeface.DEFAULT_BOLD
        }
        layout.addView(title)

        apiKeyInput = EditText(this).apply {
            hint = "Yahan apni Gemini API Key paste karo"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(32, 24, 32, 24)
            setText(prefs.getString("gemini_key", ""))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 40, 0, 16) }
        }
        layout.addView(apiKeyInput)

        val saveBtn = Button(this).apply {
            text = "Save API Key"
            setBackgroundColor(Color.parseColor("#3B82F6"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val key = apiKeyInput.text.toString().trim()
                prefs.edit().putString("gemini_key", key).apply()
                Toast.makeText(this@MainActivity, "API Key Saved!", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(saveBtn)

        statusText = TextView(this).apply {
            text = "Bolo na... main sun rahi hoon 💕"
            textSize = 15f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 50, 0, 20) }
        }
        layout.addView(statusText)

        chatText = TextView(this).apply {
            text = ""
            textSize = 17f
            setTextColor(Color.parseColor("#F8FAFC"))
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        layout.addView(chatText)

        val micBtn = Button(this).apply {
            text = "🎤  Tap to Speak"
            textSize = 18f
            setBackgroundColor(Color.parseColor("#EC4899"))
            setTextColor(Color.WHITE)
            setPadding(48, 36, 48, 36)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 24, 0, 24) }
            setOnClickListener { startListening() }
        }
        layout.addView(micBtn)

        setContentView(layout)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale("hi", "IN")
            tts.setPitch(1.1f)
            tts.setSpeechRate(0.95f)
        }
    }

    private fun startListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                micPermissionCode
            )
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Kuch kaho na...")
        }
        try {
            startActivityForResult(intent, speechRequestCode)
        } catch (e: Exception) {
            statusText.text = "Mic error: ${e.message}"
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == speechRequestCode && resultCode == RESULT_OK) {
            val result = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val userText = result?.get(0) ?: return
            statusText.text = "Tum: $userText"
            askGemini(userText)
        }
    }

    private fun askGemini(userMessage: String) {
        val prefs = getSharedPreferences("my_ai_gf", Context.MODE_PRIVATE)
        val apiKey = prefs.getString("gemini_key", "")?.trim() ?: ""
        if (apiKey.isEmpty()) {
            statusText.text = "Pehle upar Gemini API Key paste karke Save karo!"
            return
        }

        chatText.text = "Soch rahi hoon..."

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$apiKey"

        val jsonBody = JSONObject().apply {
            put("system_instruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
            }))
        }

        val body = jsonBody.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).post(body).build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    chatText.text = "Network error: ${e.message}"
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val respStr = response.body?.string() ?: ""
                runOnUiThread {
                    try {
                        val json = JSONObject(respStr)
                        val reply = json.getJSONArray("candidates")
                            .getJSONObject(0)
                            .getJSONObject("content")
                            .getJSONArray("parts")
                            .getJSONObject(0)
                            .getString("text")
                        chatText.text = reply
                        tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, null)
                    } catch (e: Exception) {
                        chatText.text = "Error: Check API key ya internet."
                    }
                }
            }
        })
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }
}
