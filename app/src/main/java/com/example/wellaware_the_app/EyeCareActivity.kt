package com.example.wellaware_the_app

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.switchmaterial.SwitchMaterial
import java.util.Calendar
import java.util.concurrent.TimeUnit

class EyeCareActivity : AppCompatActivity() {

    private lateinit var tvScreenOnTime: TextView
    private lateinit var etNotificationMinutes: EditText
    private lateinit var switchAndroidEyeCare: SwitchMaterial
    private lateinit var switchAutomaticNotification: SwitchMaterial
    private lateinit var btnMinus: Button
    private lateinit var btnPlus: Button

    // SharedPreferences variable and keys
    private lateinit var sharedPreferences: SharedPreferences
    private val PREFS_NAME = "EyeCarePrefs"
    private val KEY_ANDROID_EYE_CARE = "android_eye_care_switch"
    private val KEY_AUTOMATIC_NOTIFICATION = "automatic_notification_switch"
    private val KEY_NOTIFICATION_INTERVAL = "notification_interval"

    // KEYS FOR PERSISTENCE
    private val KEY_SCREEN_ON_TIME = "screen_on_time_seconds"
    private val KEY_LAST_DAY = "last_saved_day_of_year"

    private val KEY_FOREGROUND_TIMESTAMP = "foreground_timestamp"



    private val handler = Handler(Looper.getMainLooper())
    private var screenOnTime: Long = 0 // Stored in seconds

