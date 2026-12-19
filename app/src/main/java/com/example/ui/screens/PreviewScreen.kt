package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.InstitutionProfile
import com.example.data.QuestionPaper
import com.example.data.ShortQuestionItem
import com.example.data.SimpleMcqItem
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.InstitutionHeaderPreview
import com.example.ui.theme.ExamAnswerBg
import com.example.ui.theme.ExamAnswerGreen
import com.example.ui.theme.ExamFolioBorder
import com.example.ui.theme.ExamFolioInk
import com.example.ui.theme.ExamFolioMuted
import com.example.ui.theme.ExamFolioPaper
import com.example.ui.theme.NotoSerifBengaliFontFamily
import com.example.util.formatNumberForLanguage
import com.example.util.optionLabelBengali
import com.example.util.romanLabel
import com.example.util.toBengaliDigits

@Composable
fun PreviewScreen(
    paper: QuestionPaper?,
    institution: InstitutionProfile,
    showAnswers: Boolean,
    includeAnswerKeyInExport: Boolean,
    viewModel: MainViewModel,
    contentPadding: PaddingValues = PaddingValues()
) {
    BackHandler { viewModel.selectTab(AppTab.GENERATOR) }

    val context = LocalContext.current
    var pendingOnlyAnswerKey by remember { mutableStateOf(false) }
    var editingHeader by remember { mutableStateOf(false) }
    var editingSimpleMcq by remember { mutableStateOf<SimpleMcqItem?>(null) }
    var editingShortQ by remember { mutableStateOf<ShortQuestionItem?>(null) }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val stream = context.contentResolver.openOutputStream(uri)
            if (stream != null) {
                viewModel.exportPdfToStream(stream, pendingOnlyAnswerKey)
            } else {
                viewModel.showMessage("ফাইল তৈরি করা যায়নি।")
            }
        }
    }

    if (paper == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_papers_1797694361657),
                    contentDescription = "কোনো প্রশ্নপত্র এখনো তৈরি করা হয়নি",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(190.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "এখনো কোনো প্রশ্নপত্র খোলা নেই",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "নতুন প্রশ্নপত্র তৈরি করুন অথবা সংরক্ষিত তালিকা থেকে পুরোনো প্রশ্নপত্র খুলুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(onClick = { viewModel.selectTab(AppTab.GENERATOR) }) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("প্রশ্নপত্র তৈরি করুন")
                }
            }
        }
        return
    }

    if (editingHeader) {
        EditPaperHeaderDialog(
            paper = paper,
            onDismiss = { editingHeader = false },
            onSave = { updated ->
                viewModel.updateActivePaper { updated }
                editingHeader = false
            }
        )
    }

    editingSimpleMcq?.let { item ->
        EditSimpleMcqDialog(
            item = item,
            isEnglish = paper.isEnglish,
            onDismiss = { editingSimpleMcq = null },
            onSave = { updated ->
                viewModel.updateSimpleMcq(updated)
                editingSimpleMcq = null
            }
        )
    }

    editingShortQ?.let { item ->
        EditShortQuestionDialog(
            item = item,
            onDismiss = { editingShortQ = null },
            onSave = { updated ->
                viewModel.updateShortQuestion(updated)
                editingShortQ = null
            }
        )
    }

    val isEn = paper.isEnglish
    val accentColor = remember(institution.headerColorHex) {
        try {
            Color(android.graphics.Color.parseColor(institution.headerColorHex))
        } catch (_: Exception) {
            Color(0xFF0B6B4F)
        }
    }

    // Track sequential MCQ numbering
    var runningMcqNum = 0

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = contentPadding.calculateTopPadding() + 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Action Toolbar Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    pendingOnlyAnswerKey = false
                                    pdfCreateLauncher.launch("${paper.subject}_প্রশ্নপত্র.pdf")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = { viewModel.printActivePdf(context, onlyAnswerKey = false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("print_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("প্রিন্ট")
                            }
                            OutlinedButton(
                                onClick = { viewModel.shareActivePdf(context, onlyAnswerKey = false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("শেয়ার")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = showAnswers,
                                onClick = { viewModel.toggleShowAnswersInPreview() },
                                leadingIcon = {
                                    Icon(
                                        if (showAnswers) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("উত্তর দেখুন") }
                            )
                            FilterChip(
                                selected = includeAnswerKeyInExport,
                                onClick = { viewModel.setIncludeAnswerKeyInExport(!includeAnswerKeyInExport) },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("PDF-এ উত্তরপত্র") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    pendingOnlyAnswerKey = true
                                    pdfCreateLauncher.launch("${paper.subject}_উত্তরপত্র.pdf")
                                },
                                label = { Text("শুধু উত্তরপত্র PDF") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { editingHeader = true },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("হেডার এডিট") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.saveActivePaperEdits() },
                                leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("সেভ করুন") }
                            )
                        }
                    }
                }
            }

            // Grounded Google Sources Chip Bar (when used)
            if (paper.groundedSources.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "তথ্যসূত্র:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        paper.groundedSources.forEach { src ->
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = src,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Printed A4 Paper Folio Preview
            item {
                val totalMarks = paper.recomputeTotalMarks()
                InstitutionHeaderPreview(
                    profile = institution,
                    examTitle = paper.title,
                    className = paper.className,
                    subject = paper.subject,
                    timeText = paper.timeText,
                    totalMarksText = formatNumberForLanguage(totalMarks, !isEn),
                    setCode = paper.setCode,
                    isEnglish = isEn
                )
            }

            // Simple + MultiCompletion + SituationSet MCQ Section
            if (paper.simpleMcqs.isNotEmpty() || paper.multiCompletionMcqs.isNotEmpty() || paper.situationSets.isNotEmpty()) {
                item {
                    FolioSectionBanner(
                        title = if (isEn) "Part A: Multiple Choice Questions (MCQ)" else "ক-বিভাগ: বহুনির্বাচনি অভীক্ষা (MCQ)",
                        accentColor = accentColor
                    )
                }

                // Simple MCQs
                paper.simpleMcqs.forEach { mcq ->
                    val number = ++runningMcqNum
                    item(key = "simple_${mcq.id}") {
                        FolioItemCard {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "${formatNumberForLanguage(number, !isEn)}। ${mcq.question}",
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = ExamFolioInk,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { editingSimpleMcq = mcq }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "MCQ এডিট", modifier = Modifier.size(18.dp), tint = ExamFolioMuted)
                                }
                                IconButton(onClick = { viewModel.deleteSimpleMcq(mcq.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "MCQ মুছুন", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            mcq.options.forEachIndexed { idx, opt ->
                                val isCorrect = showAnswers && idx == mcq.correctIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .background(
                                            if (isCorrect) ExamAnswerBg else Color.Transparent,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${optionLabelBengali(idx, isEn)}) $opt",
                                        fontFamily = NotoSerifBengaliFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCorrect) ExamAnswerGreen else ExamFolioInk
                                    )
                                }
                            }
                            if (showAnswers && mcq.explanation.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "ব্যাখ্যা: ${mcq.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ExamAnswerGreen
                                )
                            }
                        }
                    }
                }

                // Multiple Completion MCQs
                paper.multiCompletionMcqs.forEach { mcq ->
                    val number = ++runningMcqNum
                    item(key = "multi_${mcq.id}") {
                        FolioItemCard {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "${formatNumberForLanguage(number, !isEn)}। ${mcq.questionStem}",
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = ExamFolioInk,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteMultiMcq(mcq.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            mcq.statements.forEachIndexed { idx, stmt ->
                                Text(
                                    text = "${romanLabel(idx)}. $stmt",
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontSize = 13.5.sp,
                                    color = ExamFolioInk,
                                    modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = mcq.leadLine,
                                fontFamily = NotoSerifBengaliFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = ExamFolioInk
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            mcq.options.forEachIndexed { idx, opt ->
                                val isCorrect = showAnswers && idx == mcq.correctIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .background(if (isCorrect) ExamAnswerBg else Color.Transparent, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${optionLabelBengali(idx, isEn)}) $opt",
                                        fontFamily = NotoSerifBengaliFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCorrect) ExamAnswerGreen else ExamFolioInk
                                    )
                                }
                            }
                            if (showAnswers && mcq.explanation.isNotBlank()) {
                                Text(
                                    text = "ব্যাখ্যা: ${mcq.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ExamAnswerGreen,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Situation Set MCQs
                paper.situationSets.forEach { group ->
                    item(key = "sit_stim_${group.id}") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF3F6F3),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = group.instruction.ifBlank { "নিচের উদ্দীপকটি পড়ে প্রশ্নগুলোর উত্তর দাও:" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = group.stimulus,
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontSize = 13.5.sp,
                                    color = ExamFolioInk
                                )
                            }
                        }
                    }
                    group.questions.forEach { mcq ->
                        val number = ++runningMcqNum
                        item(key = "sit_q_${mcq.id}") {
                            FolioItemCard {
                                Text(
                                    text = "${formatNumberForLanguage(number, !isEn)}। ${mcq.question}",
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = ExamFolioInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                mcq.options.forEachIndexed { idx, opt ->
                                    val isCorrect = showAnswers && idx == mcq.correctIndex
                                    Text(
                                        text = "${optionLabelBengali(idx, isEn)}) $opt",
                                        fontFamily = NotoSerifBengaliFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCorrect) ExamAnswerGreen else ExamFolioInk,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isCorrect) ExamAnswerBg else Color.Transparent, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Short Questions
            if (paper.shortQuestions.isNotEmpty()) {
                item {
                    FolioSectionBanner(
                        title = if (isEn) "Part B: Short Answer Questions" else "খ-বিভাগ: সংক্ষিপ্ত প্রশ্ন",
                        accentColor = accentColor
                    )
                }
                paper.shortQuestions.forEachIndexed { idx, sq ->
                    item(key = "short_${sq.id}") {
                        FolioItemCard {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "${formatNumberForLanguage(idx + 1, !isEn)}। ${sq.question}",
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = ExamFolioInk,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = formatNumberForLanguage(sq.marks, !isEn),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                IconButton(onClick = { editingShortQ = sq }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "এডিট", modifier = Modifier.size(18.dp), tint = ExamFolioMuted)
                                }
                                IconButton(onClick = { viewModel.deleteShortQuestion(sq.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (showAnswers && sq.sampleAnswer.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "নমুনা উত্তর: ${sq.sampleAnswer}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ExamAnswerGreen
                                )
                            }
                        }
                    }
                }
            }

            // Creative Questions (CQ)
            if (paper.creativeQuestions.isNotEmpty()) {
                item {
                    FolioSectionBanner(
                        title = if (isEn) "Part C: Creative Questions (CQ)" else "গ-বিভাগ: সৃজনশীল প্রশ্ন (CQ)",
                        accentColor = accentColor
                    )
                }
                paper.creativeQuestions.forEachIndexed { idx, cq ->
                    item(key = "cq_${cq.id}") {
                        FolioItemCard {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "উদ্দীপক ${formatNumberForLanguage(idx + 1, !isEn)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteCreativeQuestion(cq.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "CQ মুছুন", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF3F6F3),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = cq.stimulus,
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontSize = 13.5.sp,
                                    color = ExamFolioInk,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            cq.parts.forEach { part ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${part.label}) ${part.question}",
                                        fontFamily = NotoSerifBengaliFontFamily,
                                        fontSize = 13.5.sp,
                                        color = ExamFolioInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "[${formatNumberForLanguage(part.marks, !isEn)}]",
                                        fontFamily = NotoSerifBengaliFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = ExamFolioInk
                                    )
                                }
                                if (showAnswers && part.keyPoint.isNotBlank()) {
                                    Text(
                                        text = "সংকেত: ${part.keyPoint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ExamAnswerGreen,
                                        modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Add Question buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.addBlankSimpleMcq() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("MCQ যোগ")
                    }
                    OutlinedButton(
                        onClick = { viewModel.addBlankShortQuestion() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("সংক্ষিপ্ত যোগ")
                    }
                }
            }
        }
    }
}

@Composable
private fun FolioSectionBanner(title: String, accentColor: Color) {
    Column(modifier = Modifier.padding(top = 6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = accentColor,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(3.dp))
        HorizontalDivider(thickness = 1.5.dp, color = accentColor)
    }
}

@Composable
private fun FolioItemCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ExamFolioPaper,
        border = BorderStroke(1.dp, ExamFolioBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            content()
        }
    }
}
