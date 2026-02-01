package com.example.wellaware_the_app

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent // ⭐️ ADDED: For Intent-based navigation
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView // ⭐️ ADDED: For Bottom Nav
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ActivityEvent(
    val id: Long,
    val date: Date,
    var description: String,
    var status: EventStatus = EventStatus.PLANNED
)

enum class EventStatus {
    PLANNED, COMPLETED, CANCELLED
}


class ActivityAdapter(
    private var events: List<ActivityEvent>,
    private val onEventAction: (ActivityEvent, EventAction) -> Unit
) : RecyclerView.Adapter<ActivityAdapter.EventViewHolder>() {

    enum class EventAction {
        COMPLETE, CANCEL, DELETE
    }

    private val dateFormat = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())

    inner class EventViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        // NOTE: These IDs must exist in R.layout.item_activity_event
        private val tvDate: TextView = itemView.findViewById(R.id.tv_event_date)
        private val tvDescription: TextView = itemView.findViewById(R.id.tv_event_description)
        private val tvStatus: TextView = itemView.findViewById(R.id.tv_event_status)
        private val btnComplete: ImageButton = itemView.findViewById(R.id.btn_complete)
        private val btnCancel: ImageButton = itemView.findViewById(R.id.btn_cancel)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btn_delete)

        fun bind(event: ActivityEvent) {
            tvDate.text = dateFormat.format(event.date)
            tvDescription.text = event.description

            val statusText = when (event.status) {
                EventStatus.PLANNED -> "Planned"
                EventStatus.COMPLETED -> "Completed"
                EventStatus.CANCELLED -> "Cancelled"
            }
            tvStatus.text = statusText

            // Assuming R.color.Tertiary is the default text color
            val statusColor = ContextCompat.getColor(itemView.context, R.color.Tertiary)
            tvStatus.setTextColor(statusColor)

            val isActionable = event.status == EventStatus.PLANNED

            if (isActionable) {
                btnComplete.visibility = View.VISIBLE
                btnCancel.visibility = View.VISIBLE
                btnDelete.visibility = View.VISIBLE
                tvStatus.visibility = View.GONE
            } else {
                btnComplete.visibility = View.GONE
                btnCancel.visibility = View.GONE
                btnDelete.visibility = View.GONE
                tvStatus.visibility = View.VISIBLE
            }

            btnComplete.setOnClickListener { onEventAction(event, EventAction.COMPLETE) }
            btnCancel.setOnClickListener { onEventAction(event, EventAction.CANCEL) }
            btnDelete.setOnClickListener { onEventAction(event, EventAction.DELETE) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_activity_event, parent, false)
        return EventViewHolder(view)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        holder.bind(events[position])
    }

    override fun getItemCount(): Int = events.size

    fun updateData(newEvents: List<ActivityEvent>) {
        // Sorts by date to display events chronologically in the list
        this.events = newEvents.sortedBy { it.date }
        notifyDataSetChanged()
    }
}


class CalendarActivity : AppCompatActivity() {

    private lateinit var calendarGrid: GridLayout
    private lateinit var tvMonthYear: TextView
    private lateinit var rvActivities: RecyclerView
    private lateinit var activityAdapter: ActivityAdapter

    private var currentCalendar: Calendar = Calendar.getInstance()
    private val todayCalendar: Calendar = Calendar.getInstance()


    private val colorPrimary by lazy { ContextCompat.getColor(this, R.color.Primary) }
    private val colorTertiary by lazy { ContextCompat.getColor(this, R.color.Tertiary) }
    private val colorSecondary by lazy { ContextCompat.getColor(this, R.color.Secondary) }


    private val dayHeaders = arrayOf("Tu", "We", "Th", "Fr", "Sa", "Su", "Mo")


    private var selectedDate: Date = todayCalendar.time


    private val allEvents: MutableMap<Long, MutableList<ActivityEvent>> = mutableMapOf()

    private val PREFS_NAME = "ActivityEventsPrefs"
    private val EVENTS_KEY = "all_activity_events"
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadEvents()

        setContentView(R.layout.activity_calendar)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.calendar_activity_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        calendarGrid = findViewById(R.id.calendar_grid)
        tvMonthYear = findViewById(R.id.tv_month_year)
        rvActivities = findViewById(R.id.rv_activities)


