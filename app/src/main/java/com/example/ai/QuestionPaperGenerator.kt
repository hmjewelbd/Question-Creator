package com.example.ai

import android.util.Log
import com.example.data.DifficultyLevel
import com.example.data.GenerationConfig
import com.example.data.InstitutionProfile
import com.example.data.PaperLanguage
import com.example.data.QuestionPaper
import com.example.data.SimpleMcqItem
import com.example.data.MultiCompletionMcqItem
import com.example.data.SituationSetGroup
import com.example.data.ShortQuestionItem
import com.example.data.CreativeQuestionItem
import com.example.data.CreativeQuestionPart
import com.example.data.SourceMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "QuestionPaperGen"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val SEARCH_TIMEOUT_MS = 18_000L
private const val MAX_INLINE_PDF_BYTES = 20L * 1024L * 1024L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private fun buildPaperSchema(): Schema {
    val simpleMcqSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Question text"),
            "options" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 answer options without letter prefixes like ক) or A)"
            ),
            "correctIndex" to Schema.integer(description = "0-based index of the correct option (0..3)"),
            "explanation" to Schema.string(description = "Brief accurate explanation of the correct answer")
        )
    )

    val multiCompletionSchema = Schema.obj(
        properties = mapOf(
            "questionStem" to Schema.string(description = "Opening question line or short context"),
            "statements" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 statements (without i., ii., iii. prefixes)"
            ),
            "leadLine" to Schema.string(description = "Usually 'নিচের কোনটি সঠিক?' or 'Which of the following is correct?'"),
            "options" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 combination choices like 'i ও ii', 'i ও iii', 'ii ও iii', 'i, ii ও iii'"
            ),
            "correctIndex" to Schema.integer(description = "0-based index of the correct combination (0..3)"),
            "explanation" to Schema.string(description = "Brief explanation justifying why those statements are correct")
        )
    )

    val situationSetSchema = Schema.obj(
        properties = mapOf(
            "stimulus" to Schema.string(description = "Shared passage, scenario, data, or uddipok"),
            "instruction" to Schema.string(description = "Short instruction like 'উপরের উদ্দীপকটি পড়ে নিচের প্রশ্নগুলোর উত্তর দাও:'"),
            "questions" to Schema.array(
                items = simpleMcqSchema,
                description = "Linked MCQ questions based strictly on the stimulus"
            )
        )
    )

    val shortQuestionSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Short/knowledge-based question text"),
            "sampleAnswer" to Schema.string(description = "Concise model answer or marking points")
        )
    )

    val creativePartSchema = Schema.obj(
        properties = mapOf(
            "label" to Schema.string(description = "Part label: ক, খ, গ, or ঘ (or a, b, c, d for English)"),
            "question" to Schema.string(description = "Sub-question text matching NCTB Bloom level"),
            "marks" to Schema.integer(description = "Marks allocated to this part (typically 1, 2, 3, 4)"),
            "keyPoint" to Schema.string(description = "Concise model answer / evaluation rubric point")
        )
    )

    val creativeQuestionSchema = Schema.obj(
        properties = mapOf(
            "stimulus" to Schema.string(description = "Rich realistic NCTB creative stem (উদ্দীপক)"),
            "parts" to Schema.array(
                items = creativePartSchema,
                description = "Exactly 4 parts: ক (1 mark), খ (2 marks), গ (3 marks), ঘ (4 marks)"
            )
        )
    )

    return Schema.obj(
        properties = mapOf(
            "paperTitle" to Schema.string(description = "Suggested exam title"),
            "simpleMcqs" to Schema.array(items = simpleMcqSchema),
            "multiCompletionMcqs" to Schema.array(items = multiCompletionSchema),
            "situationSets" to Schema.array(items = situationSetSchema),
            "shortQuestions" to Schema.array(items = shortQuestionSchema),
            "creativeQuestions" to Schema.array(items = creativeQuestionSchema)
        )
    )
}

class QuestionPaperGenerator {

