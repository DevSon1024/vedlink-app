package com.devson.vedlink.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

enum class LayoutMode {
    GRID,
    LIST
}

enum class SortOrder {
    NEWEST,
    OLDEST,
    TITLE_AZ,
    DOMAIN
}

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "vedlink_prefs")

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LINK_LAYOUT_MODE = stringPreferencesKey("link_layout_mode")
        val LINK_GRID_COLUMNS = intPreferencesKey("link_grid_columns")
        val LINK_SORT_ORDER = stringPreferencesKey("link_sort_order")
        val SHOW_FAVICON = booleanPreferencesKey("show_favicon")
        val SHOW_URL = booleanPreferencesKey("show_url")
        val SHOW_TAGS = booleanPreferencesKey("show_tags")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val FOLDER_LAYOUT_MODE = stringPreferencesKey("folder_layout_mode")
        val FOLDER_GRID_COLUMNS = intPreferencesKey("folder_grid_columns")
        val LIQUID_GLASS_NAV_BAR = booleanPreferencesKey("liquid_glass_nav_bar")
        val USE_CUSTOM_TABS = booleanPreferencesKey("use_custom_tabs")
        val SMART_FEATURES_ENABLED = booleanPreferencesKey("smart_features_enabled")
        val SEMANTIC_SEARCH_ENABLED = booleanPreferencesKey("semantic_search_enabled")
        val SEMANTIC_MODEL_SIGNATURE = stringPreferencesKey("semantic_model_signature")
        val SEMANTIC_OUTPUT_DIMENSION = intPreferencesKey("semantic_output_dimension")
        val SEMANTIC_INDEXED_COUNT = intPreferencesKey("semantic_indexed_count")
    }

    val themeMode: Flow<ThemeMode> = context.appDataStore.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    val dynamicColor: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.DYNAMIC_COLOR] ?: false
    }

    val linkLayoutMode: Flow<LayoutMode> = context.appDataStore.data.map { prefs ->
        runCatching { LayoutMode.valueOf(prefs[Keys.LINK_LAYOUT_MODE] ?: LayoutMode.GRID.name) }
            .getOrDefault(LayoutMode.GRID)
    }

    val linkGridColumns: Flow<Int> = context.appDataStore.data.map { prefs ->
        (prefs[Keys.LINK_GRID_COLUMNS] ?: 2).coerceIn(2, 4)
    }

    val linkSortOrder: Flow<SortOrder> = context.appDataStore.data.map { prefs ->
        runCatching { SortOrder.valueOf(prefs[Keys.LINK_SORT_ORDER] ?: SortOrder.NEWEST.name) }
            .getOrDefault(SortOrder.NEWEST)
    }

    val showFavicon: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SHOW_FAVICON] ?: true
    }

    val showUrl: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SHOW_URL] ?: true
    }

    val showTags: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SHOW_TAGS] ?: true
    }

    val showDate: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SHOW_DATE] ?: true
    }

    val folderLayoutMode: Flow<LayoutMode> = context.appDataStore.data.map { prefs ->
        runCatching { LayoutMode.valueOf(prefs[Keys.FOLDER_LAYOUT_MODE] ?: LayoutMode.GRID.name) }
            .getOrDefault(LayoutMode.GRID)
    }

    val folderGridColumns: Flow<Int> = context.appDataStore.data.map { prefs ->
        (prefs[Keys.FOLDER_GRID_COLUMNS] ?: 2).coerceIn(2, 4)
    }

    val liquidGlassNavBar: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.LIQUID_GLASS_NAV_BAR] ?: true
    }

    val useCustomTabs: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.USE_CUSTOM_TABS] ?: true
    }

    val smartFeaturesEnabled: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SMART_FEATURES_ENABLED] ?: false
    }

    val semanticSearchEnabled: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SEMANTIC_SEARCH_ENABLED] ?: false
    }

    val semanticModelSignature: Flow<String?> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SEMANTIC_MODEL_SIGNATURE]
    }

    val semanticOutputDimension: Flow<Int?> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SEMANTIC_OUTPUT_DIMENSION]?.takeIf { it > 0 }
    }

    val semanticIndexedCount: Flow<Int> = context.appDataStore.data.map { prefs ->
        prefs[Keys.SEMANTIC_INDEXED_COUNT] ?: 0
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setLinkLayoutMode(mode: LayoutMode) {
        context.appDataStore.edit { it[Keys.LINK_LAYOUT_MODE] = mode.name }
    }

    suspend fun setLinkGridColumns(columns: Int) {
        context.appDataStore.edit { it[Keys.LINK_GRID_COLUMNS] = columns.coerceIn(2, 4) }
    }

    suspend fun setLinkSortOrder(order: SortOrder) {
        context.appDataStore.edit { it[Keys.LINK_SORT_ORDER] = order.name }
    }

    suspend fun setShowFavicon(show: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_FAVICON] = show }
    }

    suspend fun setShowUrl(show: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_URL] = show }
    }

    suspend fun setShowTags(show: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_TAGS] = show }
    }

    suspend fun setShowDate(show: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_DATE] = show }
    }

    suspend fun setFolderLayoutMode(mode: LayoutMode) {
        context.appDataStore.edit { it[Keys.FOLDER_LAYOUT_MODE] = mode.name }
    }

    suspend fun setFolderGridColumns(columns: Int) {
        context.appDataStore.edit { it[Keys.FOLDER_GRID_COLUMNS] = columns.coerceIn(2, 4) }
    }

    suspend fun setLiquidGlassNavBar(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.LIQUID_GLASS_NAV_BAR] = enabled }
    }

    suspend fun setUseCustomTabs(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.USE_CUSTOM_TABS] = enabled }
    }

    suspend fun setSmartFeaturesEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SMART_FEATURES_ENABLED] = enabled }
    }

    suspend fun setSemanticSearchEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SEMANTIC_SEARCH_ENABLED] = enabled }
    }

    suspend fun setSemanticIndexConfig(signature: String?, outputDimension: Int?) {
        context.appDataStore.edit { prefs ->
            if (signature != null) {
                prefs[Keys.SEMANTIC_MODEL_SIGNATURE] = signature
            } else {
                prefs.remove(Keys.SEMANTIC_MODEL_SIGNATURE)
            }
            if (outputDimension != null && outputDimension > 0) {
                prefs[Keys.SEMANTIC_OUTPUT_DIMENSION] = outputDimension
            } else {
                prefs.remove(Keys.SEMANTIC_OUTPUT_DIMENSION)
            }
        }
    }

    suspend fun setSemanticIndexedCount(count: Int) {
        context.appDataStore.edit { it[Keys.SEMANTIC_INDEXED_COUNT] = count.coerceAtLeast(0) }
    }
}
