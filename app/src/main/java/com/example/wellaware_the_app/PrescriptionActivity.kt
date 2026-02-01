package com.example.wellaware_the_app

import android.content.Context
import android.content.Intent // ⭐️ ADDED: For Intent-based navigation
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView // ⭐️ ADDED: For Bottom Nav
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken


data class Prescription(
    val id: Long = 0,
    val name: String,
    val dosage: String,
    val frequency: String,
    // Note: Gson might set this to null if the data is old/missing, which we handle in loadPrescriptions.
    var completionStatus: MutableList<Boolean>? = mutableListOf() // Using nullable type for safety with Gson
)

class PrescriptionActivity : AppCompatActivity() {

    // Data and Adapter
    private val prescriptionsList = mutableListOf<Prescription>()
    private lateinit var prescriptionAdapter: PrescriptionAdapter

    // List View Elements (State 1)
    private lateinit var rvPrescriptionsList: RecyclerView
    private lateinit var cvAddButton: CardView

    // Add Form Elements (State 2)
    private lateinit var clAddFormContainer: ConstraintLayout
    private lateinit var tvListTitle: TextView
    private lateinit var etMedicineName: EditText
    private lateinit var etDosage: EditText
    private lateinit var etFrequency: EditText
    private lateinit var cvSaveButton: CardView

