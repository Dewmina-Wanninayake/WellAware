package com.example.wellaware_the_app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.util.Log
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import java.util.Calendar
import android.annotation.SuppressLint

class StepCounterActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var stepSensor: Sensor? = null

    // ⭐️ LOCATION TRACKING VARIABLES ⭐️
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationRequest: LocationRequest
    private lateinit var locationCallback: LocationCallback
    // ------------------------------------

    // UI elements
    private lateinit var tvStepsCount: TextView
    private lateinit var btnResetSteps: Button

    // Data tracking variables
    private var totalStepsSinceReboot = 0f
    private var initialStepsAtStart = 0f
    private var stepsToday = 0f

    // Constants for SharedPreferences
    private val PREFS_NAME = "StepCounterPrefs"
    private val KEY_INITIAL_STEPS = "initialStepsKey"
    private val KEY_LAST_RESET_DAY = "lastResetDayKey"
    private val KEY_STEPS_TODAY = "stepsTodayKey"

    // ⭐️ NEW: Required for multiple permission requests ⭐️
    private val REQUIRED_PERMISSIONS = arrayOf(
        Manifest.permission.ACTIVITY_RECOGNITION,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    // ⭐️ MODIFIED: Activity Result Launcher for multiple permission request ⭐️
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val grantedActivity = permissions[Manifest.permission.ACTIVITY_RECOGNITION] ?: false
        val grantedLocation = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false

        if (grantedActivity) {
            startStepCounter()
        } else {
            Toast.makeText(this, "Activity Recognition permission denied. Step counting cannot start.", Toast.LENGTH_LONG).show()
        }

        if (grantedLocation) {
            Log.d("StepCounterActivity", "Location permission granted. Starting movement tracking.")
            // Initialize and start location tracking immediately if granted
            startLocationTracking()
        } else {
            Log.d("StepCounterActivity", "Location permission denied. Advanced tracking unavailable.")
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_step_counter)

        // 1. Initialize UI
        tvStepsCount = findViewById(R.id.tv_steps_count)
        btnResetSteps = findViewById(R.id.btn_reset_steps)

        // ⭐️ 1.5. Setup Navigation ⭐️
        setupNavigation()

        // 2. Setup Sensor Manager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

        // ⭐️ 2.5. Setup Location Client ⭐️
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        setupLocationCallback()


        // 3. Load saved data and check for daily reset
        loadStepData()
        checkForDailyReset()

        // 4. Setup Reset Button
        btnResetSteps.setOnClickListener {
            resetStepCounter()
        }

        // Apply window insets (Assuming R.id.step_counter_activity_root is the root ID)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step_counter_activity_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // 5. Check sensor availability and request permission
        if (stepSensor == null) {
            Toast.makeText(this, "Step Counter Sensor not available on this device.", Toast.LENGTH_LONG).show()
            tvStepsCount.text = "N/A"
            // We still request location for movement detection even if step sensor is missing
            requestPermissions()
        } else {
            requestPermissions()
        }
    }

    // -----------------------------------------------------------------------------------
    // LOCATION TRACKING IMPLEMENTATION
    // -----------------------------------------------------------------------------------

    private fun setupLocationCallback() {
        // Use Builder for modern LocationRequest setup
        locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000) // Update every 10 seconds
            .setMinUpdateIntervalMillis(5000) // Minimum time between updates 5 seconds
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    // This section runs every time a new location is detected (every 5-10 seconds)
                    Log.d("StepCounterActivity", "Location Update: Lat=${location.latitude}, Lon=${location.longitude}, Speed=${location.speed} m/s")

                    // Location logic for step estimation would go here
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationTracking() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                mainLooper // Use the main thread looper
            ).addOnFailureListener { e ->
                Log.e("StepCounterActivity", "Error requesting location updates: ${e.message}")
            }
            Log.i("StepCounterActivity", "Location tracking started.")
        } else {
            Log.w("StepCounterActivity", "Cannot start location tracking: Permission not granted.")
        }
    }

    private fun stopLocationTracking() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        Log.i("StepCounterActivity", "Location tracking stopped.")
    }


    // -----------------------------------------------------------------------------------
    // NAVIGATION AND PERMISSIONS (Kept the same)
    // -----------------------------------------------------------------------------------

    /**
     * Initializes the toolbar and bottom navigation buttons.
     */
    private fun setupNavigation() {
        // 1. Profile/Settings Button (Top-Right Header)
        try {
            findViewById<ImageButton>(R.id.btn_profile).setOnClickListener {
                // Navigate to SettingsActivity
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) {
            Log.w("StepCounterActivity", "Profile button R.id.btn_profile not found.")
        }

        // 2. Bottom Navigation Links (Assuming R.id.bottom_navigation exists)
        try {
            val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
            // Note: We don't set a selected item here as this may not be a primary navigation page.

            bottomNav.setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_home -> {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish() // Close this activity
                        true
                    }
                    R.id.nav_analysis -> {
                        startActivity(Intent(this, AnalysisActivity::class.java))
                        finish() // Close this activity
                        true
                    }
                    R.id.nav_mood -> {
                        // Assuming MoodJournalActivity exists
                        startActivity(Intent(this, MoodJournalActivity::class.java))
                        finish() // Close this activity
                        true
                    }
                    R.id.nav_settings -> {
                        startActivity(Intent(this, SettingsActivity::class.java))
                        finish() // Close this activity
                        true
                    }
                    else -> false
                }
            }
        } catch (e: Exception) {
            Log.w("StepCounterActivity", "Bottom navigation R.id.bottom_navigation not found.")
        }
    }

    // ⭐️ MODIFIED: Permission Request Logic to handle multiple permissions ⭐️
    private fun requestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        // Check for Activity Recognition (Q and above)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.ACTIVITY_RECOGNITION)
            }
        }

        // Check for Fine Location
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            // All necessary permissions are already granted
            startStepCounter()
            startLocationTracking() // Start location if permission is already granted
        }
    }

    private fun startStepCounter() {
        if (stepSensor != null) {
            // Sensor is available and permission is granted/not required, register listener
            sensorManager.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_UI)
        }
    }


    // -----------------------------------------------------------------------------------
    // SENSOR LIFECYCLE
    // -----------------------------------------------------------------------------------

    override fun onResume() {
        super.onResume()
        // Re-check permissions on resume to decide whether to start the sensor
        val activityPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

        val locationPermissionGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED


        if (stepSensor != null && activityPermissionGranted) {
            startStepCounter()
        }

        if (locationPermissionGranted) {
            startLocationTracking()
        }
    }

    override fun onPause() {
        super.onPause()
        if (stepSensor != null) {
            sensorManager.unregisterListener(this)
        }
        stopLocationTracking() // ⭐️ STOP LOCATION TRACKING ⭐️
    }

    // -----------------------------------------------------------------------------------
    // SENSOR IMPLEMENTATION (FIXES APPLIED HERE)
    // -----------------------------------------------------------------------------------

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) {
            // 1. The value is the total number of steps since the last system boot.
            totalStepsSinceReboot = event.values[0]

            if (initialStepsAtStart == 0f) {
                // 2. First read after loading data or first run ever (or manual reset)
                // Set the initial baseline using the current reboot count minus any previously saved steps today.
                initialStepsAtStart = totalStepsSinceReboot - stepsToday
                saveStepData() // Save the new initial baseline
                Log.i("StepCounterActivity", "✅ Step Sensor Initialized. Baseline set to $initialStepsAtStart, Resuming Steps: $stepsToday")
            }

            // 3. Calculate current steps by subtracting the fixed baseline
            val currentSteps = totalStepsSinceReboot - initialStepsAtStart

            // ⭐️ FIX: Safety Check and Update ⭐️
            // Only update stepsToday if the new count is greater than the old count.
            if (currentSteps >= stepsToday) {
                stepsToday = currentSteps
                tvStepsCount.text = stepsToday.toInt().toString()
                saveStepData()
                Log.d("StepCounterActivity", "Step Update: Total: $totalStepsSinceReboot, Today: ${stepsToday.toInt()}")
            } else {
                // This might happen if the sensor slightly readjusts its reading.
                Log.w("StepCounterActivity", "Ignoring step decrease: Current $currentSteps < Saved $stepsToday")
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not used, but required by SensorEventListener interface
    }

    // -----------------------------------------------------------------------------------
    // DATA PERSISTENCE AND RESET LOGIC (Kept the same)
    // -----------------------------------------------------------------------------------

    private fun saveStepData() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putFloat(KEY_INITIAL_STEPS, initialStepsAtStart)
            putFloat(KEY_STEPS_TODAY, stepsToday)
            putLong(KEY_LAST_RESET_DAY, getTodayDayOfYear())
            apply()
        }
    }

    private fun loadStepData() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        initialStepsAtStart = prefs.getFloat(KEY_INITIAL_STEPS, 0f)
        stepsToday = prefs.getFloat(KEY_STEPS_TODAY, 0f)

        // Update UI with loaded data immediately
        tvStepsCount.text = stepsToday.toInt().toString()
    }

    private fun getTodayDayOfYear(): Long {
        return Calendar.getInstance().get(Calendar.DAY_OF_YEAR).toLong()
    }

    private fun checkForDailyReset() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastResetDay = prefs.getLong(KEY_LAST_RESET_DAY, 0L)
        val currentDay = getTodayDayOfYear()

        if (lastResetDay != currentDay) {
            // If the last recorded day is different from today, reset the counter
            Toast.makeText(this, "Daily step counter reset!", Toast.LENGTH_SHORT).show()

            // This method sets the baseline to the current total steps
            performReset(currentDay)
        }
    }

    private fun resetStepCounter() {
        // Manual reset triggered by button
        Toast.makeText(this, "Step counter manually reset.", Toast.LENGTH_SHORT).show()

        // Use the current day as the "last reset" day
        performReset(getTodayDayOfYear())
    }

    private fun performReset(dayToSet: Long) {
        // Reset the steps, but update the initialStepsAtStart baseline when onSensorChanged runs next.
        stepsToday = 0f

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            // Set to 0 to force recalculation in onSensorChanged
            putFloat(KEY_INITIAL_STEPS, 0f)
            putFloat(KEY_STEPS_TODAY, 0f)
            putLong(KEY_LAST_RESET_DAY, dayToSet)
            apply()
        }

        // Update the UI
        tvStepsCount.text = "0"

        // Force the initialStepsAtStart to be recalculated next time the sensor reports data
        initialStepsAtStart = 0f
    }
}