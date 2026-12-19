package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

class PaperRepository(private val paperDao: PaperDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val paperAdapter = moshi.adapter(QuestionPaper::class.java)

    val allPapers: Flow<List<SavedPaperEntity>> = paperDao.getAllPapers()

    suspend fun savePaper(paper: QuestionPaper, existingId: Long = 0L): Long {
        val normalized = paper.copy(totalMarks = paper.recomputeTotalMarks())
        val entity = SavedPaperEntity(
            id = existingId,
            title = normalized.title.ifBlank { "${normalized.subject} প্রশ্নপত্র" },
            className = normalized.className,
            subject = normalized.subject,
            chapter = normalized.chapter,
            totalMarks = normalized.totalMarks,
            totalQuestions = normalized.totalQuestionItems,
            difficulty = normalized.difficulty,
            language = normalized.language,
            paperJson = paperAdapter.toJson(normalized),
            createdAt = System.currentTimeMillis()
        )
        return paperDao.insertPaper(entity)
    }

    fun decodePaper(entity: SavedPaperEntity): QuestionPaper? {
        return try {
            paperAdapter.fromJson(entity.paperJson)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deletePaper(id: Long) {
        paperDao.deletePaperById(id)
    }
}
