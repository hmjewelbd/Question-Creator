package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.QuestionPaper
import com.example.data.ShortQuestionItem
import com.example.data.SimpleMcqItem
import com.example.data.SyllabusCatalog
import com.example.util.optionLabelBengali

@Composable
fun EditPaperHeaderDialog(
    paper: QuestionPaper,
    onDismiss: () -> Unit,
    onSave: (QuestionPaper) -> Unit
) {
    var title by remember { mutableStateOf(paper.title) }
    var className by remember { mutableStateOf(paper.className) }
    var subject by remember { mutableStateOf(paper.subject) }
    var chapter by remember { mutableStateOf(paper.chapter) }
    var timeText by remember { mutableStateOf(paper.timeText) }
    var setCode by remember { mutableStateOf(paper.setCode) }
    var instructions by remember { mutableStateOf(paper.instructions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("প্রশ্নপত্রের তথ্য এডিট করুন") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("পরীক্ষার নাম") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text("শ্রেণি") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("বিষয়") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("অধ্যায় / টপিক") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timeText, onValueChange = { timeText = it }, label = { Text("সময়") }, modifier = Modifier.fillMaxWidth())
                Text("সেট কোড")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SyllabusCatalog.setCodes.forEach { code ->
                        FilterChip(selected = setCode == code, onClick = { setCode = code }, label = { Text(code) })
                    }
                }
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("বিশেষ নির্দেশনা") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    paper.copy(
                        title = title.trim(),
                        className = className.trim(),
                        subject = subject.trim(),
                        chapter = chapter.trim(),
                        timeText = timeText.trim(),
                        setCode = setCode,
                        instructions = instructions.trim()
                    )
                )
            }) { Text("আপডেট") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun EditSimpleMcqDialog(
    item: SimpleMcqItem,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onSave: (SimpleMcqItem) -> Unit
) {
    var question by remember { mutableStateOf(item.question) }
    var opt0 by remember { mutableStateOf(item.options.getOrElse(0) { "" }) }
    var opt1 by remember { mutableStateOf(item.options.getOrElse(1) { "" }) }
    var opt2 by remember { mutableStateOf(item.options.getOrElse(2) { "" }) }
    var opt3 by remember { mutableStateOf(item.options.getOrElse(3) { "" }) }
    var correctIndex by remember { mutableIntStateOf(item.correctIndex) }
    var explanation by remember { mutableStateOf(item.explanation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MCQ এডিট করুন") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("প্রশ্ন") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt0, onValueChange = { opt0 = it }, label = { Text("বিকল্প ${optionLabelBengali(0, isEnglish)}") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("বিকল্প ${optionLabelBengali(1, isEnglish)}") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("বিকল্প ${optionLabelBengali(2, isEnglish)}") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("বিকল্প ${optionLabelBengali(3, isEnglish)}") }, modifier = Modifier.fillMaxWidth())
                Text("সঠিক উত্তর")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { idx ->
                        FilterChip(
                            selected = correctIndex == idx,
                            onClick = { correctIndex = idx },
                            label = { Text(optionLabelBengali(idx, isEnglish)) }
                        )
                    }
                }
                OutlinedTextField(value = explanation, onValueChange = { explanation = it }, label = { Text("ব্যাখ্যা (ঐচ্ছিক)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    item.copy(
                        question = question.trim(),
                        options = listOf(opt0.trim(), opt1.trim(), opt2.trim(), opt3.trim()),
                        correctIndex = correctIndex,
                        explanation = explanation.trim()
                    )
                )
            }) { Text("সেভ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun EditShortQuestionDialog(
    item: ShortQuestionItem,
    onDismiss: () -> Unit,
    onSave: (ShortQuestionItem) -> Unit
) {
    var question by remember { mutableStateOf(item.question) }
    var answer by remember { mutableStateOf(item.sampleAnswer) }
    var marksText by remember { mutableStateOf(item.marks.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("সংক্ষিপ্ত প্রশ্ন এডিট করুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("প্রশ্ন") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = answer, onValueChange = { answer = it }, label = { Text("নমুনা উত্তর") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = marksText, onValueChange = { marksText = it.filter(Char::isDigit) }, label = { Text("মান") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    item.copy(
                        question = question.trim(),
                        sampleAnswer = answer.trim(),
                        marks = marksText.toIntOrNull()?.coerceAtLeast(1) ?: item.marks
                    )
                )
            }) { Text("সেভ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
