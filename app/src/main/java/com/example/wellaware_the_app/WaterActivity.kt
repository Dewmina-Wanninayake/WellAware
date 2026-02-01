package com.example.wellaware_the_app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlin.math.roundToInt

class WaterActivity : AppCompatActivity() {

    // Declare views
    private lateinit var waterBottleView: WaterBottleView
    private lateinit var tvPercentage: TextView
    private lateinit var etMlAmount: EditText
    private lateinit var btnPlus: Button
    private lateinit var btnMinus: Button
    private lateinit var tvTotalConsumption: TextView

    // Constants for the tracker
    private val DAILY_GOAL_ML = 6000
    private val MAX_HARD_CAP_ML = 6000

    private var currentIntakeMl = 0
    private val DEFAULT_STEP_SIZE_ML = 250

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_water)

        // Handle system insets for edge-to-edge compatibility
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.water_activity_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // 1. Initialize views
        waterBottleView = findViewById(R.id.waterBottleView)
        tvPercentage = findViewById(R.id.tv_percentage)
        etMlAmount = findViewById(R.id.et_ml_amount)
        btnPlus = findViewById(R.id.btn_plus)
        btnMinus = findViewById(R.id.btn_minus)
        tvTotalConsumption = findViewById(R.id.tv_total_consumption)


        setupNavigation()


        currentIntakeMl = (MainActivity.waterProgressPercentage * DAILY_GOAL_ML / 100)
            .coerceIn(0, MAX_HARD_CAP_ML)

        etMlAmount.setText(DEFAULT_STEP_SIZE_ML.toString())
        updateUi()


        btnPlus.setOnClickListener { changeConsumption(isAdding = true) }
        btnMinus.setOnClickListener { changeConsumption(isAdding = false) }


        etMlAmount.setOnClickListener {

            etMlAmount.requestFocus()

            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(etMlAmount, InputMethodManager.SHOW_IMPLICIT)
        }


        etMlAmount.setOnEditorActionListener { v, actionId, event ->
            // Additionally hide the keyboard here for good measure
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
            v.clearFocus()
            false
        }
    }


    private fun setupNavigation() {
        // 1. Profile/Settings Button (Top-Right Header)
        try {
            findViewById<ImageButton>(R.id.btn_profile).setOnClickListener {
                // Navigate to SettingsActivity
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) {
            Log.w("WaterActivity", "Profile button R.id.btn_profile not found.")
        }

        // 2. Bottom Navigation Links (Assuming R.id.bottom_navigation exists)
        try {
            val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
            // Note: We don't set a selected item here since this isn't a main navigation screen.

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
            Log.w("WaterActivity", "Bottom navigation R.id.bottom_navigation not found.")
        }
    }



    private fun getChangeAmount(): Int {
        val text = etMlAmount.text.toString().trim()
        return text.toIntOrNull()?.coerceAtLeast(1) ?: DEFAULT_STEP_SIZE_ML
    }


    private fun changeConsumption(isAdding: Boolean) {
        val amount = getChangeAmount()

        if (isAdding) {
            currentIntakeMl += amount
        } else {
            currentIntakeMl -= amount
        }

        currentIntakeMl = currentIntakeMl.coerceIn(0, MAX_HARD_CAP_ML)
        updateUi()
    }

    private fun updateUi() {
        // 1. Calculate the fill percentage (0.0 to 1.0)
        val percentage = currentIntakeMl.toFloat() / DAILY_GOAL_ML.toFloat()

        // The value displayed and saved (0-100)
        val percentageDisplay = (percentage * 100).roundToInt().coerceAtMost(100)

        // SAVE PROGRESS TO STATIC VARIABLE for the home screen
        MainActivity.waterProgressPercentage = percentageDisplay

        // 2. Update the Custom View (bottle fill)
        waterBottleView.fillPercentage = percentage.coerceAtMost(1.0f)

        // 3. Update the Percentage Text
        if (currentIntakeMl > 0) {
            tvPercentage.visibility = View.VISIBLE
            tvPercentage.text = "$percentageDisplay%"
        } else {
            tvPercentage.visibility = View.INVISIBLE
        }

        // 4. Update the Total Consumption Display
        val liters = currentIntakeMl / 1000.0
        tvTotalConsumption.text = "Total: $currentIntakeMl ml (${String.format("%.2f", liters)} L)"

        // 5. Manage button state
        btnPlus.isEnabled = currentIntakeMl < MAX_HARD_CAP_ML
        btnMinus.isEnabled = currentIntakeMl > 0
    }
}