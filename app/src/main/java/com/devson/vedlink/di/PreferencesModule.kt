package com.devson.vedlink.di

import android.content.Context
import com.devson.vedlink.data.preferences.ThemePreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PreferencesModule {

    @Provides
    @Singleton
    fun provideThemePreferences(
        @ApplicationContext context: Context
    ): ThemePreferences {
        return ThemePreferences(context)
    }

    @Provides
    @Singleton
    fun provideClipboardPreferenceStore(
        themePreferences: ThemePreferences
    ): com.devson.vedlink.domain.usecase.capture.ClipboardPreferenceStore {
        return themePreferences
    }
}