    private lateinit var bottomNav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prescription)

        // 1. Initialize List View elements
        tvListTitle = findViewById(R.id.tv_list_title)
        rvPrescriptionsList = findViewById(R.id.rv_prescriptions_list)
        cvAddButton = findViewById(R.id.cv_add_prescription_button)

        // 2. Initialize Add Form elements
        clAddFormContainer = findViewById(R.id.cl_add_form_container)
        etMedicineName = findViewById(R.id.et_medicine_name)
        etDosage = findViewById(R.id.et_dosage)
        etFrequency = findViewById(R.id.et_frequency)
        cvSaveButton = findViewById(R.id.cv_save_prescription_button)

        // 3. Initialize Navigation element
        bottomNav = findViewById(R.id.bottom_navigation)

        // 4. Load existing data
        loadPrescriptions()

        // 5. Setup RecyclerView
        // NOTE: Assuming PrescriptionAdapter is defined elsewhere.
        prescriptionAdapter = PrescriptionAdapter(prescriptionsList)
        rvPrescriptionsList.layoutManager = LinearLayoutManager(this)
        rvPrescriptionsList.adapter = prescriptionAdapter

        // 6. Set click listeners
        cvAddButton.setOnClickListener {
            showAddForm()
        }

        cvSaveButton.setOnClickListener {
            saveNewPrescription()
        }

        bottomNav.selectedItemId = R.id.nav_home

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    // Start MainActivity and ensure the current activity is saved/finished
                    onPrescriptionStatusChanged() // Save data and progress before leaving
                    startActivity(Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    })
                    finish()
                    true
                }
                R.id.nav_analysis -> {
                    onPrescriptionStatusChanged() // Save data and progress before leaving
                    startActivity(Intent(this, AnalysisActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_mood -> {
                    onPrescriptionStatusChanged() // Save data and progress before leaving
                    startActivity(Intent(this, MoodJournalActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_settings -> {
                    onPrescriptionStatusChanged() // Save data and progress before leaving
                    startActivity(Intent(this, SettingsActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }


        // 8. Override Back Button Behavior for Guaranteed Save
        onBackPressedDispatcher.addCallback(this) {
            if (clAddFormContainer.visibility == View.VISIBLE) {
                // If the "Add Form" is visible, just close the form
                showListView()
            } else {
                // If on the main list view, save progress and finish the activity
                onPrescriptionStatusChanged() // This saves prescriptions and progress to MainProgressPrefs
                finish()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // We rely primarily on the dispatcher for the final save, but keep onPause as a fallback
        // for when the user navigates away using the Home button or app switcher.
        savePrescriptions()
    }

    private fun showAddForm() {
        tvListTitle.text = "Add New Prescription"
        rvPrescriptionsList.visibility = View.GONE
        cvAddButton.visibility = View.GONE
        clAddFormContainer.visibility = View.VISIBLE
    }

    private fun showListView() {
        tvListTitle.text = "Prescription"
        clAddFormContainer.visibility = View.GONE
        rvPrescriptionsList.visibility = View.VISIBLE
        cvAddButton.visibility = View.VISIBLE
    }

    private fun saveNewPrescription() {
        val name = etMedicineName.text.toString().trim()
        val dosage = etDosage.text.toString().trim()
        val frequency = etFrequency.text.toString().trim()

        if (name.isEmpty() || dosage.isEmpty() || frequency.isEmpty()) {
            Toast.makeText(this, "Please fill in all details.", Toast.LENGTH_SHORT).show()
            return
        }

        // Determine the number of doses per day from frequency string
        val numberRegex = "\\d+".toRegex()
        val match = numberRegex.find(frequency)
        val timesPerDay = match?.value?.toIntOrNull() ?: 1

        // 1. Create new Prescription object
        val newPrescription = Prescription(
            name = name,
            dosage = dosage,
            frequency = frequency,

            completionStatus = MutableList(timesPerDay) { false }
        )

        // 2. Add to list and update adapter
        // (Assuming prescriptionAdapter.addPrescription() is implemented and calls notifyDataSetChanged)
        prescriptionAdapter.addPrescription(newPrescription)

        // 3. Persist data (save to SharedPreferences) and update main progress
        onPrescriptionStatusChanged() // Calls savePrescriptions and updates Main progress

        // 4. Clear form fields
        etMedicineName.text.clear()
        etDosage.text.clear()
        etFrequency.text.clear()

        Toast.makeText(this, "$name added!", Toast.LENGTH_SHORT).show()

        // 5. Switch back to the list view
        showListView()
    }


    fun onPrescriptionStatusChanged() {
        // 1. Save all prescriptions to persist the newly checked/unchecked state
        savePrescriptions()

        // 2. Recalculate and save the overall progress percentage for MainActivity
        val progress = calculatePrescriptionsProgress()
        saveProgressToMain(progress)
    }

    private fun calculatePrescriptionsProgress(): Int {
        if (prescriptionsList.isEmpty()) return 0

        var totalDoses = 0
        var completedDoses = 0

        for (p in prescriptionsList) {
            // Use Elvis operator to safely treat a null list as an empty list (size 0)
            totalDoses += p.completionStatus?.size ?: 0
            completedDoses += p.completionStatus?.count { it } ?: 0 // Count true values
        }

        return if (totalDoses > 0) {
            ((completedDoses.toFloat() / totalDoses) * 100).toInt()
        } else {
            0
        }
    }

    private fun saveProgressToMain(progress: Int) {
        val sharedPrefs = getSharedPreferences("MainProgressPrefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().apply {
            putInt("prescriptionProgressPercentage", progress)
            apply()
        }
    }

    private fun savePrescriptions() {
        val sharedPrefs = getSharedPreferences("PrescriptionPrefs", Context.MODE_PRIVATE)
        val editor = sharedPrefs.edit()
        val json = Gson().toJson(prescriptionsList)
        editor.putString("prescriptions_key", json)
        editor.apply()
    }


    private fun loadPrescriptions() {
        val sharedPrefs = getSharedPreferences("PrescriptionPrefs", Context.MODE_PRIVATE)
        val json = sharedPrefs.getString("prescriptions_key", null)

        if (json != null) {
            val type = object : TypeToken<MutableList<Prescription>>() {}.type
            val loadedList: MutableList<Prescription> = Gson().fromJson(json, type)

            // FIX: Uses isNullOrEmpty() to prevent crashing on null lists loaded by Gson
            val numberRegex = "\\d+".toRegex()
            for (p in loadedList) {
                // p.completionStatus.isNullOrEmpty() checks for both null and empty list safely.
                if (p.completionStatus.isNullOrEmpty()) {
                    if (p.frequency.isNotEmpty()) {
                        val match = numberRegex.find(p.frequency)
                        val timesPerDay = match?.value?.toIntOrNull() ?: 1

                        // Re-initialize the list to the expected size with 'false' values
                        p.completionStatus = MutableList(timesPerDay) { false }
                    } else {
                        // At minimum, ensure it's an empty list (not null) for safety
                        p.completionStatus = mutableListOf()
                    }
                }
            }
            // Only add prescriptions if loadedList isn't null itself (though Gson often returns an empty list).
            prescriptionsList.addAll(loadedList)
        }
    }
}