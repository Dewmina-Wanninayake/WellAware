package com.example.wellaware_the_app

data class Habit(
    val id: String,
    val name: String,
    val completedDates: List<String>
)

data class MoodEntry(
    val id: String,
    val date: String,
    val mood: String, // Emoji
    val moodLevel: Int, // 1 to 5
    val note: String?
)

data class MoodEmoji(
    val emoji: String,
    val level: Int,
    val label: String
)

data class AppFeature(
    val name: String,
    val iconResId: Int,
    var progress: Int = 0
)