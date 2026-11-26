package com.lobslab.lobssplit.data.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.aiSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lobs_ai_settings"
)

/**
 * Armazena a chave opcional do Google AI Studio e as categorias personalizáveis
 * de consumo localmente no aparelho (DataStore privado).
 */
@Singleton
class AiSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val geminiApiKeyPref = stringPreferencesKey("gemini_api_key")
    private val customCategoriesPref = stringSetPreferencesKey("custom_consumption_categories")

    private val defaultCategories = listOf(
        "Mercado",
        "Delivery",
        "Restaurante",
        "Casa & Limpeza",
        "Farmácia"
    )

    val customApiKeyFlow: Flow<String?> = context.aiSettingsDataStore.data.map { prefs ->
        prefs[geminiApiKeyPref]?.trim()?.takeIf { it.isNotEmpty() }
    }

    val hasCustomApiKeyFlow: Flow<Boolean> = customApiKeyFlow.map { !it.isNullOrBlank() }

    val customCategoriesFlow: Flow<List<String>> = context.aiSettingsDataStore.data.map { prefs ->
        val saved = prefs[customCategoriesPref]
        if (saved == null) {
            defaultCategories
        } else {
            saved.map { it.trim() }.filter { it.isNotEmpty() }.sortedBy { it.lowercase() }
        }
    }

    suspend fun getCustomApiKey(): String? = customApiKeyFlow.first()

    suspend fun saveCustomApiKey(rawKey: String) {
        val clean = rawKey.trim()
        context.aiSettingsDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(geminiApiKeyPref)
            } else {
                prefs[geminiApiKeyPref] = clean
            }
        }
    }

    suspend fun clearCustomApiKey() {
        context.aiSettingsDataStore.edit { prefs ->
            prefs.remove(geminiApiKeyPref)
        }
    }

    suspend fun addCustomCategory(rawName: String) {
        val clean = rawName.trim().take(32)
        if (clean.isEmpty()) return
        context.aiSettingsDataStore.edit { prefs ->
            val current = (prefs[customCategoriesPref] ?: defaultCategories.toSet()).toMutableSet()
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                current.add(clean)
            }
            prefs[customCategoriesPref] = current
        }
    }

    suspend fun removeCustomCategory(name: String) {
        context.aiSettingsDataStore.edit { prefs ->
            val current = (prefs[customCategoriesPref] ?: defaultCategories.toSet()).toMutableSet()
            current.removeAll { it.equals(name.trim(), ignoreCase = true) }
            prefs[customCategoriesPref] = current
        }
    }
}
