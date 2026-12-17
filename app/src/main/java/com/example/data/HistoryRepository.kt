package com.example.data

import com.example.domain.AlternativeCandidate
import com.example.domain.GeoLocationInfo
import com.example.domain.MetalAnalysisResult
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class HistoryRecord(
    val id: Long,
    val timestampMillis: Long,
    val result: MetalAnalysisResult,
    val locationNote: String?
)

@Singleton
class HistoryRepository @Inject constructor(
    private val dao: AnalysisHistoryDao,
    private val gson: Gson
) {
    private val stringListType = object : TypeToken<List<String>>() {}.type
    private val altListType = object : TypeToken<List<AlternativeCandidate>>() {}.type

    fun observeHistory(): Flow<List<HistoryRecord>> =
        dao.observeLatest50().map { entities ->
            entities.map { entity ->
                val visual = runCatching {
                    gson.fromJson<List<String>>(entity.visualEvidenceJson, stringListType) ?: emptyList()
                }.getOrDefault(emptyList())

                val alts = runCatching {
                    gson.fromJson<List<AlternativeCandidate>>(entity.alternativesJson, altListType) ?: emptyList()
                }.getOrDefault(emptyList())

                val falseIndicators = runCatching {
                    gson.fromJson<List<String>>(entity.falseIndicatorsJson, stringListType) ?: emptyList()
                }.getOrDefault(emptyList())

                HistoryRecord(
                    id = entity.id,
                    timestampMillis = entity.timestampMillis,
                    result = MetalAnalysisResult(
                        identifiedMetal = entity.identifiedMetal,
                        arabicName = entity.arabicName,
                        confidence = entity.confidence,
                        confidencePercent = entity.confidencePercent,
                        visualEvidence = visual,
                        alternativeCandidates = alts,
                        possibleFalseIndicators = falseIndicators,
                        suggestedFieldTest = entity.suggestedFieldTest,
                        captureGuidance = entity.captureGuidance,
                        disclaimer = entity.disclaimer,
                        speech = entity.speech,
                        userMessage = entity.userMessage
                    ),
                    locationNote = entity.locationNote
                )
            }
        }

    suspend fun saveResult(result: MetalAnalysisResult, location: GeoLocationInfo?) {
        val locationLabel = location?.let {
            String.format(Locale.US, "%.2f, %.2f", it.latitude, it.longitude)
        }
        val entity = AnalysisHistoryEntity(
            timestampMillis = System.currentTimeMillis(),
            identifiedMetal = result.identifiedMetal,
            arabicName = result.arabicName,
            confidence = result.confidence,
            confidencePercent = result.confidencePercent,
            speech = result.speech,
            userMessage = result.userMessage,
            disclaimer = result.disclaimer,
            suggestedFieldTest = result.suggestedFieldTest,
            captureGuidance = result.captureGuidance,
            visualEvidenceJson = gson.toJson(result.visualEvidence),
            alternativesJson = gson.toJson(result.alternativeCandidates),
            falseIndicatorsJson = gson.toJson(result.possibleFalseIndicators),
            locationNote = locationLabel
        )
        dao.insert(entity)
        dao.pruneBeyond50()
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}
