package com.example.network

import com.example.data.HistoryRepository
import com.example.domain.AnalysisBackendMode
import com.example.domain.AnalysisFailure
import com.example.domain.AppSettings
import com.example.domain.GeoLocationInfo
import com.example.domain.MetalAnalysisResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetalAnalysisRepository @Inject constructor(
    private val connectivityMonitor: NetworkConnectivityMonitor,
    private val firebaseAiClient: FirebaseAiMetalClient,
    private val proxyApiClient: ProxyMetalApiClient,
    private val historyRepository: HistoryRepository
) {
    suspend fun identifyMetal(
        jpegBytes: ByteArray,
        location: GeoLocationInfo?,
        settings: AppSettings
    ): MetalAnalysisResult {
        if (!connectivityMonitor.isOnline()) {
            throw AnalysisFailure.NoInternet
        }
        if (jpegBytes.isEmpty()) {
            throw AnalysisFailure.InvalidImage("لم يتم التقاط صورة صالحة.")
        }

        val result = when (settings.backendMode) {
            AnalysisBackendMode.FIREBASE_AI -> firebaseAiClient.analyze(jpegBytes, location)
            AnalysisBackendMode.NODE_PROXY -> proxyApiClient.analyze(
                baseUrl = settings.proxyBaseUrl,
                jpegBytes = jpegBytes,
                location = location
            )
        }

        historyRepository.saveResult(result, location)
        return result
    }
}
