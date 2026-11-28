package com.bufferclick.helloapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import android.widget.TextView
import android.graphics.Color

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val textView = TextView(this).apply {
            text = "hello"
            textSize = 48f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            gravity = android.view.Gravity.CENTER
        }
        
        setContentView(textView)
    }
}