package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.institutionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "institution_profile"
)

class InstitutionPreferences(private val context: Context) {

    private object Keys {
        val NAME = stringPreferencesKey("name")
        val SUBTITLE = stringPreferencesKey("subtitle")
        val EIIN = stringPreferencesKey("eiin")
        val SHOW_EIIN = booleanPreferencesKey("show_eiin")
        val EXAM_TITLE = stringPreferencesKey("exam_title")
        val INSTRUCTIONS = stringPreferencesKey("instructions")
        val WATERMARK_TEXT = stringPreferencesKey("watermark_text")
        val SHOW_WATERMARK = booleanPreferencesKey("show_watermark")
        val SHOW_LOGO = booleanPreferencesKey("show_logo")
        val LOGO_PATH = stringPreferencesKey("logo_path")
        val HEADER_COLOR_HEX = stringPreferencesKey("header_color_hex")
        val TWO_COLUMN_MCQ = booleanPreferencesKey("two_column_mcq")
        val INCLUDE_ANSWER_KEY = booleanPreferencesKey("include_answer_key")
        val DEFAULT_SET_CODE = stringPreferencesKey("default_set_code")
    }

    val profileFlow: Flow<InstitutionProfile> = context.institutionDataStore.data.map { prefs ->
        InstitutionProfile(
            name = prefs[Keys.NAME] ?: "আদর্শ বিদ্যাপীঠ ও কলেজ",
            subtitle = prefs[Keys.SUBTITLE] ?: "ঢাকা, বাংলাদেশ",
            eiin = prefs[Keys.EIIN] ?: "",
            showEiin = prefs[Keys.SHOW_EIIN] ?: false,
            defaultExamTitle = prefs[Keys.EXAM_TITLE] ?: "বার্ষিক মূল্যায়ন পরীক্ষা ২০২৬",
            defaultInstructions = prefs[Keys.INSTRUCTIONS]
                ?: "সবগুলো প্রশ্নের উত্তর দাও। প্রতিটি বহুনির্বাচনি প্রশ্নের মান সমান।",
            watermarkText = prefs[Keys.WATERMARK_TEXT] ?: "",
            showWatermark = prefs[Keys.SHOW_WATERMARK] ?: false,
            showLogo = prefs[Keys.SHOW_LOGO] ?: true,
            logoPath = prefs[Keys.LOGO_PATH] ?: "",
            headerColorHex = prefs[Keys.HEADER_COLOR_HEX] ?: "#0B6B4F",
            twoColumnMcqPdf = prefs[Keys.TWO_COLUMN_MCQ] ?: true,
            includeAnswerKeyDefault = prefs[Keys.INCLUDE_ANSWER_KEY] ?: true,
            defaultSetCode = prefs[Keys.DEFAULT_SET_CODE] ?: "ক"
        )
    }

    suspend fun saveProfile(profile: InstitutionProfile) {
        context.institutionDataStore.edit { prefs ->
            prefs[Keys.NAME] = profile.name
            prefs[Keys.SUBTITLE] = profile.subtitle
            prefs[Keys.EIIN] = profile.eiin
            prefs[Keys.SHOW_EIIN] = profile.showEiin
            prefs[Keys.EXAM_TITLE] = profile.defaultExamTitle
            prefs[Keys.INSTRUCTIONS] = profile.defaultInstructions
            prefs[Keys.WATERMARK_TEXT] = profile.watermarkText
            prefs[Keys.SHOW_WATERMARK] = profile.showWatermark
            prefs[Keys.SHOW_LOGO] = profile.showLogo
            prefs[Keys.LOGO_PATH] = profile.logoPath
            prefs[Keys.HEADER_COLOR_HEX] = profile.headerColorHex
            prefs[Keys.TWO_COLUMN_MCQ] = profile.twoColumnMcqPdf
            prefs[Keys.INCLUDE_ANSWER_KEY] = profile.includeAnswerKeyDefault
            prefs[Keys.DEFAULT_SET_CODE] = profile.defaultSetCode
        }
    }

    suspend fun saveLogoFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val logosDir = File(context.filesDir, "logos")
            if (!logosDir.exists()) logosDir.mkdirs()
            val outFile = File(logosDir, "institution_logo_${System.currentTimeMillis()}.jpg")
            // Clean up older logo files
            logosDir.listFiles()?.forEach { old ->
                if (old.name != outFile.name) old.delete()
            }
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
