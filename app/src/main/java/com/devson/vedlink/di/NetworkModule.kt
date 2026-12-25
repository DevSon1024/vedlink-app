package com.devson.vedlink.di

import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.ReaderExtractor
import com.devson.vedlink.data.network.SmartProviderResolver
import com.devson.vedlink.data.network.UrlSanitizer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideLinkMetadataFetcher(
        okHttpClient: OkHttpClient,
        urlSanitizer: UrlSanitizer,
        smartProviderResolver: SmartProviderResolver
    ): LinkMetadataFetcher = LinkMetadataFetcher(
        okHttpClient = okHttpClient,
        urlSanitizer = urlSanitizer,
        smartProviderResolver = smartProviderResolver
    )

    @Provides
    @Singleton
    fun provideReaderExtractor(
        okHttpClient: OkHttpClient,
        urlSanitizer: UrlSanitizer
    ): ReaderExtractor = ReaderExtractor(
        okHttpClient = okHttpClient,
        urlSanitizer = urlSanitizer
    )
}