    // Notification interval (Stored in minutes, starts at 60 minutes)
    private var notificationIntervalMinutes: Int = 60

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_eye_care)

        // Initialize SharedPreferences
        sharedPreferences = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.eye_care_activity_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Initialize Views
        tvScreenOnTime = findViewById(R.id.tv_screen_on_time)
        etNotificationMinutes = findViewById(R.id.et_notification_minutes)
        switchAndroidEyeCare = findViewById(R.id.switch_android_eye_care)
        switchAutomaticNotification = findViewById(R.id.switch_automatic_notification)
        btnMinus = findViewById(R.id.btn_minus)
        btnPlus = findViewById(R.id.btn_plus)

        // NAVIGATION setup (Profile and BottomNav remains the same)
        try {
            findViewById<ImageButton>(R.id.btn_profile)?.setOnClickListener {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) { /* ignored */ }

        try {
            findViewById<BottomNavigationView>(R.id.bottom_navigation)?.setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_home -> { startActivity(Intent(this, MainActivity::class.java)); finish(); true }
                    R.id.nav_analysis -> { startActivity(Intent(this, AnalysisActivity::class.java)); finish(); true }
                    R.id.nav_mood -> { startActivity(Intent(this, MoodJournalActivity::class.java)); finish(); true }
                    R.id.nav_settings -> { startActivity(Intent(this, SettingsActivity::class.java)); finish(); true }
                    else -> false
                }
            }
        } catch (e: Exception) { /* ignored */ }


        // LOAD SAVED DATA & CHECK RESET
        loadSavedData()
        checkForDailyReset()

        // Update UI with loaded time
        updateScreenOnTimeDisplay()

        // 2. Turn on Android's eye care
        switchAndroidEyeCare.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                try {
                    val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS)
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(this, "Cannot open display settings directly.", Toast.LENGTH_SHORT).show()
                }
            }
            saveSwitchState(KEY_ANDROID_EYE_CARE, isChecked)
            updateProgressBar()
        }

        // 3. Automatic Notification
        switchAutomaticNotification.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    if (!notificationManager.areNotificationsEnabled()) {
                        Toast.makeText(this, "Please enable notifications for reminders.", Toast.LENGTH_LONG).show()
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                            data = Uri.fromParts("package", packageName, null)
                        }
                        startActivity(intent)
                    }
                }
                Toast.makeText(this, "Eye break notifications activated every ${notificationIntervalMinutes} min.", Toast.LENGTH_SHORT).show()
                // TODO: Implement the actual repeating notification logic here
            } else {
                Toast.makeText(this, "Eye break notifications deactivated.", Toast.LENGTH_SHORT).show()
                // TODO: Cancel any scheduled repeating notifications here
            }
            saveSwitchState(KEY_AUTOMATIC_NOTIFICATION, isChecked)
            updateProgressBar()
        }

        // 4. Time for notifications interface
        updateNotificationTimeDisplay() // Update EditText with the loaded value

        btnMinus.setOnClickListener { changeNotificationTime(-5) }
        btnPlus.setOnClickListener { changeNotificationTime(5) }

        // Initial Progress Update
        updateProgressBar()
    }

    private fun getTodayDayOfYear(): Int {
        return Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    }

    private fun checkForDailyReset() {
        val lastDay = sharedPreferences.getInt(KEY_LAST_DAY, -1)
        val currentDay = getTodayDayOfYear()

        if (lastDay != currentDay) {
            // New day, reset the screen time
            screenOnTime = 0

            // Reset the saved time and update the last day
            sharedPreferences.edit().apply {
                putLong(KEY_SCREEN_ON_TIME, 0L)
                putInt(KEY_LAST_DAY, currentDay)
                apply()
            }
            Toast.makeText(this, "Daily screen time reset.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSavedData() {
        // Load switch states (default is false)
        switchAndroidEyeCare.isChecked = sharedPreferences.getBoolean(KEY_ANDROID_EYE_CARE, false)
        switchAutomaticNotification.isChecked = sharedPreferences.getBoolean(KEY_AUTOMATIC_NOTIFICATION, false)

        // Load interval (default is 60 minutes)
        notificationIntervalMinutes = sharedPreferences.getInt(KEY_NOTIFICATION_INTERVAL, 60)

        // Load screen on time (default is 0)
        screenOnTime = sharedPreferences.getLong(KEY_SCREEN_ON_TIME, 0L)
    }

    private fun saveScreenOnTime() {
        // Saves the current screenOnTime and the current day
        sharedPreferences.edit().apply {
            putLong(KEY_SCREEN_ON_TIME, screenOnTime)
            putInt(KEY_LAST_DAY, getTodayDayOfYear())
            // Save the current time when pausing (used in onResume)
            putLong(KEY_FOREGROUND_TIMESTAMP, System.currentTimeMillis())
            apply()
        }
    }

    private fun saveSwitchState(key: String, isChecked: Boolean) {
        sharedPreferences.edit().putBoolean(key, isChecked).apply()
    }

    private fun saveNotificationInterval(interval: Int) {
        sharedPreferences.edit().putInt(KEY_NOTIFICATION_INTERVAL, interval).apply()
    }

    private fun updateProgressBar() {
        var progress = 0
        if (switchAndroidEyeCare.isChecked) {
            progress += 50
        }
        if (switchAutomaticNotification.isChecked) {
            progress += 50
        }
        MainActivity.featureAdapter?.updateEyeCareProgress(progress)
    }

    private fun updateNotificationTimeDisplay() {
        etNotificationMinutes.setText(notificationIntervalMinutes.toString())
    }

    private fun changeNotificationTime(delta: Int) {
        val currentText = etNotificationMinutes.text.toString()
        val currentValue = currentText.toIntOrNull() ?: notificationIntervalMinutes

        val newTime = currentValue + delta

        if (newTime in 5..120) { // Set reasonable bounds
            notificationIntervalMinutes = newTime
            updateNotificationTimeDisplay()
            saveNotificationInterval(notificationIntervalMinutes)
        } else {
            Toast.makeText(this, "Time must be between 5 minutes and 2 hours.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateScreenOnTimeDisplay() {
        val hours = TimeUnit.SECONDS.toHours(screenOnTime)
        val minutes = TimeUnit.SECONDS.toMinutes(screenOnTime) - TimeUnit.HOURS.toMinutes(hours)
        val seconds = screenOnTime - TimeUnit.MINUTES.toSeconds(TimeUnit.SECONDS.toMinutes(screenOnTime))

        val timeString = String.format("Screen on time: %02d:%02d:%02d", hours, minutes, seconds)
        tvScreenOnTime.text = timeString
    }


    private fun startUiUpdateTimer() {
        // No longer calculates time, just updates the display every second
        val runnable = object : Runnable {
            override fun run() {
                // Since screenOnTime is updated onResume, we just increment it by 1 second
                // for real-time display, and rely on onPause/onResume for major updates.
                screenOnTime += 1
                updateScreenOnTimeDisplay()
                handler.postDelayed(this, 1000)
            }
        }
        handler.post(runnable)
    }


    override fun onPause() {
        super.onPause()
        // Stop the UI timer
        handler.removeCallbacksAndMessages(null)

        // ⭐️ Save the total accumulated time and the exact time of pause ⭐️
        saveScreenOnTime()
    }

    override fun onResume() {
        super.onResume()

        // 1. Check for a daily reset in case the app was backgrounded overnight
        checkForDailyReset()

        // 2. Calculate time spent in the background
        val pausedTime = sharedPreferences.getLong(KEY_FOREGROUND_TIMESTAMP, 0L)

        if (pausedTime > 0) {
            val elapsedMillis = System.currentTimeMillis() - pausedTime
            // Add elapsed time to the total, rounded down to the nearest second
            screenOnTime += elapsedMillis / 1000

            // Immediately update the UI with the corrected time
            updateScreenOnTimeDisplay()
        }

        // 3. Start the continuous 1-second UI update timer
        startUiUpdateTimer()

        // 4. Re-check/update the feature list progress when returning to the screen
        updateProgressBar()
    }
}