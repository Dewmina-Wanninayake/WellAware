package com.example.wellaware_the_app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random


class AnalysisActivity : AppCompatActivity() {

    private enum class Period { WEEK, MONTH }

    private var selectedPeriod: Period = Period.WEEK


    private val PREFS_NAME = "AppStorage"
    private val KEY_HABITS = "HABITS_KEY"
    private val KEY_MOODS = "MOODS_KEY"

    private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private val habits = mutableListOf<Habit>()
    private val moodEntries = mutableListOf<MoodEntry>()
    private var overallAppProgress: Int = 0


    private lateinit var btnWeek: Button
    private lateinit var btnMonth: Button
    private lateinit var tvCurrentStreak: TextView
    private lateinit var tvAverageMood: TextView
    private lateinit var tvProgressValue: TextView
    private lateinit var llNoHabitsPlaceholder: LinearLayout // For Today's Progress Card


    private lateinit var llHabitPlaceholder: LinearLayout
    private lateinit var chartHabitTrend: LineChart

    private lateinit var llMoodPlaceholder: LinearLayout
    private lateinit var chartMoodTrend: LineChart


    private val colors = mapOf(
        "Primary" to R.color.Primary,
        "Secondary" to R.color.Secondary,
        "Tertiary" to R.color.Tertiary
    )

    companion object {
        private const val OVERALL_DAILY_PROGRESS_PREFS = "OverallDailyProgressPrefs"
        private const val TODAY_PROGRESS_KEY = "todayProgressPercentage"
    }



