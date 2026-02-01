package com.example.wellaware_the_app

import android.content.Context
import android.content.Intent // ⭐️ ADDED: For Intent-based navigation
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.bottomnavigation.BottomNavigationView // ⭐️ ADDED: For Bottom Nav
import com.google.gson.Gson
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit



data class ReminderSettings(
    val id: String = "default",
    val interval: Int = 60, // in minutes
    val startTime: String = "08:00",
    val endTime: String = "22:00",
    val isEnabled: Boolean = false
)

data class UserSettings(
    val hydrationGoal: Int = 6000, // in ml
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val notificationsEnabled: Boolean = false,
    val theme: String = "dark"
)

private val REMINDER_INTERVALS = listOf(
    Pair("30 minutes", 30),
    Pair("1 hour", 60),
    Pair("1.5 hours", 90),
    Pair("2 hours", 120),
    Pair("3 hours", 180)
)

private val HYDRATION_GOALS = listOf(
    Pair("1.5L", 1500),
    Pair("2L", 2000),
    Pair("2.5L", 2500),
    Pair("3L", 3000),
    Pair("3.5L", 3500),
    Pair("6L", 6000)
)

// --- Activity Implementation ---

class SettingsActivity : AppCompatActivity() {

    private val PREFS_NAME = "AppStorage"
    private val KEY_USER_SETTINGS = "USER_SETTINGS_KEY"
    private lateinit var currentSettings: UserSettings

