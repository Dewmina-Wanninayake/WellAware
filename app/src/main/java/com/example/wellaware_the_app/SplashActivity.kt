package com.example.wellaware_the_app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.example.wellaware_the_app.MainActivity
import com.example.wellaware_the_app.R


class SplashActivity : AppCompatActivity() {

    private val SPLASH_DURATION: Long = 2500 // 2.5 seconds

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({

            val intent = Intent(this, MainActivity::class.java)

            startActivity(intent)

            finish()
        }, SPLASH_DURATION)
    }
}

