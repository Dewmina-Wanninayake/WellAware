package com.example.wellaware_the_app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FitnessActivity : AppCompatActivity() {

    private lateinit var rvRoutines: RecyclerView
    private lateinit var cvAddRoutineButton: CardView
    private lateinit var routineAdapter: FitnessRoutineAdapter
    private val routinesList = mutableListOf<FitnessRoutine>()
    private lateinit var sharedPrefs: SharedPreferences

    // Data persistence keys
    private val PREFS_NAME = "FitnessPrefs"
    private val KEY_ROUTINES = "fitnessRoutines"
    private val KEY_LAST_SAVE_DATE = "lastResetDate"
    private val KEY_FITNESS_PROGRESS = "fitnessProgressPercentage"

    // --- 2. NESTED DATA MODEL (Replaces FitnessRoutine.kt) ---
    data class FitnessRoutine(
        val id: Long = System.currentTimeMillis(),
        var name: String,
        var isCompleted: Boolean = false
    )

    // --- 3. NESTED ADAPTER (Replaces FitnessRoutineAdapter.kt) ---
    private inner class FitnessRoutineAdapter(
        private val routines: MutableList<FitnessRoutine>,
        private val onRoutineChecked: () -> Unit // Simplified callback for saving
    ) : RecyclerView.Adapter<FitnessRoutineAdapter.RoutineViewHolder>() {

        // NESTED VIEWHOLDER
        inner class RoutineViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

            val tvRoutineName: TextView
            val cbCompleted: CheckBox

            // Helper for converting DP to PX
            private fun Int.toPx(): Int =
                (this * itemView.context.resources.displayMetrics.density).toInt()

            init {
                // Initialize views and layout programmatically
                val cardView = itemView as CardView
                val linearLayout = android.widget.LinearLayout(itemView.context).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    setPadding(16.toPx(), 12.toPx(), 16.toPx(), 12.toPx())
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                // 1. TextView for Routine Name
                tvRoutineName = TextView(itemView.context).apply {
                    id = View.generateViewId()
                    layoutParams = android.widget.LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1.0f
                    ).apply {
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }
                    textSize = 18f
                    setTextColor(itemView.context.resources.getColor(android.R.color.white, null))
                }
                linearLayout.addView(tvRoutineName)

                // 2. CheckBox for Completion
                cbCompleted = CheckBox(itemView.context).apply {
                    id = View.generateViewId()
                    layoutParams = android.widget.LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }
                }
                linearLayout.addView(cbCompleted)

                cardView.addView(linearLayout)
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoutineViewHolder {
            // Helper for converting DP to PX using the parent's context
            fun Int.toPx(): Int =
                (this * parent.context.resources.displayMetrics.density).toInt()

            // Create the container CardView programmatically
            val cardView = CardView(parent.context).apply {
                layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(24.toPx(), 0, 24.toPx(), 8.toPx())
                }
                // NOTE: Using a default system dark grey color to avoid theme/color definition issues
                setCardBackgroundColor(parent.context.resources.getColor(android.R.color.darker_gray, null))
                radius = 12.toPx().toFloat()
                cardElevation = 2.toPx().toFloat()
            }
            return RoutineViewHolder(cardView)
        }

        override fun onBindViewHolder(holder: RoutineViewHolder, position: Int) {
            val routine = routines[position]
            holder.tvRoutineName.text = routine.name

            // Handle CheckBox changes
            holder.cbCompleted.setOnCheckedChangeListener(null)
            holder.cbCompleted.isChecked = routine.isCompleted

            holder.cbCompleted.setOnCheckedChangeListener { _, isChecked ->
                routine.isCompleted = isChecked
                onRoutineChecked() // Trigger save and progress calculation
            }
        }

        override fun getItemCount(): Int = routines.size

        fun addRoutine(routine: FitnessRoutine) {
            routines.add(0, routine)
            notifyItemInserted(0)
        }
    }

    // --- 4. ACTIVITY LIFECYCLE ---
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fitness)

        // Initialize SharedPreferences
        sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Initialize views
        rvRoutines = findViewById(R.id.rv_fitness_routines)
        cvAddRoutineButton = findViewById(R.id.cv_add_routine_button)


        try {
            val profileButton = findViewById<ImageButton>(R.id.btn_profile)
            profileButton.setOnClickListener {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) {
            Log.w("FitnessActivity", "Profile button R.id.btn_profile not found.")
        }


        try {
            val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)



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
                    R.id.nav_settings -> {
                        // If Settings is a tab, navigate to it
                        startActivity(Intent(this, SettingsActivity::class.java))
                        finish()
                        true
                    }
                    else -> false
                }
            }
        } catch (e: Exception) {
            Log.w("FitnessActivity", "BottomNavigationView R.id.bottom_navigation not found.")
        }

        // Initialize RecyclerView
        routineAdapter = FitnessRoutineAdapter(routinesList) {
            saveRoutines() // Save routines and update progress on check/uncheck
        }
        rvRoutines.layoutManager = LinearLayoutManager(this)
        rvRoutines.adapter = routineAdapter

        // Daily Reset Logic check and Load Data
        checkAndResetData()
        loadRoutines()

        // Set up click listener for the "plus button" box
        cvAddRoutineButton.setOnClickListener {
            showAddRoutineDialog()
        }
    }


    private fun calculateFitnessProgress(): Int {
        if (routinesList.isEmpty()) return 0

        val completedCount = routinesList.count { it.isCompleted }
        val totalCount = routinesList.size

        return ((completedCount.toFloat() / totalCount) * 100).toInt()
    }


    private fun checkAndResetData() {
        val lastSaveDateString = sharedPrefs.getString(KEY_LAST_SAVE_DATE, null)
        val todayString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        if (lastSaveDateString != todayString) {
            Log.d("FitnessActivity", "New day detected. Resetting completion status.")

            val json = sharedPrefs.getString(KEY_ROUTINES, null)
            if (json != null) {
                val type = object : TypeToken<MutableList<FitnessRoutine>>() {}.type
                val savedRoutines: MutableList<FitnessRoutine> = Gson().fromJson(json, type)

                // Reset the completion status
                savedRoutines.forEach { it.isCompleted = false }
                routinesList.clear()
                routinesList.addAll(savedRoutines)


                saveRoutines(updateDate = true)
                routineAdapter.notifyDataSetChanged()
            } else {
                // If no routines exist, just update the date
                sharedPrefs.edit().putString(KEY_LAST_SAVE_DATE, todayString).apply()
            }
        }
    }

    private fun loadRoutines() {
        val json = sharedPrefs.getString(KEY_ROUTINES, null)
        if (json != null) {
            try {
                val type = object : TypeToken<MutableList<FitnessRoutine>>() {}.type
                val loadedList: MutableList<FitnessRoutine> = Gson().fromJson(json, type)
                routinesList.clear()
                routinesList.addAll(loadedList)
                routineAdapter.notifyDataSetChanged()
            } catch (e: Exception) {
                Log.e("FitnessActivity", "Error loading routines: ${e.message}")
            }
        }
    }


    private fun saveRoutines(updateDate: Boolean = false) {
        val json = Gson().toJson(routinesList)
        val progress = calculateFitnessProgress() // ⭐️ Calculate new progress

        with(sharedPrefs.edit()) {
            putString(KEY_ROUTINES, json)
            putInt(KEY_FITNESS_PROGRESS, progress) // ⭐️ Save progress percentage

            if (updateDate) {
                val todayString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                putString(KEY_LAST_SAVE_DATE, todayString)
            }
            apply()
        }
    }

    private fun showAddRoutineDialog() {
        // NOTE: This assumes R.layout.dialog_add_routine exists and contains R.id.et_routine_name
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_routine, null)
        val etRoutineName = dialogView.findViewById<EditText>(R.id.et_routine_name)

        AlertDialog.Builder(this)
            .setTitle("Add New Routine")
            .setView(dialogView)
            .setPositiveButton("Add") { dialog, _ ->
                val name = etRoutineName.text.toString().trim()
                if (name.isNotEmpty()) {
                    addNewRoutine(name)
                } else {
                    Toast.makeText(this, "Routine name cannot be empty", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.cancel()
            }
            .show()
    }


    private fun addNewRoutine(name: String) {
        val newRoutine = FitnessRoutine(name = name)

        // Add the new routine to the TOP of the list
        routineAdapter.addRoutine(newRoutine)

        // Save the updated list (this also saves the new progress)
        saveRoutines()

        // Scroll to the top to show the new item, pushing the add button down visually
        rvRoutines.scrollToPosition(0)
    }
}