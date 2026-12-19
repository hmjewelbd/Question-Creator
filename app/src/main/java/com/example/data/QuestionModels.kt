package com.example.data

import com.example.util.toBengaliDigits
import com.squareup.moshi.JsonClass

enum class SourceMode(val labelBn: String) {
    SYLLABUS("সিলেবাস"),
    CUSTOM("নিজে লিখুন"),
    PDF("PDF আপলোড")
}

enum class DifficultyLevel(val labelBn: String, val promptDesc: String) {
    EASY("সহজ", "Easy / foundational recall and direct textbook understanding"),
    MEDIUM("মাধ্যম", "Medium / balanced standard school and board exam level"),
    HARD("কঠিন", "Hard / analytical, application-heavy, board-challenging level"),
    MIXED("মিশ্র", "Mixed / realistic NCTB board distribution (40% easy, 40% medium, 20% hard)")
}

enum class PaperLanguage(val labelBn: String, val isEnglishPaper: Boolean) {
    BANGLA("বাংলা", false),
    ENGLISH("English", true),
    BILINGUAL("দ্বিভাষিক", false)
}

@JsonClass(generateAdapter = true)
data class SimpleMcqItem(
    val id: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = "",
    val marks: Int = 1
)

@JsonClass(generateAdapter = true)
data class MultiCompletionMcqItem(
    val id: String = "",
    val questionStem: String = "",
    val statements: List<String> = emptyList(), // i, ii, iii
    val leadLine: String = "নিচের কোনটি সঠিক?",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = "",
    val marks: Int = 1
)

