package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.QuestionPaperGenerator
import com.example.data.AppDatabase
import com.example.data.CreativeQuestionItem
import com.example.data.DifficultyLevel
import com.example.data.GenerationConfig
import com.example.data.InstitutionPreferences
import com.example.data.InstitutionProfile
import com.example.data.MultiCompletionMcqItem
import com.example.data.PaperLanguage
import com.example.data.PaperRepository
import com.example.data.QuestionPaper
import com.example.data.SavedPaperEntity
import com.example.data.ShortQuestionItem
import com.example.data.SimpleMcqItem
import com.example.data.SourceMode
import com.example.data.SyllabusCatalog
import com.example.pdf.QuestionPaperPdfBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.UUID

private const val TAG = "MainViewModel"

enum class AppTab(val labelBn: String) {
    GENERATOR("তৈরি করুন"),
    PREVIEW("প্রিভিউ"),
    SAVED("সংরক্ষিত"),
    INSTITUTION("প্রতিষ্ঠান")
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(val stageMessage: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = PaperRepository(db.paperDao())
    private val institutionPrefs = InstitutionPreferences(application)
    private val generator = QuestionPaperGenerator()

    private val _currentTab = MutableStateFlow(AppTab.GENERATOR)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _config = MutableStateFlow(GenerationConfig())
    val config: StateFlow<GenerationConfig> = _config.asStateFlow()

    val institutionProfile: StateFlow<InstitutionProfile> = institutionPrefs.profileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = InstitutionProfile()
        )

    val savedPapers: StateFlow<List<SavedPaperEntity>> = repository.allPapers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _activePaper = MutableStateFlow<QuestionPaper?>(null)
    val activePaper: StateFlow<QuestionPaper?> = _activePaper.asStateFlow()

    private val _activeSavedId = MutableStateFlow(0L)
    val activeSavedId: StateFlow<Long> = _activeSavedId.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _showAnswersInPreview = MutableStateFlow(true)
    val showAnswersInPreview: StateFlow<Boolean> = _showAnswersInPreview.asStateFlow()

    private val _includeAnswerKeyInExport = MutableStateFlow(true)
    val includeAnswerKeyInExport: StateFlow<Boolean> = _includeAnswerKeyInExport.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearError() {
        _generationState.value = GenerationUiState.Idle
    }

    fun updateConfig(transform: (GenerationConfig) -> GenerationConfig) {
        _config.update(transform)
    }

    fun selectSourceMode(mode: SourceMode) {
        _config.update { it.copy(sourceMode = mode) }
    }

    fun selectClass(className: String) {
        val cls = SyllabusCatalog.classes.firstOrNull { it.name == className }
        val firstSubj = cls?.subjects?.firstOrNull()
        val firstChap = firstSubj?.chapters?.firstOrNull().orEmpty()
        _config.update {
            it.copy(
                selectedClass = className,
                selectedSubject = firstSubj?.name ?: it.selectedSubject,
                selectedChapter = firstChap,
                selectedGroup = firstSubj?.group ?: "সাধারণ / সকল"
            )
        }
    }

    fun selectSubject(subjectName: String) {
        val cls = SyllabusCatalog.classes.firstOrNull { it.name == _config.value.selectedClass }
        val subj = cls?.subjects?.firstOrNull { it.name == subjectName }
        _config.update {
            it.copy(
                selectedSubject = subjectName,
                selectedChapter = subj?.chapters?.firstOrNull().orEmpty(),
                selectedGroup = subj?.group ?: "সাধারণ / সকল"
            )
        }
    }

    fun applyQuickPreset(
        label: String,
        simpleMcq: Int,
        multiMcq: Int,
        situationSets: Int,
        shortQ: Int,
        creativeQ: Int,
        difficulty: DifficultyLevel = DifficultyLevel.MIXED
    ) {
        _config.update {
            it.copy(
                simpleMcqCount = simpleMcq,
                multiCompletionMcqCount = multiMcq,
                situationSetCount = situationSets,
                shortQuestionCount = shortQ,
                creativeQuestionCount = creativeQ,
                difficulty = difficulty,
                customTimeText = ""
            )
        }
        showMessage("প্রিসেট চালু হয়েছে: $label")
    }

