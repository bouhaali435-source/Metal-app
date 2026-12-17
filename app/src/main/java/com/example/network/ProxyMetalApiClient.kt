package com.example.network

import android.util.Base64
import android.util.Log
import com.example.domain.AnalysisFailure
import com.example.domain.GeoLocationInfo
import com.example.domain.MetalAnalysisResult
import com.example.domain.MetalResponseValidator
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ProxyMetalApiClient"

@Singleton
class ProxyMetalApiClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson,
    private val validator: MetalResponseValidator
) {
    private data class LocationPayload(
        @SerializedName("latitude") val latitude: Double,
        @SerializedName("longitude") val longitude: Double
    )

    private data class IdentifyRequestPayload(
        @SerializedName("imageBase64") val imageBase64: String,
        @SerializedName("mimeType") val mimeType: String = "image/jpeg",
        @SerializedName("location") val location: LocationPayload? = null
    )

    private data class ProxyErrorBody(
        @SerializedName("error") val error: String?,
        @SerializedName("message") val message: String?
    )

    suspend fun analyze(
        baseUrl: String,
        jpegBytes: ByteArray,
        location: GeoLocationInfo?
    ): MetalAnalysisResult = withContext(Dispatchers.IO) {
        val cleanBaseUrl = baseUrl.trim().trimEnd('/')
        if (cleanBaseUrl.isBlank()) {
            throw AnalysisFailure.ServerUnreachable
        }

        val endpoint = "$cleanBaseUrl/api/identify-metal"
        val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val payload = IdentifyRequestPayload(
            imageBase64 = encoded,
            mimeType = "image/jpeg",
            location = location?.let { LocationPayload(it.latitude, it.longitude) }
        )

        val requestBody = gson.toJson(payload)
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(endpoint)
            .post(requestBody)
            .build()

        try {
            okHttpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorMessage = runCatching {
                        gson.fromJson(bodyText, ProxyErrorBody::class.java)?.message
                    }.getOrNull()

                    when (response.code) {
                        400, 413, 415, 422 -> throw AnalysisFailure.InvalidImage(errorMessage)
                        429 -> throw AnalysisFailure.GenericFailure(
                            errorMessage ?: "تم تجاوز حد الطلبات المسموح به مؤقتاً. انتظر قليلاً ثم أعد المحاولة."
                        )
                        502 -> throw AnalysisFailure.InvalidResponse
                        else -> throw AnalysisFailure.ServerUnreachable
                    }
                }

                validator.parseAndValidate(bodyText).getOrElse { error ->
                    Log.e(TAG, "Proxy JSON validation failed", error)
                    throw AnalysisFailure.InvalidResponse
                }
            }
        } catch (e: AnalysisFailure) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.e(TAG, "Proxy request timed out", e)
            throw AnalysisFailure.ServerUnreachable
        } catch (e: ConnectException) {
            Log.e(TAG, "Proxy connection refused", e)
            throw AnalysisFailure.ServerUnreachable
        } catch (e: UnknownHostException) {
            Log.e(TAG, "Proxy host unreachable", e)
            throw AnalysisFailure.ServerUnreachable
        } catch (e: IOException) {
            Log.e(TAG, "Proxy IO error", e)
            throw AnalysisFailure.ServerUnreachable
        }
    }
}
