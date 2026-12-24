package com.example.myaigf

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val textView = TextView(this).apply {
            text = "My AI GF App is ready!"
            textSize = 24f
            setPadding(50, 100, 50, 50)
        }
        setContentView(textView)
    }
}
