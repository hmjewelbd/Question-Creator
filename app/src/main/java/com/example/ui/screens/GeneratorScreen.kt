package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DifficultyLevel
import com.example.data.GenerationConfig
import com.example.data.InstitutionProfile
import com.example.data.PaperLanguage
import com.example.data.SourceMode
import com.example.data.SyllabusCatalog
import com.example.ui.GenerationUiState
import com.example.ui.MainViewModel
import com.example.ui.components.CountStepperRow
import com.example.ui.components.GeneratingProgressDialog
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionCard
import com.example.util.formatFileSize
import com.example.util.toBengaliDigits

@Composable
fun GeneratorScreen(
    config: GenerationConfig,
    institution: InstitutionProfile,
    generationState: GenerationUiState,
    viewModel: MainViewModel,
    contentPadding: PaddingValues = PaddingValues()
) {
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadPdfFromUri(uri)
    }

    var marksDialogTarget by remember { mutableStateOf<String?>(null) }

    val selectedClassObj = remember(config.selectedClass) {
        SyllabusCatalog.classes.firstOrNull { it.name == config.selectedClass }
            ?: SyllabusCatalog.classes.first()
    }
    val subjectOptions = remember(selectedClassObj) {
        selectedClassObj.subjects.map { it.name }
    }
    val selectedSubjectObj = remember(selectedClassObj, config.selectedSubject) {
        selectedClassObj.subjects.firstOrNull { it.name == config.selectedSubject }
            ?: selectedClassObj.subjects.first()
    }
    val chapterOptions = remember(selectedSubjectObj) {
        selectedSubjectObj.chapters
    }

    if (generationState is GenerationUiState.Loading) {
        GeneratingProgressDialog(stageMessage = generationState.stageMessage)
    }

    if (generationState is GenerationUiState.Error) {
        AlertDialog(
            onDismissRequest = { viewModel.clearError() },
            title = { Text("প্রশ্নপত্র তৈরি ব্যর্থ হয়েছে") },
            text = { Text(generationState.message) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearError() }) {
                    Text("ঠিক আছে")
                }
            }
        )
    }

    marksDialogTarget?.let { target ->
        val (title, currentVal, choices) = when (target) {
            "mcq" -> Triple("প্রতিটি MCQ প্রশ্নের মান", config.mcqMarksEach, listOf(1, 2))
            "short" -> Triple("প্রতিটি সংক্ষিপ্ত প্রশ্নের মান", config.shortMarksEach, listOf(1, 2, 3, 4, 5))
            else -> Triple("প্রতিটি সৃজনশীল প্রশ্নের মান", config.creativeMarksEach, listOf(5, 8, 10))
        }
        AlertDialog(
            onDismissRequest = { marksDialogTarget = null },
            title = { Text(title) },
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    choices.forEach { m ->
                        FilterChip(
                            selected = m == currentVal,
                            onClick = {
                                viewModel.updateConfig {
                                    when (target) {
                                        "mcq" -> it.copy(mcqMarksEach = m)
                                        "short" -> it.copy(shortMarksEach = m)
                                        else -> it.copy(creativeMarksEach = m)
                                    }
                                }
                                marksDialogTarget = null
                            },
                            label = { Text(m.toBengaliDigits()) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { marksDialogTarget = null }) { Text("বন্ধ করুন") }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Editorial Hero Banner
            item {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0B6B4F)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_banner_1797694361784),
                            contentDescription = "NCTB প্রশ্নপত্র নির্মাতা ব্যানার",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color(0xFF064C37).copy(alpha = 0.96f),
                                            0.55f to Color(0xFF0B6B4F).copy(alpha = 0.85f),
                                            1.0f to Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = Color(0xFFF9E8C4).copy(alpha = 0.95f)
                            ) {
                                Text(
                                    text = "NCTB সিলেবাস • PDF ও প্রিন্ট",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF312000),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "স্মার্ট প্রশ্নপত্র তৈরি করুন",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${institution.name} এর জন্য মুহূর্তেই মানসম্মত প্রশ্ন",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // Quick Presets Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "দ্রুত টেমপ্লেট (এক ট্যাপে সেট)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.applyQuickPreset("ক্লাস টেস্ট (১০ MCQ)", 7, 2, 1, 0, 0, DifficultyLevel.EASY)
                            },
                            label = { Text("ক্লাস টেস্ট ১০ MCQ") },
                            modifier = Modifier.testTag("preset_class_test")
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.applyQuickPreset("বোর্ড MCQ (১৫ টি)", 9, 4, 1, 0, 0, DifficultyLevel.MIXED)
                            },
                            label = { Text("বোর্ড স্টাইল ১৫ MCQ") },
                            modifier = Modifier.testTag("preset_board_mcq")
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.applyQuickPreset("সৃজনশীল ও সংক্ষিপ্ত", 0, 0, 0, 4, 2, DifficultyLevel.MEDIUM)
                            },
                            label = { Text("সৃজনশীল + সংক্ষিপ্ত") },
                            modifier = Modifier.testTag("preset_cq_short")
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.applyQuickPreset("পূর্ণাঙ্গ মিশ্র পরীক্ষা", 6, 2, 1, 3, 2, DifficultyLevel.MIXED)
                            },
                            label = { Text("পূর্ণাঙ্গ মিশ্র") },
                            modifier = Modifier.testTag("preset_full_mixed")
                        )
                    }
                }
            }

            // Source Selection Card
            item {
                SectionCard(
                    title = "উৎস নির্বাচন করুন",
                    subtitle = "সিলেবাস থেকে বাছাই করুন, নিজে লিখুন অথবা PDF আপলোড করুন",
                    icon = Icons.Rounded.MenuBook
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourceMode.entries.forEach { mode ->
                            val selected = config.sourceMode == mode
                            val icon = when (mode) {
                                SourceMode.SYLLABUS -> Icons.Rounded.MenuBook
                                SourceMode.CUSTOM -> Icons.Rounded.EditNote
                                SourceMode.PDF -> Icons.Rounded.PictureAsPdf
                            }
                            Surface(
                                onClick = { viewModel.selectSourceMode(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("source_mode_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = mode.labelBn,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = mode.labelBn,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (config.sourceMode) {
                        SourceMode.SYLLABUS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                PickerDropdownField(
                                    label = "শ্রেণি / স্তর (NCTB)",
                                    selectedValue = config.selectedClass,
                                    options = SyllabusCatalog.classes.map { it.name },
                                    onSelected = { viewModel.selectClass(it) },
                                    testTag = "class_dropdown"
                                )
                                PickerDropdownField(
                                    label = "বিষয়",
                                    selectedValue = config.selectedSubject,
                                    options = subjectOptions,
                                    onSelected = { viewModel.selectSubject(it) },
                                    testTag = "subject_dropdown"
                                )
                                PickerDropdownField(
                                    label = "অধ্যায় / টপিক",
                                    selectedValue = config.selectedChapter,
                                    options = chapterOptions,
                                    onSelected = { ch -> viewModel.updateConfig { it.copy(selectedChapter = ch) } },
                                    testTag = "chapter_dropdown"
                                )
                            }
                        }

                        SourceMode.CUSTOM -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = config.customClass,
                                    onValueChange = { v -> viewModel.updateConfig { it.copy(customClass = v) } },
                                    label = { Text("শ্রেণি লিখুন (যেমন: ৯ম শ্রেণি, ডিগ্রি)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_class_input")
                                )
                                OutlinedTextField(
                                    value = config.customSubject,
                                    onValueChange = { v -> viewModel.updateConfig { it.copy(customSubject = v) } },
                                    label = { Text("বিষয় লিখুন (যেমন: বাংলা ২য় পত্র)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_subject_input")
                                )
                                OutlinedTextField(
                                    value = config.customChapter,
                                    onValueChange = { v -> viewModel.updateConfig { it.copy(customChapter = v) } },
                                    label = { Text("অধ্যায় বা নির্দিষ্ট টপিক লিখুন") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_chapter_input")
                                )
                            }
                        }

                        SourceMode.PDF -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (config.pdfBytes == null) {
                                    OutlinedButton(
                                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(72.dp)
                                            .testTag("upload_pdf_button")
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text("PDF ফাইল বেছে নিন", fontWeight = FontWeight.Bold)
                                            Text(
                                                "বইয়ের অধ্যায় বা নোট (সর্বোচ্চ ২০ MB)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = config.pdfDisplayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = formatFileSize(config.pdfSizeBytes),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                )
                                            }
                                            IconButton(onClick = { viewModel.clearPdf() }) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "PDF সরান",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = config.customSubject,
                                    onValueChange = { v -> viewModel.updateConfig { it.copy(customSubject = v) } },
                                    label = { Text("বিষয়ের নাম (ঐচ্ছিক)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = config.customChapter,
                                    onValueChange = { v -> viewModel.updateConfig { it.copy(customChapter = v) } },
                                    label = { Text("কোন অধ্যায়/পৃষ্ঠা থেকে প্রশ্ন হবে? (ঐচ্ছিক)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = config.extraTopicNotes,
                        onValueChange = { v -> viewModel.updateConfig { it.copy(extraTopicNotes = v) } },
                        label = { Text("অতিরিক্ত নির্দেশনা (ঐচ্ছিক — যেমন: গাণিতিক সমস্যা বেশি দাও)") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extra_notes_input")
                    )

                    // Optional Google Search grounding switch
                    AnimatedVisibility(visible = config.sourceMode != SourceMode.PDF) {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "গুগল সার্চ থেকে তথ্য যাচাই",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = "নির্দিষ্ট শ্রেণি ও অধ্যায়ের সাম্প্রতিক তথ্য এনে প্রশ্ন তৈরি করবে",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Switch(
                                        checked = config.useGoogleSearch,
                                        onCheckedChange = { checked ->
                                            viewModel.updateConfig { it.copy(useGoogleSearch = checked) }
                                        },
                                        modifier = Modifier.testTag("google_search_toggle")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Question Breakdown Card
            item {
                SectionCard(
                    title = "প্রশ্নের ধরন ও সংখ্যা নির্ধারণ",
                    subtitle = "প্রতিটি আইটেমের সংখ্যা ও নম্বর আলাদাভাবে ঠিক করুন",
                    icon = Icons.Rounded.Tune
                ) {
                    CountStepperRow(
                        label = "সাধারণ বহুনির্বাচনি (MCQ)",
                        helper = "৪টি বিকল্পসহ (ক, খ, গ, ঘ)",
                        count = config.simpleMcqCount,
                        marksEach = config.mcqMarksEach,
                        onMarksClick = { marksDialogTarget = "mcq" },
                        onDecrement = {
                            viewModel.updateConfig { it.copy(simpleMcqCount = (it.simpleMcqCount - 1).coerceAtLeast(0)) }
                        },
                        onIncrement = {
                            viewModel.updateConfig { it.copy(simpleMcqCount = (it.simpleMcqCount + 1).coerceAtMost(30)) }
                        },
                        testTagPrefix = "simple_mcq"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    CountStepperRow(
                        label = "বহুপদী সমাপ্তিসূচক MCQ",
                        helper = "i., ii., iii. তথ্যভিত্তিক (নিচের কোনটি সঠিক?)",
                        count = config.multiCompletionMcqCount,
                        onDecrement = {
                            viewModel.updateConfig {
                                it.copy(multiCompletionMcqCount = (it.multiCompletionMcqCount - 1).coerceAtLeast(0))
                            }
                        },
                        onIncrement = {
                            viewModel.updateConfig {
                                it.copy(multiCompletionMcqCount = (it.multiCompletionMcqCount + 1).coerceAtMost(20))
                            }
                        },
                        testTagPrefix = "multi_mcq"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    CountStepperRow(
                        label = "অভিন্ন তথ্যভিত্তিক উদ্দীপক সেট",
                        helper = "প্রতিটি সেটে ${config.questionsPerSituationSet.toBengaliDigits()}টি সংযুক্ত MCQ থাকবে",
                        count = config.situationSetCount,
                        onDecrement = {
                            viewModel.updateConfig { it.copy(situationSetCount = (it.situationSetCount - 1).coerceAtLeast(0)) }
                        },
                        onIncrement = {
                            viewModel.updateConfig { it.copy(situationSetCount = (it.situationSetCount + 1).coerceAtMost(8)) }
                        },
                        testTagPrefix = "situation_set"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    CountStepperRow(
                        label = "সংক্ষিপ্ত প্রশ্ন",
                        helper = "জ্ঞানমূলক বা সংক্ষিপ্ত উত্তরধর্মী প্রশ্ন",
                        count = config.shortQuestionCount,
                        marksEach = config.shortMarksEach,
                        onMarksClick = { marksDialogTarget = "short" },
                        onDecrement = {
                            viewModel.updateConfig { it.copy(shortQuestionCount = (it.shortQuestionCount - 1).coerceAtLeast(0)) }
                        },
                        onIncrement = {
                            viewModel.updateConfig { it.copy(shortQuestionCount = (it.shortQuestionCount + 1).coerceAtMost(20)) }
                        },
                        testTagPrefix = "short_q"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    CountStepperRow(
                        label = "সৃজনশীল প্রশ্ন (CQ)",
                        helper = "উদ্দীপকসহ ক, খ, গ, ঘ চার অংশ",
                        count = config.creativeQuestionCount,
                        marksEach = config.creativeMarksEach,
                        onMarksClick = { marksDialogTarget = "cq" },
                        onDecrement = {
                            viewModel.updateConfig { it.copy(creativeQuestionCount = (it.creativeQuestionCount - 1).coerceAtLeast(0)) }
                        },
                        onIncrement = {
                            viewModel.updateConfig { it.copy(creativeQuestionCount = (it.creativeQuestionCount + 1).coerceAtMost(10)) }
                        },
                        testTagPrefix = "creative_q"
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "প্রশ্নের মান (কঠিন / সহজ)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyLevel.entries.forEach { diff ->
                            FilterChip(
                                selected = config.difficulty == diff,
                                onClick = { viewModel.updateConfig { it.copy(difficulty = diff) } },
                                label = { Text(diff.labelBn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("difficulty_${diff.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "প্রশ্নপত্রের ভাষা",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = config.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang.labelBn) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("language_${lang.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = config.customTimeText,
                            onValueChange = { v -> viewModel.updateConfig { it.copy(customTimeText = v) } },
                            label = { Text("সময় (অটো: ${config.resolvedTimeText})") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = config.examTitleOverride,
                            onValueChange = { v -> viewModel.updateConfig { it.copy(examTitleOverride = v) } },
                            label = { Text("পরীক্ষার নাম (ঐচ্ছিক)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "PDF ও প্রিন্টে আলাদা উত্তরপত্র যুক্ত করুন",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = config.includeAnswerKey,
                            onCheckedChange = { checked ->
                                viewModel.updateConfig { it.copy(includeAnswerKey = checked) }
                            }
                        )
                    }
                }
            }

            // Summary & Generate Action Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "মোট MCQ: ${config.totalMcqCount.toBengaliDigits()} | সংক্ষিপ্ত: ${config.shortQuestionCount.toBengaliDigits()} | CQ: ${config.creativeQuestionCount.toBengaliDigits()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "পূর্ণমান: ${config.calculatedTotalMarks.toBengaliDigits()} • সময়: ${config.resolvedTimeText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { viewModel.generateQuestionPaper() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("generate_paper_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "প্রশ্নপত্র তৈরি করুন",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
