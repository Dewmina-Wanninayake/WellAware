package com.example.wellaware_the_app

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent // ⭐️ ADDED: For Intent-based navigation
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.ImageButton // ⭐️ ADDED: For button initialization
import android.widget.TextView
import androidx.activity.addCallback // ⭐️ ADDED: For custom back behavior
import androidx.appcompat.app.AppCompatActivity
import com.example.wellaware_the_app.MainActivity.Companion.sleepProgressPercentage
// NOTE: I'm assuming you have BottomNavigationView in your build.gradle
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SleepActivity : AppCompatActivity() {

    private lateinit var etSleepStartTime: EditText
    private lateinit var etSleepEndTime: EditText
    private lateinit var tvOverallSleepQualityValue: TextView
    private lateinit var tvSleepDurationDisplay: TextView

    // Data persistence keys
    private val PREFS_NAME = "SleepPrefs"
    private val KEY_START_TIME = "sleepStartTime"
    private val KEY_END_TIME = "sleepEndTime"
    private val KEY_LAST_SAVE_DATE = "lastSaveDate"
    private lateinit var sharedPrefs: SharedPreferences

    // Ideal sleep duration (8 hours = 480 minutes)
    private val IDEAL_SLEEP_MINUTES = 480

    // Define formats: 24-hour for storage/calculation, 12-hour for display
    private val STORAGE_FORMAT = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val DISPLAY_FORMAT_12HR = SimpleDateFormat("h:mm a", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sleep)


        sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)


        etSleepStartTime = findViewById(R.id.et_sleep_start_time)
        etSleepEndTime = findViewById(R.id.et_sleep_end_time)
        tvOverallSleepQualityValue = findViewById(R.id.tv_overall_sleep_quality_value)
        tvSleepDurationDisplay = findViewById(R.id.tv_sleep_duration_display)


        setupNavigation()


        checkAndResetData()
        loadSleepData()


        etSleepStartTime.setOnClickListener { showTimePicker(true) }
        etSleepEndTime.setOnClickListener { showTimePicker(false) }


        onBackPressedDispatcher.addCallback(this) {
            if (etSleepStartTime.text.isNotEmpty() && etSleepEndTime.text.isNotEmpty()) {
                calculateAndSaveSleepDuration() // Final calculation and progress update
            }
            finish()
        }
    }


    private fun setupNavigation() {

        try {
            findViewById<ImageButton>(R.id.btn_profile).setOnClickListener {
                // Navigate to SettingsActivity
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) {
            Log.w("SleepActivity", "Profile button R.id.btn_profile not found.")
        }


        try {
            val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)


            bottomNav.setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_home -> {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish() // Optional: Close this activity
                        true
                    }
                    R.id.nav_analysis -> {
                        startActivity(Intent(this, AnalysisActivity::class.java))
                        finish() // Optional: Close this activity
                        true
                    }
                    R.id.nav_mood -> {
                        // Assuming MoodJournalActivity exists
                        startActivity(Intent(this, MoodJournalActivity::class.java))
                        finish() // Optional: Close this activity
                        true
                    }
                    R.id.nav_settings -> {
                        startActivity(Intent(this, SettingsActivity::class.java))
                        finish() // Optional: Close this activity
                        true
                    }
                    else -> false
                }
            }
        } catch (e: Exception) {

            Log.w("SleepActivity", "Bottom navigation R.id.bottom_navigation not found.")
        }
    }

    private fun checkAndResetData() {
        val lastSaveDateString = sharedPrefs.getString(KEY_LAST_SAVE_DATE, null)
        val todayString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        if (lastSaveDateString != todayString) {
            Log.d("SleepActivity", "New day detected. Resetting sleep data.")
            // Reset saved data to empty and update the last save date
            with (sharedPrefs.edit()) {
                putString(KEY_START_TIME, "")
                putString(KEY_END_TIME, "")
                putString(KEY_LAST_SAVE_DATE, todayString)
                apply()
            }
            // Reset UI and Progress
            etSleepStartTime.setText("")
            etSleepEndTime.setText("")
            updateSleepUI(0, "No Data")
        }
    }


    private fun loadSleepData() {
        // Load time in HH:mm (24-hour format) for both
        val start24 = sharedPrefs.getString(KEY_START_TIME, "")
        val end24 = sharedPrefs.getString(KEY_END_TIME, "")

        // Set time for display: Both use 12hr display format
        etSleepStartTime.setText(convert24to12Hour(start24))
        etSleepEndTime.setText(convert24to12Hour(end24))

        // Recalculate if both fields have values
        if (start24!!.isNotEmpty() && end24!!.isNotEmpty()) {
            calculateAndSaveSleepDuration()
        } else {
            updateSleepUI(0, "No Data")
        }
    }


    private fun showTimePicker(isStart: Boolean) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        // Set to false to force 12-hour view with AM/PM toggle for BOTH start and end times
        val is24HourView = false

        val tpd = TimePickerDialog(this, { _, selectedHour, selectedMinute ->
            // 1. The time is always saved in 24-hour format for calculation consistency
            val time24Hour = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)

            // 2. Format the time for DISPLAY (12-hour format with AM/PM) for both fields
            val displayTime = convert24to12Hour(time24Hour)

            val targetEditText = if (isStart) etSleepStartTime else etSleepEndTime
            targetEditText.setText(displayTime)

            // Save the 24-hour time string
            val key = if (isStart) KEY_START_TIME else KEY_END_TIME
            sharedPrefs.edit().putString(key, time24Hour).apply()

            // Calculate only if both times are set
            if (etSleepStartTime.text.isNotEmpty() && etSleepEndTime.text.isNotEmpty()) {
                calculateAndSaveSleepDuration()
            }
        }, hour, minute, is24HourView) // <-- Now always 'false' for 12hr/AM-PM
        tpd.show()
    }

    /**
     * Helper function to convert 24-hour time string to 12-hour time string with AM/PM.
     */
    private fun convert24to12Hour(time24: String?): String {
        if (time24.isNullOrEmpty()) return ""
        return try {
            val date = STORAGE_FORMAT.parse(time24)
            DISPLAY_FORMAT_12HR.format(date!!)
        } catch (e: Exception) {
            time24 // return original if parsing fails
        }
    }

    private fun calculateAndSaveSleepDuration() {
        // We rely on the stored 24-hour format (HH:mm) for calculation
        val startText = sharedPrefs.getString(KEY_START_TIME, "") ?: return
        val endText = sharedPrefs.getString(KEY_END_TIME, "") ?: return

        val format = STORAGE_FORMAT
        val today = Calendar.getInstance()

        try {
            // Create Calendar objects representing today's date but with the user-selected time.
            val calStart = Calendar.getInstance().apply {
                time = format.parse(startText)!!
                // Set the year, month, and day to today's date to fix the multi-day jump issue
                set(Calendar.YEAR, today.get(Calendar.YEAR))
                set(Calendar.MONTH, today.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, today.get(Calendar.DAY_OF_MONTH))
            }

            val calEnd = Calendar.getInstance().apply {
                time = format.parse(endText)!!
                // Set the year, month, and day to today's date
                set(Calendar.YEAR, today.get(Calendar.YEAR))
                set(Calendar.MONTH, today.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, today.get(Calendar.DAY_OF_MONTH))
            }

            // If the sleep end time is numerically before the start time (e.g., 22:00 to 06:00),
            // it means the sleep crossed midnight. We add 24 hours to the end time.
            if (calEnd.timeInMillis < calStart.timeInMillis) {
                // Add 24 hours (1 day) to the end time
                calEnd.add(Calendar.HOUR_OF_DAY, 24)
            }

            val durationMillis = calEnd.timeInMillis - calStart.timeInMillis
            var durationMinutes = (durationMillis / (1000 * 60)).toInt()

            // Safety check: Cap duration at 24 hours (1440 minutes)
            if (durationMinutes > 1440 || durationMinutes < 0) {
                durationMinutes = 0
                Log.e("SleepActivity", "Calculated duration is invalid or exceeds 24 hours. Resetting to 0.")
            }

            val (quality, progress) = determineSleepQuality(durationMinutes)

            // Update UI with calculated duration and quality
            updateSleepUI(durationMinutes, quality)

            // Save the last successful calculation date
            val todayString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            sharedPrefs.edit().putString(KEY_LAST_SAVE_DATE, todayString).apply()

        } catch (e: Exception) {
            Log.e("SleepActivity", "Error calculating sleep duration: ${e.message}")
            updateSleepUI(0, "Error")
        }
    }


    private fun determineSleepQuality(durationMinutes: Int): Pair<String, Int> {
        val quality: String
        val progressPercent: Int

        // Logic based on 8 hours / 480 minutes ideal
        when {
            durationMinutes >= IDEAL_SLEEP_MINUTES - 30 && durationMinutes <= IDEAL_SLEEP_MINUTES + 90 -> { // 7.5 to 9.5 hrs
                quality = "Excellent"
                progressPercent = 100
            }
            durationMinutes >= IDEAL_SLEEP_MINUTES - 120 -> { // 6 to 7.5 hrs
                quality = "Good"
                // Scale from 50% to 90%
                progressPercent = 50 + ((durationMinutes - (IDEAL_SLEEP_MINUTES - 120)) * 40 / 90).coerceIn(0, 40)
            }
            durationMinutes >= IDEAL_SLEEP_MINUTES - 240 -> { // 4 to 6 hrs
                quality = "Fair"
                // Scale from 25% to 50%
                progressPercent = 25 + ((durationMinutes - (IDEAL_SLEEP_MINUTES - 240)) * 25 / 120).coerceIn(0, 25)
            }
            durationMinutes > 0 -> {
                quality = "Poor"
                progressPercent = 10
            }
            else -> {
                quality = "No Data"
                progressPercent = 0
            }
        }
        return Pair(quality, progressPercent)
    }


    private fun updateSleepUI(durationMinutes: Int, quality: String) {
        val durationHours = durationMinutes / 60
        val remainingMinutes = durationMinutes % 60
        val durationString = String.format(Locale.getDefault(), "%dh %dm", durationHours, remainingMinutes)

        val progressPercent = determineSleepQuality(durationMinutes).second


        sleepProgressPercentage = progressPercent

        tvSleepDurationDisplay.text = durationString
        tvSleepDurationDisplay.visibility = if (durationMinutes > 0) View.VISIBLE else View.INVISIBLE

        tvOverallSleepQualityValue.text = "$quality ($durationString)"
    }
}