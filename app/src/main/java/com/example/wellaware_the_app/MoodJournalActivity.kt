package com.example.wellaware_the_app

import android.content.Context
import android.content.Intent // ⭐️ ADDED: For Intent-based navigation
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView // ⭐️ ADDED: For Bottom Nav
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class MoodEntryAdapter(
    private val entries: MutableList<MoodEntry>,
    private val onDeleteClick: (MoodEntry) -> Unit
) : RecyclerView.Adapter<MoodEntryAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMoodEmoji: TextView = view.findViewById(R.id.tv_mood_emoji)
        val tvDate: TextView = view.findViewById(R.id.tv_entry_date)
        val tvNote: TextView = view.findViewById(R.id.tv_entry_note)
        val btnDelete: ImageButton = view.findViewById(R.id.btn_delete_entry)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        // NOTE: R.layout.item_mood_entry is required here
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_mood_entry, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = entries[position]
        holder.tvMoodEmoji.text = entry.mood
        holder.tvDate.text = entry.date
        holder.tvNote.text = entry.note ?: "No note recorded."

        holder.btnDelete.setOnClickListener {
            onDeleteClick(entry)
        }
    }

    override fun getItemCount() = entries.size

    fun updateData() {
        notifyDataSetChanged()
    }
}


class MoodJournalActivity : AppCompatActivity() {

    // Constants
    private val PREFS_NAME = "MoodJournalPrefs"
    private val KEY_MOOD_ENTRIES = "moodEntriesKey"
    private val MOOD_EMOJIS = listOf(
        MoodEmoji("😢", 1, "Very Sad"),
        MoodEmoji("😔", 2, "Sad"),
        MoodEmoji("😐", 3, "Neutral"),
        MoodEmoji("😊", 4, "Happy"),
        MoodEmoji("😄", 5, "Very Happy")
    )
    private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    // UI Components
    private lateinit var rvMoodEntries: RecyclerView
    private lateinit var tvTodaysMood: TextView
    private lateinit var tvWeeklyAverage: TextView
    private lateinit var btnAddMood: View
    private lateinit var bottomNav: BottomNavigationView

    // Data
    private var moodEntries = mutableListOf<MoodEntry>()
    private lateinit var adapter: MoodEntryAdapter
    private var todayEntry: MoodEntry? = null

    // Color used for highlighting the selected mood emoji
    private val selectedMoodColor by lazy { ContextCompat.getColor(this, R.color.Secondary) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mood_journal)

        rvMoodEntries = findViewById(R.id.rv_mood_entries)
        tvTodaysMood = findViewById(R.id.tv_todays_mood_stat)
        tvWeeklyAverage = findViewById(R.id.tv_weekly_average_stat)
        btnAddMood = findViewById(R.id.fab_add_mood)
        bottomNav = findViewById(R.id.bottom_navigation)

        // Setup Toolbar
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        findViewById<ImageButton>(R.id.btn_menu).setOnClickListener {
            Toast.makeText(this, "Menu Clicked", Toast.LENGTH_SHORT).show()
        }