    fun loadPdfFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val (name, size, bytes) = withContext(Dispatchers.IO) {
                    var fileName = "document.pdf"
                    var fileSize = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                            if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                        }
                    }
                    val readBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("PDF ফাইল পড়া যায়নি।")
                    if (fileSize == 0L) fileSize = readBytes.size.toLong()
                    Triple(fileName, fileSize, readBytes)
                }

                if (bytes.size > 20 * 1024 * 1024) {
                    showMessage("PDF ফাইলটি ২০ MB-এর বেশি! দয়া করে ছোট একটি PDF বেছে নিন।")
                    return@launch
                }

                _config.update {
                    it.copy(
                        sourceMode = SourceMode.PDF,
                        pdfDisplayName = name,
                        pdfSizeBytes = size,
                        pdfBytes = bytes
                    )
                }
                showMessage("PDF যুক্ত হয়েছে: $name")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read PDF", e)
                showMessage("PDF পড়তে সমস্যা হয়েছে: ${e.localizedMessage ?: "অজানা ত্রুটি"}")
            }
        }
    }

    fun clearPdf() {
        _config.update { it.copy(pdfDisplayName = "", pdfSizeBytes = 0L, pdfBytes = null) }
    }

    fun generateQuestionPaper() {
        val cfg = _config.value
        if (cfg.totalMcqCount + cfg.shortQuestionCount + cfg.creativeQuestionCount <= 0) {
            showMessage("অন্তত ১টি প্রশ্ন নির্ধারণ করুন।")
            return
        }
        if (cfg.sourceMode == SourceMode.PDF && cfg.pdfBytes == null) {
            showMessage("অনুগ্রহ করে প্রথমে একটি PDF ফাইল আপলোড করুন।")
            return
        }

        viewModelScope.launch {
            _generationState.value = GenerationUiState.Loading("প্রশ্নপত্র তৈরির প্রস্তুতি নেওয়া হচ্ছে…")
            try {
                val paper = generator.generatePaper(
                    config = cfg,
                    institution = institutionProfile.value,
                    onStageChanged = { msg ->
                        _generationState.value = GenerationUiState.Loading(msg)
                    }
                )
                val savedId = repository.savePaper(paper)
                _activePaper.value = paper
                _activeSavedId.value = savedId
                _includeAnswerKeyInExport.value = cfg.includeAnswerKey
                _generationState.value = GenerationUiState.Idle
                _currentTab.value = AppTab.PREVIEW
                showMessage("প্রশ্নপত্র সফলভাবে তৈরি ও সংরক্ষণ হয়েছে!")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Question paper generation timed out", e)
                _generationState.value = GenerationUiState.Error(
                    "সময় শেষ হয়েছে (টাইমআউট)। প্রশ্নের সংখ্যা কিছুটা কমিয়ে অথবা ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন।"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Question paper generation failed", e)
                _generationState.value = GenerationUiState.Error(
                    e.localizedMessage ?: "প্রশ্নপত্র তৈরি করা যায়নি। দয়া করে আবার চেষ্টা করুন।"
                )
            }
        }
    }

    fun updateActivePaper(transform: (QuestionPaper) -> QuestionPaper) {
        val current = _activePaper.value ?: return
        val updated = transform(current).let { it.copy(totalMarks = it.recomputeTotalMarks()) }
        _activePaper.value = updated
    }

    fun saveActivePaperEdits() {
        val current = _activePaper.value ?: return
        viewModelScope.launch {
            val id = repository.savePaper(current, _activeSavedId.value)
            _activeSavedId.value = id
            showMessage("পরিবর্তনগুলো সংরক্ষণ হয়েছে!")
        }
    }

    fun deleteSimpleMcq(id: String) = updateActivePaper { p ->
        p.copy(simpleMcqs = p.simpleMcqs.filterNot { it.id == id })
    }

    fun updateSimpleMcq(updatedItem: SimpleMcqItem) = updateActivePaper { p ->
        p.copy(simpleMcqs = p.simpleMcqs.map { if (it.id == updatedItem.id) updatedItem else it })
    }

    fun addBlankSimpleMcq() = updateActivePaper { p ->
        val newItem = SimpleMcqItem(
            id = UUID.randomUUID().toString(),
            question = "নতুন বহুনির্বাচনি প্রশ্ন লিখুন",
            options = listOf("বিকল্প ১", "বিকল্প ২", "বিকল্প ৩", "বিকল্প ৪"),
            correctIndex = 0,
            marks = 1
        )
        p.copy(simpleMcqs = p.simpleMcqs + newItem)
    }

    fun deleteMultiMcq(id: String) = updateActivePaper { p ->
        p.copy(multiCompletionMcqs = p.multiCompletionMcqs.filterNot { it.id == id })
    }

    fun updateMultiMcq(item: MultiCompletionMcqItem) = updateActivePaper { p ->
        p.copy(multiCompletionMcqs = p.multiCompletionMcqs.map { if (it.id == item.id) item else it })
    }

    fun deleteShortQuestion(id: String) = updateActivePaper { p ->
        p.copy(shortQuestions = p.shortQuestions.filterNot { it.id == id })
    }

    fun updateShortQuestion(item: ShortQuestionItem) = updateActivePaper { p ->
        p.copy(shortQuestions = p.shortQuestions.map { if (it.id == item.id) item else it })
    }

    fun addBlankShortQuestion() = updateActivePaper { p ->
        p.copy(
            shortQuestions = p.shortQuestions + ShortQuestionItem(
                id = UUID.randomUUID().toString(),
                question = "নতুন সংক্ষিপ্ত প্রশ্ন লিখুন",
                sampleAnswer = "",
                marks = 2
            )
        )
    }

    fun deleteCreativeQuestion(id: String) = updateActivePaper { p ->
        p.copy(creativeQuestions = p.creativeQuestions.filterNot { it.id == id })
    }

    fun updateCreativeQuestion(item: CreativeQuestionItem) = updateActivePaper { p ->
        p.copy(creativeQuestions = p.creativeQuestions.map { if (it.id == item.id) item else it })
    }

    fun toggleShowAnswersInPreview() {
        _showAnswersInPreview.value = !_showAnswersInPreview.value
    }

    fun setIncludeAnswerKeyInExport(include: Boolean) {
        _includeAnswerKeyInExport.value = include
    }

    fun openSavedPaper(entity: SavedPaperEntity) {
        val decoded = repository.decodePaper(entity)
        if (decoded != null) {
            _activePaper.value = decoded
            _activeSavedId.value = entity.id
            _currentTab.value = AppTab.PREVIEW
        } else {
            showMessage("প্রশ্নপত্রটি খোলা যায়নি।")
        }
    }

    fun duplicateSavedPaper(entity: SavedPaperEntity) {
        val decoded = repository.decodePaper(entity) ?: return
        viewModelScope.launch {
            repository.savePaper(decoded.copy(title = "${decoded.title} (কপি)"), 0L)
            showMessage("প্রশ্নপত্রের কপি তৈরি হয়েছে।")
        }
    }

    fun deleteSavedPaper(id: Long) {
        viewModelScope.launch {
            repository.deletePaper(id)
            if (_activeSavedId.value == id) {
                _activeSavedId.value = 0L
            }
            showMessage("সংরক্ষিত প্রশ্নপত্র মুছে ফেলা হয়েছে।")
        }
    }

    fun saveInstitutionProfile(profile: InstitutionProfile) {
        viewModelScope.launch {
            institutionPrefs.saveProfile(profile)
            showMessage("প্রতিষ্ঠানের তথ্য সংরক্ষিত হয়েছে!")
        }
    }

    fun pickInstitutionLogo(uri: Uri) {
        viewModelScope.launch {
            val savedPath = institutionPrefs.saveLogoFromUri(uri)
            if (savedPath != null) {
                institutionPrefs.saveProfile(institutionProfile.value.copy(logoPath = savedPath, showLogo = true))
                showMessage("প্রতিষ্ঠানের লোগো আপডেট হয়েছে!")
            } else {
                showMessage("লোগো সেভ করা যায়নি।")
            }
        }
    }

    fun removeInstitutionLogo() {
        viewModelScope.launch {
            institutionPrefs.saveProfile(institutionProfile.value.copy(logoPath = "", showLogo = false))
            showMessage("লোগো সরানো হয়েছে।")
        }
    }

    fun exportPdfToStream(outputStream: OutputStream, onlyAnswerKey: Boolean) {
        val paper = _activePaper.value ?: return
        val institution = institutionProfile.value
        val includeKey = _includeAnswerKeyInExport.value
        viewModelScope.launch {
            try {
                QuestionPaperPdfBuilder.savePdfToOutputStream(
                    context = getApplication(),
                    paper = paper,
                    institution = institution,
                    includeAnswerKey = includeKey,
                    onlyAnswerKey = onlyAnswerKey,
                    outputStream = outputStream
                )
                outputStream.close()
                showMessage(if (onlyAnswerKey) "উত্তরপত্র PDF সেভ হয়েছে!" else "প্রশ্নপত্র PDF সফলভাবে সেভ হয়েছে!")
            } catch (e: Exception) {
                Log.e(TAG, "PDF export failed", e)
                showMessage("PDF সেভ ব্যর্থ হয়েছে: ${e.localizedMessage ?: "ত্রুটি"}")
            }
        }
    }

    fun shareActivePdf(activityContext: Context, onlyAnswerKey: Boolean) {
        val paper = _activePaper.value ?: return
        val institution = institutionProfile.value
        val includeKey = _includeAnswerKeyInExport.value
        viewModelScope.launch {
            try {
                val file = QuestionPaperPdfBuilder.createShareablePdfFile(
                    context = getApplication(),
                    paper = paper,
                    institution = institution,
                    includeAnswerKey = includeKey,
                    onlyAnswerKey = onlyAnswerKey
                )
                QuestionPaperPdfBuilder.sharePdfFile(
                    context = activityContext,
                    file = file,
                    title = "${paper.subject} - ${paper.title}"
                )
            } catch (e: Exception) {
                Log.e(TAG, "PDF share failed", e)
                showMessage("PDF শেয়ার করা যায়নি: ${e.localizedMessage ?: "ত্রুটি"}")
            }
        }
    }

    fun printActivePdf(activityContext: Context, onlyAnswerKey: Boolean) {
        val paper = _activePaper.value ?: return
        QuestionPaperPdfBuilder.printPaper(
            context = activityContext,
            paper = paper,
            institution = institutionProfile.value,
            includeAnswerKey = _includeAnswerKeyInExport.value,
            onlyAnswerKey = onlyAnswerKey
        )
    }

    fun setLanguage(lang: PaperLanguage) {
        _config.update { it.copy(language = lang) }
    }
}