    private fun getTodayString(): String {
        return DATE_FORMAT.format(Date())
    }



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analysis)


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.analysis_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }


        try {
            val profileButton = findViewById<ImageButton>(R.id.btn_profile)
            profileButton.setOnClickListener {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) {
            Log.e("AnalysisActivity", "Error setting up profile button. Check if R.id.btn_profile exists in XML.", e)
        }

        overallAppProgress = loadOverallDailyProgressPercentage()

        initializeViews()
        setupListeners()


        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        bottomNav.selectedItemId = R.id.nav_analysis // Highlight current page

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, MainActivity::class.java))
                    finish() // Close AnalysisActivity
                    true
                }
                R.id.nav_analysis -> true // Already on this page
                R.id.nav_mood -> {
                    // Assuming MoodJournalActivity exists
                    startActivity(Intent(this, MoodJournalActivity::class.java))
                    finish() // Close AnalysisActivity
                    true
                }
                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    finish() // Close AnalysisActivity
                    true
                }
                else -> false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadAnalysisData()

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        bottomNav.selectedItemId = R.id.nav_analysis
    }

    private fun initializeViews() {
        btnWeek = findViewById(R.id.btn_period_week)
        btnMonth = findViewById(R.id.btn_period_month)
        tvCurrentStreak = findViewById(R.id.tv_current_streak_value)
        tvAverageMood = findViewById(R.id.tv_average_mood_value)
        tvProgressValue = findViewById(R.id.tv_today_progress_value)
        llNoHabitsPlaceholder = findViewById(R.id.ll_no_habits_placeholder)


        llHabitPlaceholder = findViewById(R.id.ll_habit_placeholder)
        chartHabitTrend = findViewById(R.id.line_chart_habit_trend)

        llMoodPlaceholder = findViewById(R.id.ll_mood_placeholder)
        chartMoodTrend = findViewById(R.id.chart_placeholder_mood_trend)


    }

    private fun setupListeners() {
        btnWeek.setOnClickListener {
            setSelectedPeriod(Period.WEEK)
        }

        btnMonth.setOnClickListener {
            setSelectedPeriod(Period.MONTH)
        }
    }

    private fun setSelectedPeriod(period: Period) {
        selectedPeriod = period
        updatePeriodSelectorUI()
        updateStatsAndCharts()
    }

    private fun updatePeriodSelectorUI() {
        val accentColor = ContextCompat.getColor(this, colors["Tertiary"]!!)
        val primaryColor = ContextCompat.getColor(this, colors["Primary"]!!)

        btnWeek.setBackgroundColor(if (selectedPeriod == Period.WEEK) accentColor else primaryColor)
        btnWeek.setTextColor(if (selectedPeriod == Period.WEEK) primaryColor else accentColor)

        btnMonth.setBackgroundColor(if (selectedPeriod == Period.MONTH) accentColor else primaryColor)
        btnMonth.setTextColor(if (selectedPeriod == Period.MONTH) primaryColor else accentColor)
    }



    private fun loadAnalysisData() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 1. Load Habit Data
                var loadedHabits = loadData<Habit>(KEY_HABITS)

                // Generate Mock Habit Data if no habits are currently saved
                if (loadedHabits.isEmpty()) {
                    loadedHabits = generateMockHabits()
                    saveHabits(loadedHabits)
                }

                habits.clear()
                habits.addAll(loadedHabits)

                // 2. Load Mood Data
                // ⭐️ We'll generate mock mood data if none exists to ensure the chart can be drawn ⭐️
                var loadedMoods = loadData<MoodEntry>(KEY_MOODS)
                if (loadedMoods.isEmpty()) {
                    loadedMoods = generateMockMoods()
                    saveMoods(loadedMoods)
                }

                moodEntries.clear()
                // Sort by date ascending for trend analysis
                moodEntries.addAll(loadedMoods.sortedBy { it.date })

                CoroutineScope(Dispatchers.Main).launch {
                    overallAppProgress = loadOverallDailyProgressPercentage()
                    updateStatsAndCharts()
                    updatePeriodSelectorUI()
                }
            } catch (e: Exception) {
                Log.e("AnalysisActivity", "Error loading analysis data", e)
            }
        }
    }

    private fun loadOverallDailyProgressPercentage(): Int {
        return getSharedPreferences(OVERALL_DAILY_PROGRESS_PREFS, Context.MODE_PRIVATE)
            .getInt(TODAY_PROGRESS_KEY, 0)
    }

    private fun saveHabits(habitList: List<Habit>) {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = Gson().toJson(habitList)
        sharedPrefs.edit().putString(KEY_HABITS, json).apply()
    }

    private fun saveMoods(moodList: List<MoodEntry>) {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = Gson().toJson(moodList)
        sharedPrefs.edit().putString(KEY_MOODS, json).apply()
    }

    private inline fun <reified T> loadData(key: String): List<T> {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = sharedPrefs.getString(key, null)
        return if (json != null) {
            val type = TypeToken.getParameterized(List::class.java, T::class.java).type
            Gson().fromJson(json, type) ?: emptyList()
        } else {
            emptyList()
        }
    }

    private fun generateMockHabits(): List<Habit> {
        val habitNames = listOf("Drink Water", "Meditate", "Read a Book", "Exercise")
        val today = Calendar.getInstance()
        val random = Random(System.currentTimeMillis())

        return habitNames.map { name ->
            val completedDates = mutableListOf<String>()
            val calendar = today.clone() as Calendar

            for (i in 1..30) {
                calendar.add(Calendar.DAY_OF_YEAR, -1) // Move back one day
                val dateString = DATE_FORMAT.format(calendar.time)

                if (random.nextFloat() < 0.80) {
                    completedDates.add(dateString)
                }
            }

            Habit(
                id = name.replace(" ", "_").toLowerCase(Locale.ROOT),
                name = name,
                completedDates = completedDates
            )
        }
    }


    private fun generateMockMoods(): List<MoodEntry> {
        val moodEmojis = listOf("😭", "😔", "😐", "🙂", "😊")
        val today = Calendar.getInstance()
        val random = Random(System.currentTimeMillis())
        val mockMoods = mutableListOf<MoodEntry>()

        val calendar = today.clone() as Calendar
        calendar.add(Calendar.DAY_OF_YEAR, -30) // Start 30 days ago

        for (i in 0..30) {
            val dateString = DATE_FORMAT.format(calendar.time)

            // Log a mood entry 80% of the days
            if (random.nextFloat() < 0.80) {
                val level = random.nextInt(1, 6) // Random mood 1-5
                val emoji = moodEmojis.getOrElse(level - 1) { "😐" }

                mockMoods.add(
                    MoodEntry(
                        id = dateString,
                        date = dateString,
                        mood = emoji,
                        moodLevel = level,
                        note = "Mock entry for $dateString"
                    )
                )
            }
            calendar.add(Calendar.DAY_OF_YEAR, 1) // Move to next day
        }
        return mockMoods
    }



    private fun updateStatsAndCharts() {
        tvCurrentStreak.text = getCurrentStreak().toString()
        tvAverageMood.text = "${getAverageMood()}/5"


        val todayCompletion = getTodayCompletion()
        if (overallAppProgress > 0) {
            tvProgressValue.text = "$overallAppProgress%"
            llNoHabitsPlaceholder.visibility = View.GONE
            tvProgressValue.visibility = View.VISIBLE
        } else if (habits.isNotEmpty()) {
            tvProgressValue.text = "${(todayCompletion * 100).roundToInt()}%"
            llNoHabitsPlaceholder.visibility = View.GONE
            tvProgressValue.visibility = View.VISIBLE
        } else {
            tvProgressValue.text = "0%"
            llNoHabitsPlaceholder.visibility = View.VISIBLE
            tvProgressValue.visibility = View.GONE
        }


        if (habits.isEmpty()) {
            llHabitPlaceholder.visibility = View.VISIBLE
            chartHabitTrend.visibility = View.GONE
        } else {
            llHabitPlaceholder.visibility = View.GONE
            chartHabitTrend.visibility = View.VISIBLE
            drawHabitTrendChart(chartHabitTrend, habits)
        }


        if (moodEntries.isEmpty()) {
            llMoodPlaceholder.visibility = View.VISIBLE
            chartMoodTrend.visibility = View.GONE
        } else {
            llMoodPlaceholder.visibility = View.GONE
            chartMoodTrend.visibility = View.VISIBLE
            // ⭐️ Call the new mood chart function ⭐️
            drawMoodTrendChart(chartMoodTrend, moodEntries)
        }
    }


    private fun getTodayCompletion(): Double {
        if (habits.isEmpty()) return 0.0
        val today = getTodayString()
        val completedToday = habits.count { it.completedDates.contains(today) }
        return completedToday.toDouble() / habits.size.toDouble()
    }


    private fun getCurrentStreak(): Int {
        if (habits.isEmpty()) return 0

        var streak = 0
        val cal = Calendar.getInstance()
        val today = getTodayString()


        val allHabitsCompletedToday = habits.count { it.completedDates.contains(today) } == habits.size

        if (!allHabitsCompletedToday) {

            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterday = DATE_FORMAT.format(cal.time)
            if (habits.count { it.completedDates.contains(yesterday) } == habits.size) {
                streak = 1 // Streak starts from yesterday
            } else {
                return 0
            }
        } else {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1) // Start checking from yesterday
        }

        // Check historical data
        for (i in 1..365) {
            val dateString = DATE_FORMAT.format(cal.time)

            val completedHabitsCount = habits.count { habit ->
                habit.completedDates.contains(dateString)
            }

            if (completedHabitsCount == habits.size && habits.size > 0) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }


    private fun getAverageMood(): Double {
        val days = if (selectedPeriod == Period.WEEK) 7 else 30
        val cutoffCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days) }

        val recentEntries = moodEntries.filter { entry ->
            try {
                val entryDate = DATE_FORMAT.parse(entry.date)
                entryDate != null && !entryDate.before(cutoffCal.time)
            } catch (e: Exception) {
                false
            }
        }

        if (recentEntries.isEmpty()) return 0.0

        val average = recentEntries.sumOf { it.moodLevel } / recentEntries.size.toDouble()
        // Round to one decimal place
        return (average * 10).roundToInt() / 10.0
    }


    private fun setupChart(chart: LineChart, isMoodChart: Boolean = false) {
        val accentColor = ContextCompat.getColor(this, colors["Tertiary"]!!)

        chart.description.isEnabled = false
        chart.setTouchEnabled(false)
        chart.setDrawGridBackground(false)
        chart.legend.isEnabled = false
        chart.setNoDataText("")

        val xAxis = chart.xAxis
        xAxis.position = XAxis.XAxisPosition.BOTTOM
        xAxis.setDrawGridLines(false)
        xAxis.textColor = accentColor
        xAxis.textSize = 10f

        val yAxisLeft = chart.axisLeft
        yAxisLeft.setDrawGridLines(true)
        yAxisLeft.textColor = accentColor

        if (isMoodChart) {
            yAxisLeft.axisMinimum = 0f
            yAxisLeft.axisMaximum = 5f // Mood is 1 to 5
            yAxisLeft.labelCount = 6
        } else {
            yAxisLeft.axisMinimum = 0f
            yAxisLeft.axisMaximum = 100f // Habits are 0 to 100%
            yAxisLeft.labelCount = 5
        }

        val yAxisRight = chart.axisRight
        yAxisRight.isEnabled = false
    }


    private fun drawHabitTrendChart(chart: LineChart, allHabits: List<Habit>) {
        setupChart(chart, isMoodChart = false)

        val days = if (selectedPeriod == Period.WEEK) 7 else 30
        val entries = mutableListOf<Entry>()
        val labels = mutableListOf<String>()

        val accentColor = ContextCompat.getColor(this, colors["Tertiary"]!!)

        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1) // Start from one day ahead to loop back correctly

        // Iterate backwards from yesterday (i=1) up to the specified number of days
        for (i in 0 until days) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val dateString = DATE_FORMAT.format(cal.time)

            // 1. Calculate Completion Percentage for the current day
            val totalHabits = allHabits.size.toDouble()
            val completedHabits = allHabits.count { it.completedDates.contains(dateString) }

            val percentage = if (totalHabits > 0) ((completedHabits / totalHabits) * 100f).toFloat() else 0f

            // 2. Add data entry: X-value is index (i), Y-value is percentage
            entries.add(Entry(i.toFloat(), percentage))

            // 3. Add label (e.g., "Mon", "Tue")
            val dayOfWeek = SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
            labels.add(dayOfWeek)
        }

        // Reverse entries and labels so the chart is displayed chronologically (left to right)
        entries.sortBy { it.x }
        labels.reverse()

        // Configure the dataset
        val dataSet = LineDataSet(entries, "Habit Completion").apply {
            color = accentColor
            valueTextColor = accentColor
            setCircleColor(accentColor)
            setDrawValues(true)
            lineWidth = 2f
            circleRadius = 4f
            fillColor = accentColor
            setDrawFilled(true)
            // fillDrawable = ContextCompat.getDrawable(this@AnalysisActivity, R.drawable.chart_gradient_fill)
        }

        // Apply data and refresh chart
        val lineData = LineData(dataSet)
        chart.data = lineData

        // Set X-Axis labels
        val xAxis = chart.xAxis
        xAxis.valueFormatter = IndexAxisValueFormatter(labels.toTypedArray())
        xAxis.labelCount = labels.size

        chart.invalidate()
    }


    private fun drawMoodTrendChart(chart: LineChart, allMoodEntries: List<MoodEntry>) {
        setupChart(chart, isMoodChart = true)

        val days = if (selectedPeriod == Period.WEEK) 7 else 30
        val entries = mutableListOf<Entry>()
        val labels = mutableListOf<String>()

        val accentColor = ContextCompat.getColor(this, colors["Tertiary"]!!)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1) // Start one day ahead

        // Iterate backwards from yesterday up to the specified number of days
        for (i in 0 until days) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val dateString = DATE_FORMAT.format(cal.time)

            // 1. Find the mood entry for the current day
            val entryForDay = allMoodEntries.firstOrNull { it.date == dateString }

            // 2. Get the mood level, defaulting to 0 if not recorded
            val moodLevel = entryForDay?.moodLevel?.toFloat() ?: 0f

            // 3. Add data entry: X-value is index (i), Y-value is mood level
            entries.add(Entry(i.toFloat(), moodLevel))

            // 4. Add label (e.g., "Mon", "Tue")
            val dayOfWeek = SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
            labels.add(dayOfWeek)
        }

        // Reverse entries and labels so the chart is displayed chronologically (left to right)
        entries.sortBy { it.x }
        labels.reverse()

        // Configure the dataset
        val dataSet = LineDataSet(entries, "Mood Trend").apply {
            color = accentColor
            valueTextColor = accentColor
            setCircleColor(accentColor)
            setDrawValues(false) // Often cleaner not to draw values on mood charts
            lineWidth = 3f
            circleRadius = 5f
            setDrawFilled(false) // Keep mood line simple, no fill
        }

        // Apply data and refresh chart
        val lineData = LineData(dataSet)
        chart.data = lineData

        // Set X-Axis labels
        val xAxis = chart.xAxis
        xAxis.valueFormatter = IndexAxisValueFormatter(labels.toTypedArray())
        xAxis.labelCount = labels.size

        chart.invalidate()
    }
}