    // UI elements
    private lateinit var switchNotifications: Switch
    private lateinit var tvReminderSubtitle: TextView
    private lateinit var llReminderInterval: LinearLayout
    private lateinit var tvReminderIntervalSubtitle: TextView
    private lateinit var tvGoalSubtitle: TextView
    private lateinit var btnClearData: LinearLayout
    private lateinit var tvScheduledCount: TextView
    private lateinit var bottomNav: BottomNavigationView

    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        initializeViews()
        loadSettings()
        setupListeners()
    }

    private fun initializeViews() {
        // Find views based on the XML layout (R.layout.activity_settings)
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar_settings)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)

        // Navigation Initialization
        bottomNav = findViewById(R.id.bottom_navigation)
        // NOTE: If you have a back/menu button in the toolbar, initialize it here.

        // Notifications
        switchNotifications = findViewById(R.id.switch_hydration_reminders)
        tvReminderSubtitle = findViewById(R.id.tv_hydration_reminder_subtitle)
        llReminderInterval = findViewById(R.id.ll_reminder_interval)
        tvReminderIntervalSubtitle = findViewById(R.id.tv_reminder_interval_subtitle)
        tvScheduledCount = findViewById(R.id.tv_scheduled_count)

        // Hydration
        findViewById<LinearLayout>(R.id.ll_daily_goal).setOnClickListener { showGoalDialog() }
        tvGoalSubtitle = findViewById(R.id.tv_daily_goal_subtitle)

        // Data
        btnClearData = findViewById(R.id.ll_clear_all_data)
    }

    private fun setupListeners() {
        // 1. Core Settings Listeners
        switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            toggleNotifications(isChecked)
        }
        llReminderInterval.setOnClickListener {
            if (currentSettings.notificationsEnabled) {
                showReminderIntervalDialog()
            }
        }
        btnClearData.setOnClickListener {
            clearAllData()
        }


        bottomNav.selectedItemId = R.id.nav_settings // Highlight the settings tab

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_analysis -> {
                    startActivity(Intent(this, AnalysisActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_mood -> {
                    startActivity(Intent(this, MoodJournalActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_settings -> true // Already on this screen
                else -> false
            }
        }

    }



    private fun loadSettings() {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = sharedPrefs.getString(KEY_USER_SETTINGS, null)
        currentSettings = if (json != null) {
            Gson().fromJson(json, UserSettings::class.java)
        } else {
            UserSettings()
        }
        updateUI(currentSettings)
        checkScheduledNotifications()
    }

    private fun saveSettings(newSettings: UserSettings) {
        currentSettings = newSettings
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = Gson().toJson(newSettings)
        sharedPrefs.edit().putString(KEY_USER_SETTINGS, json).apply()
        updateUI(newSettings)
        Log.d("SettingsActivity", "Settings saved: $newSettings")
    }



    private fun updateUI(settings: UserSettings) {
        // 1. Notifications Switch
        switchNotifications.isChecked = settings.notificationsEnabled

        // 2. Hydration Reminder Status
        val statusText = if (settings.notificationsEnabled) {
            "Enabled • ${tvScheduledCount.text}"
        } else {
            "Disabled"
        }
        tvReminderSubtitle.text = statusText

        // 3. Reminder Interval
        llReminderInterval.visibility = if (settings.notificationsEnabled) View.VISIBLE else View.GONE
        tvReminderIntervalSubtitle.text = "Every ${settings.reminderSettings.interval} minutes"

        // 4. Daily Goal
        tvGoalSubtitle.text = "${settings.hydrationGoal}ml per day"

        // 5. Update tint color for trash icon
        // We use hardcoded logic (0xFFFF0000 is red) since your XML hardcoded #FF0000
        val trashIcon = btnClearData.findViewById<ImageView>(R.id.icon_clear_data)

        trashIcon?.setColorFilter(0xFFFF0000.toInt())
    }

    private fun checkScheduledNotifications() {
        scope.launch(Dispatchers.IO) {
            val count = getScheduledNotificationsCount()
            withContext(Dispatchers.Main) {
                tvScheduledCount.text = "$count scheduled"
                updateUI(currentSettings)
            }
        }
    }



    private fun toggleNotifications(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (enabled) {
                val hasPermission = requestNotificationPermissionsPlaceholder()
                if (!hasPermission) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@SettingsActivity, "Permission required. Please enable notifications in device settings.", Toast.LENGTH_LONG).show()
                        switchNotifications.isChecked = false
                    }
                    return@launch
                }
                scheduleHydrationReminderPlaceholder(
                    currentSettings.reminderSettings.interval,
                    currentSettings.reminderSettings.startTime.substringBefore(':').toInt(),
                    currentSettings.reminderSettings.endTime.substringBefore(':').toInt()
                )
            } else {
                cancelAllNotificationsPlaceholder()
            }

            val newSettings = currentSettings.copy(
                notificationsEnabled = enabled,
                reminderSettings = currentSettings.reminderSettings.copy(isEnabled = enabled)
            )
            withContext(Dispatchers.Main) {
                saveSettings(newSettings)
                checkScheduledNotifications()
            }
        }
    }

    private fun updateReminderInterval(interval: Int) {
        scope.launch(Dispatchers.IO) {
            val newSettings = currentSettings.copy(
                reminderSettings = currentSettings.reminderSettings.copy(interval = interval)
            )

            if (newSettings.notificationsEnabled) {
                scheduleHydrationReminderPlaceholder(
                    interval,
                    newSettings.reminderSettings.startTime.substringBefore(':').toInt(),
                    newSettings.reminderSettings.endTime.substringBefore(':').toInt()
                )
            }

            withContext(Dispatchers.Main) {
                saveSettings(newSettings)
                checkScheduledNotifications()
            }
        }
    }

    private fun updateHydrationGoal(goal: Int) {
        val newSettings = currentSettings.copy(hydrationGoal = goal)
        saveSettings(newSettings)
        Toast.makeText(this, "Daily goal set to ${goal / 1000.0}L", Toast.LENGTH_SHORT).show()
    }

    private fun clearAllData() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Clear All Data")
            .setMessage("This will delete all your data (habits, moods, and settings). This action cannot be undone.")
            .setPositiveButton("Clear All") { _, _ ->
                clearAllDataPlaceholder()
                Toast.makeText(this, "All data has been cleared.", Toast.LENGTH_LONG).show()
                saveSettings(UserSettings())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }


    private fun showReminderIntervalDialog() {
        val options = REMINDER_INTERVALS.map { it.first }.toTypedArray()
        val selectedIndex = REMINDER_INTERVALS.indexOfFirst { it.second == currentSettings.reminderSettings.interval }

        MaterialAlertDialogBuilder(this)
            .setTitle("Reminder Interval")
            .setSingleChoiceItems(options, selectedIndex) { dialog, which ->
                val intervalValue = REMINDER_INTERVALS[which].second
                updateReminderInterval(intervalValue)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showGoalDialog() {
        val options = HYDRATION_GOALS.map { it.first }.toTypedArray()
        val selectedIndex = HYDRATION_GOALS.indexOfFirst { it.second == currentSettings.hydrationGoal }

        MaterialAlertDialogBuilder(this)
            .setTitle("Daily Hydration Goal")
            .setSingleChoiceItems(options, selectedIndex) { dialog, which ->
                val goalValue = HYDRATION_GOALS[which].second
                updateHydrationGoal(goalValue)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }


    private fun requestNotificationPermissionsPlaceholder(): Boolean {
        return true
    }

    private fun scheduleHydrationReminderPlaceholder(interval: Int, startHour: Int, endHour: Int) {
        Log.d("SettingsActivity", "Scheduling reminders: $interval min, $startHour-$endHour hr")
        val durationHours = endHour - startHour
        val numNotifications = TimeUnit.HOURS.toMinutes(durationHours.toLong()) / interval
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("MOCK_NOTIFICATION_COUNT", numNotifications.toInt())
            .apply()
    }

    private fun cancelAllNotificationsPlaceholder() {
        Log.d("SettingsActivity", "Cancelling all reminders")
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("MOCK_NOTIFICATION_COUNT", 0)
            .apply()
    }

    private fun getScheduledNotificationsCount(): Int {
        return getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("MOCK_NOTIFICATION_COUNT", 0)
    }

    private fun clearAllDataPlaceholder() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        getSharedPreferences("OverallDailyProgressPrefs", Context.MODE_PRIVATE).edit().clear().apply()
        getSharedPreferences("MoodJournalPrefs", Context.MODE_PRIVATE).edit().clear().apply()
    }
}