        findViewById<ImageButton>(R.id.btn_profile).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }


        bottomNav.selectedItemId = R.id.nav_mood // Set this as the selected tab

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
                R.id.nav_mood -> true // Already on this screen
                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }



        setupRecyclerView()
        loadMoodData()
        updateStats()

        btnAddMood.setOnClickListener {
            showAddMoodDialog()
        }
    }


    private fun setupRecyclerView() {
        adapter = MoodEntryAdapter(
            moodEntries,
            ::deleteMoodEntry
        )
        rvMoodEntries.layoutManager = LinearLayoutManager(this)
        rvMoodEntries.adapter = adapter
    }

    private fun updateStats() {
        // Today's Mood
        val today = getTodayString()
        todayEntry = moodEntries.find { it.date == today }
        // Ensure MOOD_EMOJIS exists before trying to access it
        val defaultEmoji = if (MOOD_EMOJIS.isNotEmpty()) MOOD_EMOJIS.find { it.level == 4 }?.emoji else "😊"
        tvTodaysMood.text = todayEntry?.mood ?: defaultEmoji

        // Weekly Average
        val weeklyAvg = getWeeklyAverage()
        tvWeeklyAverage.text = "${String.format("%.1f", weeklyAvg)}/5"
    }

    private fun loadMoodData() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_MOOD_ENTRIES, null)

        if (json != null) {
            val type = object : TypeToken<MutableList<MoodEntry>>() {}.type
            val loadedList: MutableList<MoodEntry> = Gson().fromJson(json, type)
            moodEntries.clear()
            // Sort by date descending (newest first)
            moodEntries.addAll(loadedList.sortedByDescending { it.date })
        } else {
            // If no data exists, generate and save mock data for the last month
            moodEntries.addAll(loadMockMoodData())
            saveMoodEntries() // Save the mock data so it's loaded next time
        }
        adapter.updateData()
    }

    private fun loadMockMoodData(): List<MoodEntry> {
        val mockEntries = mutableListOf<MoodEntry>()
        val calendar = Calendar.getInstance()
        val random = Random(System.currentTimeMillis())
        val notes = listOf("Feeling productive.", "Bit tired today.", "Great day!", "Stressful meeting.", "Relaxed weekend.")

        // Iterate backwards from yesterday up to 30 days ago
        for (i in 1..30) {
            calendar.add(Calendar.DAY_OF_YEAR, -1)
            val date = DATE_FORMAT.format(calendar.time)

            // Skip today if it hasn't been logged yet
            if (date == getTodayString() && todayEntry == null) continue

            // Randomly select mood level (mostly neutral/happy)
            val level = if (random.nextInt(10) > 1) random.nextInt(3) + 3 else random.nextInt(2) + 1 // 80% happy/neutral (3-5), 20% sad (1-2)
            val mood = MOOD_EMOJIS.find { it.level == level } ?: MOOD_EMOJIS[2] // Default to Neutral (3)

            val entry = MoodEntry(
                id = date, // Use date as ID for simplicity
                date = date,
                mood = mood.emoji,
                moodLevel = mood.level,
                note = notes.random(random)
            )
            mockEntries.add(entry)
        }
        return mockEntries.sortedByDescending { it.date }
    }

    private fun saveMoodEntries() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = Gson().toJson(moodEntries)
        prefs.edit().putString(KEY_MOOD_ENTRIES, json).apply()
        updateStats()
        adapter.updateData()
    }

    private fun handleSaveMoodEntry(selectedMood: MoodEmoji, note: String) {
        val today = getTodayString()
        val newEntry = MoodEntry(
            id = todayEntry?.id ?: Date().time.toString(),
            date = today,
            mood = selectedMood.emoji,
            moodLevel = selectedMood.level,
            note = note.trim().ifEmpty { null }
        )

        if (todayEntry != null) {
            val index = moodEntries.indexOfFirst { it.date == today }
            if (index != -1) {
                moodEntries[index] = newEntry
            }
        } else {
            moodEntries.add(0, newEntry)
        }

        todayEntry = newEntry
        saveMoodEntries()
        Toast.makeText(this, "Mood logged!", Toast.LENGTH_SHORT).show()
    }

    private fun deleteMoodEntry(entry: MoodEntry) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Delete Entry")
            .setMessage("Are you sure you want to delete this mood entry?")
            .setPositiveButton("Delete") { _, _ ->
                moodEntries.remove(entry)
                if (entry.date == getTodayString()) {
                    todayEntry = null
                }
                saveMoodEntries()
                Toast.makeText(this, "Entry deleted.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun getWeeklyAverage(): Double {
        val oneWeekAgo = Calendar.getInstance()
        oneWeekAgo.add(Calendar.DAY_OF_YEAR, -7)

        val recentEntries = moodEntries.filter { entry ->
            try {
                val entryDate = DATE_FORMAT.parse(entry.date)
                entryDate != null && entryDate.after(oneWeekAgo.time)
            } catch (e: Exception) {
                false
            }
        }

        if (recentEntries.isEmpty()) return 0.0

        val totalLevel = recentEntries.sumOf { it.moodLevel }
        return totalLevel.toDouble() / recentEntries.size
    }

    private fun getTodayString(): String {
        return DATE_FORMAT.format(Date())
    }

    private fun highlightMoodEmoji(view: TextView, isSelected: Boolean) {
        // Assuming R.color.Primary is the main background and R.color.Secondary is a lighter color
        // to use for selection highlighting.
        if (isSelected) {
            view.setBackgroundColor(selectedMoodColor)
        } else {
            // Using a transparent/null background to remove the highlight
            view.setBackgroundResource(android.R.color.transparent)
        }
    }


    private fun showAddMoodDialog() {
        val dialog = BottomSheetDialog(this)

        val view = layoutInflater.inflate(R.layout.bottom_sheet_add_mood, null)


        var currentSelectedMood: MoodEmoji = todayEntry?.let { entry ->
            MOOD_EMOJIS.find { it.level == entry.moodLevel }
        } ?: MOOD_EMOJIS[2] // Default to Neutral (Level 3)


        val etNote = view.findViewById<EditText>(R.id.et_mood_note)
        val btnSave = view.findViewById<Button>(R.id.btn_save_mood)


        val moodViewMap = mapOf(
            1 to view.findViewById<TextView>(R.id.tv_mood_1),
            2 to view.findViewById<TextView>(R.id.tv_mood_2),
            3 to view.findViewById<TextView>(R.id.tv_mood_3),
            4 to view.findViewById<TextView>(R.id.tv_mood_4),
            5 to view.findViewById<TextView>(R.id.tv_mood_5)
        )

        // Helper to update visual selection of all emojis
        fun updateSelectionVisuals(selectedLevel: Int) {
            moodViewMap.forEach { (level, textView) ->
                highlightMoodEmoji(textView, level == selectedLevel)
            }
        }


        etNote.setText(todayEntry?.note ?: "")
        btnSave.text = if (todayEntry != null) "Update Mood" else "Save Mood"


        updateSelectionVisuals(currentSelectedMood.level)


        moodViewMap.forEach { (level, textView) ->
            val moodEmoji = MOOD_EMOJIS.find { it.level == level }!!

            textView.setOnClickListener {
                currentSelectedMood = moodEmoji
                updateSelectionVisuals(currentSelectedMood.level)
            }
        }

        btnSave.setOnClickListener {
            handleSaveMoodEntry(currentSelectedMood, etNote.text.toString())
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }
}