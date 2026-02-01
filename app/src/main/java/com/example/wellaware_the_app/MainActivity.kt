package com.example.wellaware_the_app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity(), GestureDetector.OnGestureListener {

    private lateinit var gestureDetector: GestureDetector

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                Toast.makeText(this, "Notification permission granted.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Notifications are disabled. Please enable them in system settings.", Toast.LENGTH_LONG).show()
            }
        }

    companion object {
        var waterProgressPercentage: Int = 50
        var sleepProgressPercentage: Int = 0

        var totalActivities: Int = 0
        var completedActivities: Int = 0
        var featureAdapter: FeatureAdapter? = null


        private const val OVERALL_DAILY_PROGRESS_PREFS = "OverallDailyProgressPrefs"
        private const val TODAY_PROGRESS_KEY = "todayProgressPercentage"

        fun calculateActivityProgress(): Int {
            return if (totalActivities > 0) {
                ((completedActivities.toFloat() / totalActivities) * 100).toInt()
            } else {
                0
            }
        }


        fun calculateOverallDailyProgress(
            waterProgress: Int,
            sleepProgress: Int,
            fitnessProgress: Int,
            prescriptionProgress: Int
        ): Int {
            val allPercentages = listOf(
                waterProgress,
                calculateActivityProgress(),
                sleepProgress,
                fitnessProgress,
                prescriptionProgress
            )

            // Calculate average. Safely handles empty list
            return if (allPercentages.isNotEmpty()) {
                (allPercentages.sum().toFloat() / allPercentages.size).toInt()
            } else {
                0
            }
        }

        fun saveTodayProgress(context: Context, percentage: Int) {
            context.getSharedPreferences(OVERALL_DAILY_PROGRESS_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(TODAY_PROGRESS_KEY, percentage)
                .apply()
        }

        fun loadTodayProgress(context: Context): Int {
            return context.getSharedPreferences(OVERALL_DAILY_PROGRESS_PREFS, Context.MODE_PRIVATE)
                .getInt(TODAY_PROGRESS_KEY, 0)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        val rootView = findViewById<android.view.View>(R.id.main)

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }


        val profileButton = findViewById<ImageButton>(R.id.btn_profile)
        profileButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }


        gestureDetector = GestureDetector(this, this)
        rootView.setOnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)
        }

        checkNotificationPermission()

        // Load progresses
        val sharedPrefs = getSharedPreferences("FitnessPrefs", Context.MODE_PRIVATE)
        val fitnessProgressPercentage = sharedPrefs.getInt("fitnessProgressPercentage", 0)
        val mainPrefs = getSharedPreferences("MainProgressPrefs", Context.MODE_PRIVATE)
        val prescriptionProgressPercentage = mainPrefs.getInt("prescriptionProgressPercentage", 0)

        // AppFeature is now used implicitly from Models.kt
        val features = mutableListOf(
            AppFeature("Water Consumption", R.drawable.ic_water_consumption, waterProgressPercentage),
            AppFeature("Activity Calendar", R.drawable.ic_activity_calendar, calculateActivityProgress()),
            AppFeature("Eye Care", R.drawable.ic_eye_care, 0),
            AppFeature("Sleep", R.drawable.ic_sleep, sleepProgressPercentage),
            AppFeature("Fitness", R.drawable.ic_fitness, fitnessProgressPercentage),
            AppFeature("Prescriptions", R.drawable.ic_prescriptions, prescriptionProgressPercentage),
            AppFeature("Medical Documents", R.drawable.ic_medical_documents, 0),
            AppFeature("Step counter", R.drawable.ic_step_counter, 0),
            // ⭐️ NEW FEATURE: Mood Journal ⭐️
            AppFeature("Mood Journal", R.drawable.ic_mood, 0)
        )

        val recyclerView = findViewById<RecyclerView>(R.id.rv_features)

        val adapter = FeatureAdapter(features) { feature: AppFeature ->
            if (feature.name == "Water Consumption") {
                startActivity(Intent(this, WaterActivity::class.java))
            } else if (feature.name == "Activity Calendar") {
                startActivity(Intent(this, CalendarActivity::class.java))
            } else if (feature.name == "Eye Care") {
                startActivity(Intent(this, EyeCareActivity::class.java))
            } else if (feature.name == "Sleep") {
                startActivity(Intent(this, SleepActivity::class.java))
            } else if (feature.name == "Fitness") {
                startActivity(Intent(this, FitnessActivity::class.java))
            } else if (feature.name == "Prescriptions") {
                startActivity(Intent(this, PrescriptionActivity::class.java))
            }
            else if (feature.name == "Medical Documents") {
                startActivity(Intent(this, MedicalDocumentsActivity::class.java))
            }
            else if (feature.name == "Step counter") {
                startActivity(Intent(this, StepCounterActivity::class.java))
            }

            else if (feature.name == "Mood Journal") {
                startActivity(Intent(this, MoodJournalActivity::class.java))
            }
        }
        recyclerView.adapter = adapter
        featureAdapter = adapter

        val bottomNav = findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_navigation)
        bottomNav.selectedItemId = R.id.nav_home


        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {

                    true
                }
                R.id.nav_analysis -> {

                    startActivity(Intent(this, AnalysisActivity::class.java))
                    true
                }
                R.id.nav_mood -> {
                    startActivity(Intent(this, MoodJournalActivity::class.java))
                    true
                }
                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    true
                }
                else -> false
            }
        }

    }


    override fun onDown(e: MotionEvent): Boolean { return true }
    override fun onShowPress(e: MotionEvent) {}
    override fun onSingleTapUp(e: MotionEvent): Boolean { return false }
    override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean { return false }
    override fun onLongPress(e: MotionEvent) {}

    override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
        if (e1 == null) return false
        val SWIPE_THRESHOLD = 50
        val SWIPE_VELOCITY_THRESHOLD = 50
        val diffX = e2.x - e1.x
        val diffY = e2.y - e1.y

        if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
            if (diffX > 0) {
                Toast.makeText(this, "Swipe Right Detected", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Swipe Left Detected", Toast.LENGTH_SHORT).show()
            }
            return true
        }
        return false
    }


    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onResume() {
        super.onResume()

        // 1. Reload Fitness Progress
        val sharedPrefs = getSharedPreferences("FitnessPrefs", Context.MODE_PRIVATE)
        val fitnessProgressPercentage = sharedPrefs.getInt("fitnessProgressPercentage", 0)

        // 2. Reload Prescription Progress
        val mainPrefs = getSharedPreferences("MainProgressPrefs", Context.MODE_PRIVATE)
        val prescriptionProgressPercentage = mainPrefs.getInt("prescriptionProgressPercentage", 0)

        // 3. Reload Step Counter Progress (Not directly used in overall progress, but good to keep)
        val stepPrefs = getSharedPreferences("StepCounterPrefs", Context.MODE_PRIVATE)
        val stepsToday = stepPrefs.getFloat("stepsTodayKey", 0f)


        val overallProgress = calculateOverallDailyProgress(
            waterProgressPercentage,
            sleepProgressPercentage,
            fitnessProgressPercentage,
            prescriptionProgressPercentage
        )
        saveTodayProgress(this, overallProgress)


        // 5. Update FeatureAdapter with latest data
        featureAdapter?.updateWaterProgress(waterProgressPercentage)
        featureAdapter?.updateActivityProgress(calculateActivityProgress())
        featureAdapter?.updateSleepProgress(sleepProgressPercentage)
        featureAdapter?.updateFitnessProgress(fitnessProgressPercentage)
        featureAdapter?.updatePrescriptionProgress(prescriptionProgressPercentage)

        // featureAdapter?.updateStepCounterProgress(stepsToday.toInt()) // Example for Step Counter update
    }
}