        try {
            val profileButton = findViewById<ImageButton>(R.id.btn_profile)
            profileButton.setOnClickListener {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } catch (e: Exception) {
            // Log this if the ID isn't found, but proceed
            // Log.e("CalendarActivity", "Profile button R.id.btn_profile not found.")
        }


        try {
            val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)

            bottomNav.selectedItemId = R.id.nav_home

            bottomNav.setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_home -> true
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
                        startActivity(Intent(this, SettingsActivity::class.java))
                        finish()
                        true
                    }
                    else -> false
                }
            }
        } catch (e: Exception) {

        }


        activityAdapter = ActivityAdapter(mutableListOf()) { event, action ->
            handleEventAction(event, action)
        }
        rvActivities.adapter = activityAdapter

        // Set up button listeners
        findViewById<android.widget.ImageButton>(R.id.btn_add_event).setOnClickListener { showAddEventDialog() }
        findViewById<android.widget.ImageButton>(R.id.btn_prev_month).setOnClickListener { changeMonth(-1) }
        findViewById<android.widget.ImageButton>(R.id.btn_next_month).setOnClickListener { changeMonth(1) }

        // Start calendar on the 1st of the current month
        currentCalendar.set(Calendar.DAY_OF_MONTH, 1)

        setupCalendar()
        updateActivityListForCurrentMonth() // Initial population of the list
    }

    private fun saveEvents() {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = sharedPrefs.edit()

        // Convert the MutableMap<Long, MutableList<ActivityEvent>> to a JSON string
        val json = gson.toJson(allEvents)
        editor.putString(EVENTS_KEY, json)
        editor.apply()
    }

    private fun loadEvents() {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = sharedPrefs.getString(EVENTS_KEY, null)

        if (json != null) {
            // Define the complex type of the map for Gson to deserialize correctly
            val type = object : TypeToken<MutableMap<Long, MutableList<ActivityEvent>>>() {}.type
            try {
                // Load and replace the current events map with the persisted data
                val loadedMap = gson.fromJson<MutableMap<Long, MutableList<ActivityEvent>>>(json, type)
                allEvents.clear()
                allEvents.putAll(loadedMap)
            } catch (e: Exception) {
                // Handle JSON parsing errors if the stored data is corrupted
                e.printStackTrace()
                Toast.makeText(this, "Error loading saved events.", Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Calculates the total and completed events and stores the result in MainActivity's Companion Object.
     */
    private fun reportActivityProgress() {
        // Flatten the map values into a single list of all events
        val allActivityEvents = allEvents.values.flatten()

        val total = allActivityEvents.size
        // Only count PLANNED and COMPLETED events as relevant to overall progress
        val completed = allActivityEvents.count { it.status == EventStatus.COMPLETED }

        // Update MainActivity's companion object fields
        MainActivity.totalActivities = total
        MainActivity.completedActivities = completed
    }

    // Overriding onPause is a good lifecycle hook to save and report data reliably
    override fun onPause() {
        super.onPause()
        saveEvents()
        reportActivityProgress() // REPORT PROGRESS ON PAUSE
    }


    private fun changeMonth(delta: Int) {
        currentCalendar.add(Calendar.MONTH, delta)

        val newSelectedCal = currentCalendar.clone() as Calendar
        newSelectedCal.set(Calendar.DAY_OF_MONTH, 1)
        selectedDate = newSelectedCal.time

        setupCalendar()
        updateActivityListForCurrentMonth()
    }


    private fun setupCalendar() {
        calendarGrid.removeAllViews()

        // 1. Redraw Day Headers
        for (header in dayHeaders) {
            val headerView = TextView(this).apply {
                text = header
                gravity = Gravity.CENTER
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(colorTertiary)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = GridLayout.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(0, 8, 0, 8)
                }
            }
            calendarGrid.addView(headerView)
        }

        // Update Month/Year Text
        val monthYearFormat = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMM yyyy")
        tvMonthYear.text = android.text.format.DateFormat.format(monthYearFormat, currentCalendar)

        val monthCalendar = currentCalendar.clone() as Calendar
        monthCalendar.set(Calendar.DAY_OF_MONTH, 1)
        val maxDays = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)

        val firstDayOfWeek = monthCalendar.get(Calendar.DAY_OF_WEEK)
        var offset = (firstDayOfWeek - Calendar.TUESDAY + 7) % 7

        // 2. Add leading empty cells
        for (i in 0 until offset) {
            val emptyView = TextView(this).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = 56
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
            }
            calendarGrid.addView(emptyView)
        }

        // 3. Populate current month dates
        val currentMonth = currentCalendar.get(Calendar.MONTH)
        val currentYear = currentCalendar.get(Calendar.YEAR)

        val todayDay = todayCalendar.get(Calendar.DAY_OF_MONTH)
        val todayMonth = todayCalendar.get(Calendar.MONTH)
        val todayYear = todayCalendar.get(Calendar.YEAR)

        val tempCalendar = currentCalendar.clone() as Calendar

        for (day in 1..maxDays) {
            tempCalendar.set(Calendar.DAY_OF_MONTH, day)
            val dayTime = getDayStartTimestamp(tempCalendar.time)

            val dayView = TextView(this).apply {
                text = day.toString()
                gravity = Gravity.CENTER
                textSize = 16f
                setTextColor(colorTertiary)

                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = 56
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(0, 10, 0, 10)
                }

                val isToday = (day == todayDay && currentMonth == todayMonth && currentYear == todayYear)
                val hasEvents = allEvents.containsKey(dayTime)

                // --- Styling Logic ---
                background = null
                setTextColor(colorTertiary)
                setTypeface(null, Typeface.NORMAL)


                if (hasEvents) {
                    // NOTE: R.drawable.date_event_indicator must exist
                    setBackgroundResource(R.drawable.date_event_indicator)
                }

                if (isToday) {
                    // NOTE: R.drawable.today_highlight_square must exist
                    setBackgroundResource(R.drawable.today_highlight_square)
                    setTextColor(colorSecondary)
                    setTypeface(null, Typeface.BOLD)
                }
            }
            calendarGrid.addView(dayView)
        }

        // 4. Add trailing dates
        var trailingDay = 1
        val totalCalendarCells = dayHeaders.size * 6

        for (i in calendarGrid.childCount until totalCalendarCells) {
            val trailingView = TextView(this).apply {
                text = trailingDay.toString()
                gravity = Gravity.CENTER
                textSize = 16f
                setTextColor(colorTertiary)
                alpha = 0.5f
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = 56
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(0, 10, 0, 10)
                }
            }
            calendarGrid.addView(trailingView)
            trailingDay++
        }
    }

    private fun updateActivityListForCurrentMonth() {
        val currentMonth = currentCalendar.get(Calendar.MONTH)
        val currentYear = currentCalendar.get(Calendar.YEAR)

        val eventsForMonth = allEvents.values.flatten().filter { event ->
            val eventCal = event.date.toCalendar()
            eventCal.get(Calendar.MONTH) == currentMonth && eventCal.get(Calendar.YEAR) == currentYear
        }

        activityAdapter.updateData(eventsForMonth)
    }

    private fun handleEventAction(event: ActivityEvent, action: ActivityAdapter.EventAction) {
        val dayKey = getDayStartTimestamp(event.date)

        when (action) {
            ActivityAdapter.EventAction.DELETE -> {
                allEvents[dayKey]?.remove(event)
                if (allEvents[dayKey]?.isEmpty() == true) {
                    allEvents.remove(dayKey)
                    setupCalendar()
                }
                updateActivityListForCurrentMonth()
                saveEvents()
            }
            ActivityAdapter.EventAction.COMPLETE -> {
                event.status = EventStatus.COMPLETED
                updateActivityListForCurrentMonth()
                saveEvents()
            }
            ActivityAdapter.EventAction.CANCEL -> {
                event.status = EventStatus.CANCELLED
                updateActivityListForCurrentMonth()
                saveEvents()
            }
        }
        // Progress reporting happens in onPause()
    }

    private fun showAddEventDialog() {
        val cal = selectedDate.toCalendar()

        // --- 1. Setup Inputs ---
        val dateInput = TextView(this).apply {
            text = SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault()).format(cal.time)
            gravity = Gravity.CENTER_HORIZONTAL
            textSize = 16f
            setPadding(0, 16, 0, 16)
            setTextColor(colorTertiary)
        }
        val descriptionInput = EditText(this).apply {
            hint = "Activity description (e.g., 30 min run)"
            inputType = InputType.TYPE_CLASS_TEXT
            setTextColor(colorTertiary)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 20)
            addView(dateInput)
            addView(descriptionInput)
        }

        // --- 2. Date Picker Logic ---
        dateInput.setOnClickListener {
            DatePickerDialog(this, R.style.NeonDatePickerDialogTheme, { _, year, month, dayOfMonth ->
                cal.set(year, month, dayOfMonth)
                dateInput.text = SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault()).format(cal.time)
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        // --- 3. Build Dialog ---
        AlertDialog.Builder(this)
            .setTitle("Add New Activity")
            .setView(container)
            .setPositiveButton("Add") { _, _ ->
                val finalDescription = descriptionInput.text.toString().trim()
                if (finalDescription.isNotEmpty()) {
                    addEvent(cal.time, finalDescription)
                } else {
                    Toast.makeText(this, "Description cannot be empty.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun addEvent(date: Date, description: String, status: EventStatus = EventStatus.PLANNED) {
        val dayKey = getDayStartTimestamp(date)
        val newEvent = ActivityEvent(System.currentTimeMillis(), date, description, status)

        if (!allEvents.containsKey(dayKey)) {
            allEvents[dayKey] = mutableListOf()
        }
        allEvents[dayKey]!!.add(newEvent)

        setupCalendar()
        updateActivityListForCurrentMonth()
        saveEvents()
        // Progress reporting happens in onPause()
    }

    private fun getDayStartTimestamp(date: Date): Long {
        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun Date.toCalendar(): Calendar {
        val cal = Calendar.getInstance()
        cal.time = this
        return cal
    }
}