    private val paperSchema by lazy { buildPaperSchema() }

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = paperSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            You are a senior Bangladesh NCTB (National Curriculum and Textbook Board) exam board question setter and educator.
            Produce authentic, factually verified, error-free exam papers strictly following Bangladesh board exam conventions.
            Rules:
            - Follow the exact requested count for EVERY question type. If a type count is 0, return an empty array for it.
            - For Simple MCQ (সাধারণ বহুনির্বাচনি): write clear questions with 4 plausible, distinct options (no option prefix letters).
            - For Multiple Completion MCQ (বহুপদী সমাপ্তিসূচক): always provide 3 statements (without i/ii/iii prefixes), a leadLine ("নিচের কোনটি সঠিক?"), and 4 combination options ("i ও ii", "i ও iii", "ii ও iii", "i, ii ও iii" or equivalent in English).
            - For Situation Set MCQ (অভিন্ন তথ্যভিত্তিক): provide a concise, realistic উদ্দীপক/scenario and the exact requested number of linked MCQs that genuinely require the stimulus.
            - For Short Questions (সংক্ষিপ্ত প্রশ্ন): clear focused questions with concise model answers.
            - For Creative Questions (সৃজনশীল / CQ): realistic উদ্দীপক followed by 4 parts:
              ক (জ্ঞানমূলক, 1 mark), খ (অনুধাবনমূলক, 2 marks), গ (প্রয়োগমূলক, 3 marks), ঘ (উচ্চতর দক্ষতামূলক, 4 marks)
              (scaled proportionally if custom marks per CQ differ).
            - Use pure, natural, grammatically impeccable Bengali when Bangla is requested (proper Unicode Bengali numerals where appropriate inside text), natural English when English is requested, or bilingual where requested.
            - Return raw valid JSON matching the schema strictly.
            """.trimIndent()
        )
    }

    private val primaryPaperModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackPaperModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val groundedSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
                maxOutputTokens = 1024
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    private val groundedSearchFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                maxOutputTokens = 1024
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    private suspend fun fetchGroundedSyllabusNotes(
        config: GenerationConfig
    ): Pair<String, List<String>> {
        val searchPrompt = """
            Find accurate, current Bangladesh NCTB curriculum syllabus facts, key definitions, important dates/formulas, and core learning outcomes for:
            Class: ${config.resolvedClass}
            Subject: ${config.resolvedSubject}
            Chapter/Topic: ${config.resolvedChapter}
            ${if (config.extraTopicNotes.isNotBlank()) "Additional focus: ${config.extraTopicNotes}" else ""}
            Summarize the verified core facts cleanly in concise bullet points for writing board-standard exam questions.
        """.trimIndent()

        return try {
            val response = runWithFallback(
                primary = groundedSearchModel,
                fallback = groundedSearchFallbackModel,
                primaryTimeoutMs = SEARCH_TIMEOUT_MS,
                fallbackTimeoutMs = SEARCH_TIMEOUT_MS
            ) { model ->
                model.generateContent(searchPrompt)
            }
            val notes = response.text.orEmpty().trim()
            val sources = mutableListOf<String>()
            response.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { chunk ->
                val title = chunk.web?.title?.trim()
                val uri = chunk.web?.uri?.trim()
                if (!title.isNullOrBlank()) {
                    sources.add(if (!uri.isNullOrBlank()) "$title" else title)
                }
            }
            notes to sources.distinct().take(4)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Optional Google Search grounding step skipped/failed: ${e.message}")
            "" to emptyList()
        }
    }

    suspend fun generatePaper(
        config: GenerationConfig,
        institution: InstitutionProfile,
        onStageChanged: (String) -> Unit
    ): QuestionPaper {
        val pdfBytes = config.pdfBytes
        if (config.sourceMode == SourceMode.PDF) {
            if (pdfBytes == null || pdfBytes.isEmpty()) {
                throw IllegalArgumentException("অনুগ্রহ করে প্রথমে একটি PDF ফাইল আপলোড করুন।")
            }
            if (pdfBytes.size.toLong() > MAX_INLINE_PDF_BYTES) {
                throw IllegalArgumentException("PDF ফাইলটির সাইজ ২০ MB-এর বেশি হতে পারবে না।")
            }
        }

        var groundedNotes = ""
        var groundedSources: List<String> = emptyList()
        if (config.useGoogleSearch && config.sourceMode != SourceMode.PDF) {
            onStageChanged("গুগল থেকে সিলেবাস ও নির্ভরযোগ্য তথ্য যাচাই করা হচ্ছে…")
            val (notes, sources) = fetchGroundedSyllabusNotes(config)
            groundedNotes = notes
            groundedSources = sources
        }

        onStageChanged("প্রশ্নপত্র ও উত্তরপত্র সাজানো হচ্ছে…")

        val languageInstruction = when (config.language) {
            PaperLanguage.BANGLA -> "Write ALL questions, options, stimuli, and answers strictly in natural standard Bengali (প্রমিত বাংলা)."
            PaperLanguage.ENGLISH -> "Write ALL questions, options, stimuli, and answers strictly in clear standard English."
            PaperLanguage.BILINGUAL -> "Write each question in Bengali followed by its concise English equivalent in parentheses."
        }

        val effectiveExamTitle = config.examTitleOverride.ifBlank { institution.defaultExamTitle }

        val userPromptText = buildString {
            appendLine("Create a complete, publication-ready Bangladesh exam question paper with these EXACT specifications:")
            appendLine("Exam Title: $effectiveExamTitle")
            appendLine("Class/Level: ${config.resolvedClass}")
            appendLine("Subject: ${config.resolvedSubject}")
            appendLine("Chapter/Topic: ${config.resolvedChapter}")
            if (config.extraTopicNotes.isNotBlank()) {
                appendLine("Teacher Instructions / Special Focus: ${config.extraTopicNotes}")
            }
            appendLine("Difficulty: ${config.difficulty.labelBn} (${config.difficulty.promptDesc})")
            appendLine("Language: $languageInstruction")
            appendLine()
            appendLine("EXACT QUESTION COUNTS REQUIRED:")
            appendLine("- simpleMcqs (সাধারণ বহুনির্বাচনি): ${config.simpleMcqCount} items")
            appendLine("- multiCompletionMcqs (বহুপদী সমাপ্তিসূচক): ${config.multiCompletionMcqCount} items")
            appendLine("- situationSets (অভিন্ন তথ্যভিত্তিক): ${config.situationSetCount} groups, each with EXACTLY ${config.questionsPerSituationSet} linked MCQ questions")
            appendLine("- shortQuestions (সংক্ষিপ্ত প্রশ্ন): ${config.shortQuestionCount} items (${config.shortMarksEach} marks each)")
            appendLine("- creativeQuestions (সৃজনশীল / CQ): ${config.creativeQuestionCount} items (${config.creativeMarksEach} marks each, divided into 4 parts)")
            if (config.sourceMode == SourceMode.PDF) {
                appendLine()
                appendLine("CRITICAL: Base EVERY question strictly on the attached PDF document content.")
            }
            if (groundedNotes.isNotBlank()) {
                appendLine()
                appendLine("VERIFIED CURRICULUM & WEB REFERENCE FACTS (use these accurately):")
                appendLine(groundedNotes)
            }
        }

        val promptContent = content {
            if (config.sourceMode == SourceMode.PDF && pdfBytes != null) {
                inlineData(pdfBytes, "application/pdf")
            }
            text(userPromptText)
        }

        val jsonString = runWithFallback(
            primary = primaryPaperModel,
            fallback = fallbackPaperModel
        ) { model ->
            val buffer = StringBuilder()
            var emittedStatus = false
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    if (!emittedStatus && buffer.length > 80) {
                        emittedStatus = true
                        onStageChanged("প্রশ্নগুলো ফরম্যাট ও যাচাই করা হচ্ছে…")
                    }
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("এআই থেকে কোনো প্রশ্নপত্র পাওয়া যায়নি। আবার চেষ্টা করুন।")
        }

        return parsePaperJson(
            jsonString = jsonString,
            config = config,
            institution = institution,
            groundedSources = groundedSources
        )
    }

    private fun parsePaperJson(
        jsonString: String,
        config: GenerationConfig,
        institution: InstitutionProfile,
        groundedSources: List<String>
    ): QuestionPaper {
        val root = JSONObject(jsonString)

        val simpleMcqs = root.optJSONArray("simpleMcqs").toSimpleMcqList(config.mcqMarksEach)
        val multiMcqs = root.optJSONArray("multiCompletionMcqs").toMultiMcqList(config.mcqMarksEach)
        val situationSets = root.optJSONArray("situationSets").toSituationSetList(config.mcqMarksEach)
        val shortQuestions = root.optJSONArray("shortQuestions").toShortQuestionList(config.shortMarksEach)
        val creativeQuestions = root.optJSONArray("creativeQuestions").toCreativeQuestionList(
            config.creativeMarksEach,
            config.language == PaperLanguage.ENGLISH
        )

        val paper = QuestionPaper(
            title = config.examTitleOverride.ifBlank {
                institution.defaultExamTitle.ifBlank { root.optString("paperTitle") }
            },
            className = config.resolvedClass,
            subject = config.resolvedSubject,
            chapter = config.resolvedChapter,
            timeText = config.resolvedTimeText,
            setCode = config.setCode,
            instructions = institution.defaultInstructions,
            language = config.language.name,
            difficulty = config.difficulty.name,
            simpleMcqs = simpleMcqs,
            multiCompletionMcqs = multiMcqs,
            situationSets = situationSets,
            shortQuestions = shortQuestions,
            creativeQuestions = creativeQuestions,
            groundedSources = groundedSources
        )
        return paper.copy(totalMarks = paper.recomputeTotalMarks())
    }

    private fun JSONArray?.toSimpleMcqList(marksEach: Int): List<SimpleMcqItem> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            val obj = optJSONObject(i) ?: return@mapNotNull null
            val opts = obj.optJSONArray("options").toStringList()
            SimpleMcqItem(
                id = UUID.randomUUID().toString(),
                question = obj.optString("question").trim(),
                options = if (opts.size >= 4) opts.take(4) else opts,
                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                explanation = obj.optString("explanation").trim(),
                marks = marksEach
            )
        }.filter { it.question.isNotBlank() }
    }

    private fun JSONArray?.toMultiMcqList(marksEach: Int): List<MultiCompletionMcqItem> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            val obj = optJSONObject(i) ?: return@mapNotNull null
            val statements = obj.optJSONArray("statements").toStringList()
            val opts = obj.optJSONArray("options").toStringList()
            MultiCompletionMcqItem(
                id = UUID.randomUUID().toString(),
                questionStem = obj.optString("questionStem").trim(),
                statements = statements,
                leadLine = obj.optString("leadLine", "নিচের কোনটি সঠিক?").trim(),
                options = if (opts.size >= 4) opts.take(4) else opts,
                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                explanation = obj.optString("explanation").trim(),
                marks = marksEach
            )
        }.filter { it.statements.isNotEmpty() || it.questionStem.isNotBlank() }
    }

    private fun JSONArray?.toSituationSetList(marksEach: Int): List<SituationSetGroup> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            val obj = optJSONObject(i) ?: return@mapNotNull null
            val questions = obj.optJSONArray("questions").toSimpleMcqList(marksEach)
            SituationSetGroup(
                id = UUID.randomUUID().toString(),
                stimulus = obj.optString("stimulus").trim(),
                instruction = obj.optString("instruction").trim(),
                questions = questions
            )
        }.filter { it.stimulus.isNotBlank() && it.questions.isNotEmpty() }
    }

    private fun JSONArray?.toShortQuestionList(marksEach: Int): List<ShortQuestionItem> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            val obj = optJSONObject(i) ?: return@mapNotNull null
            ShortQuestionItem(
                id = UUID.randomUUID().toString(),
                question = obj.optString("question").trim(),
                sampleAnswer = obj.optString("sampleAnswer").trim(),
                marks = marksEach
            )
        }.filter { it.question.isNotBlank() }
    }

    private fun JSONArray?.toCreativeQuestionList(
        marksEach: Int,
        isEnglish: Boolean
    ): List<CreativeQuestionItem> {
        if (this == null) return emptyList()
        val defaultLabels = if (isEnglish) listOf("a", "b", "c", "d") else listOf("ক", "খ", "গ", "ঘ")
        return (0 until length()).mapNotNull { i ->
            val obj = optJSONObject(i) ?: return@mapNotNull null
            val partsArr = obj.optJSONArray("parts")
            val parts = if (partsArr != null) {
                (0 until partsArr.length()).mapNotNull { j ->
                    val p = partsArr.optJSONObject(j) ?: return@mapNotNull null
                    CreativeQuestionPart(
                        label = p.optString("label", defaultLabels.getOrElse(j) { "${j + 1}" }).trim(),
                        question = p.optString("question").trim(),
                        marks = p.optInt("marks", (j + 1).coerceAtMost(4)),
                        keyPoint = p.optString("keyPoint").trim()
                    )
                }
            } else emptyList()

            val total = if (parts.isNotEmpty()) parts.sumOf { it.marks } else marksEach
            CreativeQuestionItem(
                id = UUID.randomUUID().toString(),
                stimulus = obj.optString("stimulus").trim(),
                parts = parts,
                totalMarks = total
            )
        }.filter { it.stimulus.isNotBlank() }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).map { optString(it).trim() }.filter { it.isNotBlank() }
    }
}
