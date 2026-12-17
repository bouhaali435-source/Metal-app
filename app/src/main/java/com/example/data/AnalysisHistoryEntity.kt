package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "analysis_history")
data class AnalysisHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val identifiedMetal: String,
    val arabicName: String,
    val confidence: String,
    val confidencePercent: Int,
    val speech: String,
    val userMessage: String,
    val disclaimer: String,
    val suggestedFieldTest: String,
    val captureGuidance: String?,
    val visualEvidenceJson: String,
    val alternativesJson: String,
    val falseIndicatorsJson: String,
    val locationNote: String?
)