@JsonClass(generateAdapter = true)
data class SituationSetGroup(
    val id: String = "",
    val stimulus: String = "",
    val instruction: String = "",
    val questions: List<SimpleMcqItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ShortQuestionItem(
    val id: String = "",
    val question: String = "",
    val sampleAnswer: String = "",
    val marks: Int = 2
)

@JsonClass(generateAdapter = true)
data class CreativeQuestionPart(
    val label: String = "", // ক, খ, গ, ঘ
    val question: String = "",
    val marks: Int = 1,
    val keyPoint: String = ""
)

@JsonClass(generateAdapter = true)
data class CreativeQuestionItem(
    val id: String = "",
    val stimulus: String = "",
    val parts: List<CreativeQuestionPart> = emptyList(),
    val totalMarks: Int = 10
)

@JsonClass(generateAdapter = true)
data class QuestionPaper(
    val title: String = "",
    val className: String = "",
    val subject: String = "",
    val chapter: String = "",
    val timeText: String = "১ ঘণ্টা",
    val totalMarks: Int = 0,
    val setCode: String = "ক",
    val examDateText: String = "",
    val instructions: String = "",
    val language: String = "BANGLA",
    val difficulty: String = "MIXED",
    val simpleMcqs: List<SimpleMcqItem> = emptyList(),
    val multiCompletionMcqs: List<MultiCompletionMcqItem> = emptyList(),
    val situationSets: List<SituationSetGroup> = emptyList(),
    val shortQuestions: List<ShortQuestionItem> = emptyList(),
    val creativeQuestions: List<CreativeQuestionItem> = emptyList(),
    val groundedSources: List<String> = emptyList()
) {
    val isEnglish: Boolean get() = language == PaperLanguage.ENGLISH.name

    val totalQuestionItems: Int
        get() = simpleMcqs.size +
            multiCompletionMcqs.size +
            situationSets.sumOf { it.questions.size } +
            shortQuestions.size +
            creativeQuestions.size

    fun recomputeTotalMarks(): Int {
        val simple = simpleMcqs.sumOf { it.marks }
        val multi = multiCompletionMcqs.sumOf { it.marks }
        val situation = situationSets.sumOf { group -> group.questions.sumOf { it.marks } }
        val shorts = shortQuestions.sumOf { it.marks }
        val creative = creativeQuestions.sumOf { cq ->
            if (cq.parts.isNotEmpty()) cq.parts.sumOf { it.marks } else cq.totalMarks
        }
        return simple + multi + situation + shorts + creative
    }
}

data class InstitutionProfile(
    val name: String = "আদর্শ বিদ্যাপীঠ ও কলেজ",
    val subtitle: String = "ঢাকা, বাংলাদেশ",
    val eiin: String = "",
    val showEiin: Boolean = false,
    val defaultExamTitle: String = "বার্ষিক মূল্যায়ন পরীক্ষা ২০২৬",
    val defaultInstructions: String = "সবগুলো প্রশ্নের উত্তর দাও। প্রতিটি বহুনির্বাচনি প্রশ্নের মান সমান।",
    val watermarkText: String = "",
    val showWatermark: Boolean = false,
    val showLogo: Boolean = true,
    val logoPath: String = "",
    val headerColorHex: String = "#0B6B4F",
    val twoColumnMcqPdf: Boolean = true,
    val includeAnswerKeyDefault: Boolean = true,
    val defaultSetCode: String = "ক"
)

data class GenerationConfig(
    val sourceMode: SourceMode = SourceMode.SYLLABUS,
    val selectedClass: String = "নবম-দশম শ্রেণি (SSC)",
    val selectedGroup: String = "সাধারণ / সকল",
    val selectedSubject: String = "পদার্থবিজ্ঞান",
    val selectedChapter: String = "অধ্যায় ২: গতি",
    val customClass: String = "",
    val customSubject: String = "",
    val customChapter: String = "",
    val extraTopicNotes: String = "",
    val pdfDisplayName: String = "",
    val pdfSizeBytes: Long = 0L,
    val pdfBytes: ByteArray? = null,
    val useGoogleSearch: Boolean = true,
    val language: PaperLanguage = PaperLanguage.BANGLA,
    val difficulty: DifficultyLevel = DifficultyLevel.MIXED,
    val simpleMcqCount: Int = 6,
    val multiCompletionMcqCount: Int = 2,
    val situationSetCount: Int = 1,
    val questionsPerSituationSet: Int = 2,
    val mcqMarksEach: Int = 1,
    val shortQuestionCount: Int = 3,
    val shortMarksEach: Int = 2,
    val creativeQuestionCount: Int = 1,
    val creativeMarksEach: Int = 10,
    val customTimeText: String = "",
    val examTitleOverride: String = "",
    val setCode: String = "ক",
    val includeAnswerKey: Boolean = true
) {
    val resolvedClass: String
        get() = when (sourceMode) {
            SourceMode.SYLLABUS -> selectedClass
            SourceMode.CUSTOM -> customClass.ifBlank { selectedClass }
            SourceMode.PDF -> customClass.ifBlank { selectedClass }
        }

    val resolvedSubject: String
        get() = when (sourceMode) {
            SourceMode.SYLLABUS -> selectedSubject
            SourceMode.CUSTOM -> customSubject.ifBlank { "অন্যান্য বিষয়" }
            SourceMode.PDF -> customSubject.ifBlank { pdfDisplayName.substringBeforeLast('.').ifBlank { "PDF ডকুমেন্ট" } }
        }

    val resolvedChapter: String
        get() = when (sourceMode) {
            SourceMode.SYLLABUS -> selectedChapter
            SourceMode.CUSTOM -> customChapter.ifBlank { "নির্বাচিত অধ্যায়সমূহ" }
            SourceMode.PDF -> customChapter.ifBlank { "আপলোডকৃত PDF অংশ" }
        }

    val totalMcqCount: Int
        get() = simpleMcqCount + multiCompletionMcqCount + (situationSetCount * questionsPerSituationSet)

    val calculatedTotalMarks: Int
        get() = (totalMcqCount * mcqMarksEach) +
            (shortQuestionCount * shortMarksEach) +
            (creativeQuestionCount * creativeMarksEach)

    val suggestedTimeMinutes: Int
        get() = (totalMcqCount * 1) + (shortQuestionCount * 5) + (creativeQuestionCount * 22)

    val resolvedTimeText: String
        get() = if (customTimeText.isNotBlank()) {
            customTimeText
        } else {
            val mins = suggestedTimeMinutes.coerceAtLeast(10)
            val hrs = mins / 60
            val rem = mins % 60
            if (language == PaperLanguage.ENGLISH) {
                when {
                    hrs > 0 && rem > 0 -> "$hrs hr $rem min"
                    hrs > 0 -> "$hrs hr"
                    else -> "$mins min"
                }
            } else {
                val hBn = hrs.toBengaliDigits()
                val rBn = rem.toBengaliDigits()
                val mBn = mins.toBengaliDigits()
                when {
                    hrs > 0 && rem > 0 -> "$hBn ঘণ্টা $rBn মিনিট"
                    hrs > 0 -> "$hBn ঘণ্টা"
                    else -> "$mBn মিনিট"
                }
            }
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GenerationConfig) return false
        return sourceMode == other.sourceMode &&
            selectedClass == other.selectedClass &&
            selectedGroup == other.selectedGroup &&
            selectedSubject == other.selectedSubject &&
            selectedChapter == other.selectedChapter &&
            customClass == other.customClass &&
            customSubject == other.customSubject &&
            customChapter == other.customChapter &&
            extraTopicNotes == other.extraTopicNotes &&
            pdfDisplayName == other.pdfDisplayName &&
            pdfSizeBytes == other.pdfSizeBytes &&
            (pdfBytes?.contentEquals(other.pdfBytes) ?: (other.pdfBytes == null)) &&
            useGoogleSearch == other.useGoogleSearch &&
            language == other.language &&
            difficulty == other.difficulty &&
            simpleMcqCount == other.simpleMcqCount &&
            multiCompletionMcqCount == other.multiCompletionMcqCount &&
            situationSetCount == other.situationSetCount &&
            questionsPerSituationSet == other.questionsPerSituationSet &&
            mcqMarksEach == other.mcqMarksEach &&
            shortQuestionCount == other.shortQuestionCount &&
            shortMarksEach == other.shortMarksEach &&
            creativeQuestionCount == other.creativeQuestionCount &&
            creativeMarksEach == other.creativeMarksEach &&
            customTimeText == other.customTimeText &&
            examTitleOverride == other.examTitleOverride &&
            setCode == other.setCode &&
            includeAnswerKey == other.includeAnswerKey
    }

    override fun hashCode(): Int {
        var result = sourceMode.hashCode()
        result = 31 * result + selectedClass.hashCode()
        result = 31 * result + selectedSubject.hashCode()
        result = 31 * result + selectedChapter.hashCode()
        result = 31 * result + (pdfBytes?.contentHashCode() ?: 0)
        result = 31 * result + simpleMcqCount
        result = 31 * result + multiCompletionMcqCount
        result = 31 * result + situationSetCount
        result = 31 * result + shortQuestionCount
        result = 31 * result + creativeQuestionCount
        return result
    }
}
