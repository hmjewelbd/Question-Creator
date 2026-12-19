package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_papers")
data class SavedPaperEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val className: String,
    val subject: String,
    val chapter: String,
    val totalMarks: Int,
    val totalQuestions: Int,
    val difficulty: String,
    val language: String,
    val paperJson: String,
    val createdAt: Long = System.currentTimeMillis()
)
