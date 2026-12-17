package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.AnalysisHistoryDao
import com.example.data.BasiraDatabase
import com.example.domain.VoiceGuidancePolicy
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder().create()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            // Never log headers/bodies so images or tokens are never leaked into logcat
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BasiraDatabase =
        Room.databaseBuilder(
            context,
            BasiraDatabase::class.java,
            "basira_metals.db"
        ).fallbackToDestructiveMigration(dropAllTables = false).build()

    @Provides
    fun provideHistoryDao(db: BasiraDatabase): AnalysisHistoryDao = db.analysisHistoryDao()

    @Provides
    @Singleton
    fun provideVoiceGuidancePolicy(): VoiceGuidancePolicy = VoiceGuidancePolicy()
}
