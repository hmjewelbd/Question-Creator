package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.InstitutionProfile
import com.example.data.SyllabusCatalog
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.InstitutionHeaderPreview
import com.example.ui.components.SectionCard
import java.io.File

@Composable
fun InstitutionScreen(
    savedProfile: InstitutionProfile,
    viewModel: MainViewModel,
    contentPadding: PaddingValues = PaddingValues()
) {
    BackHandler { viewModel.selectTab(AppTab.GENERATOR) }

    var draft by remember { mutableStateOf(savedProfile) }
    LaunchedEffect(savedProfile) {
        draft = savedProfile.copy(
            logoPath = savedProfile.logoPath,
            showLogo = savedProfile.showLogo
        )
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.pickInstitutionLogo(uri)
        }
    }

    val logoFile = remember(draft.logoPath) {
        if (draft.logoPath.isNotBlank()) File(draft.logoPath).takeIf { it.exists() } else null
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
            item {
                Text(
                    text = "প্রতিষ্ঠানের ব্র্যান্ডিং ও হেডার",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "প্রতিটি PDF ও প্রিন্ট করা প্রশ্নপত্রে এই লোগো, নাম ও সেটিংস স্বয়ংক্রিয়ভাবে যুক্ত হবে",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live miniature header preview
            item {
                InstitutionHeaderPreview(
                    profile = draft,
                    examTitle = draft.defaultExamTitle,
                    className = "নবম-দশম শ্রেণি",
                    subject = "পদার্থবিজ্ঞান",
                    timeText = "১ ঘণ্টা",
                    totalMarksText = "৩০",
                    setCode = draft.defaultSetCode
                )
            }

            // Logo & Name Card
            item {
                SectionCard(
                    title = "লোগো ও প্রতিষ্ঠানের পরিচয়",
                    icon = Icons.Rounded.AccountBalance
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (logoFile != null) {
                                AsyncImage(
                                    model = logoFile,
                                    contentDescription = "প্রতিষ্ঠানের লোগো",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("pick_logo_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (logoFile != null) "লোগো পরিবর্তন" else "লোগো যোগ করুন")
                            }
                            if (logoFile != null) {
                                OutlinedButton(
                                    onClick = { viewModel.removeInstitutionLogo() },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("লোগো সরান", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { draft = draft.copy(name = it) },
                        label = { Text("প্রতিষ্ঠানের নাম (হাইলাইট হবে)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("institution_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.subtitle,
                        onValueChange = { draft = draft.copy(subtitle = it) },
                        label = { Text("ঠিকানা / উপশিরোনাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draft.eiin,
                            onValueChange = { draft = draft.copy(eiin = it) },
                            label = { Text("EIIN নম্বর (ঐচ্ছিক)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("দেখান", style = MaterialTheme.typography.labelSmall)
                            Switch(
                                checked = draft.showEiin,
                                onCheckedChange = { draft = draft.copy(showEiin = it) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.defaultExamTitle,
                        onValueChange = { draft = draft.copy(defaultExamTitle = it) },
                        label = { Text("ডিফল্ট পরীক্ষার শিরোনাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SyllabusCatalog.examTitlePresets) { preset ->
                            FilterChip(
                                selected = draft.defaultExamTitle == preset,
                                onClick = { draft = draft.copy(defaultExamTitle = preset) },
                                label = { Text(preset) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.defaultInstructions,
                        onValueChange = { draft = draft.copy(defaultInstructions = it) },
                        label = { Text("ডিফল্ট বিশেষ নির্দেশনা") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Styling & PDF Options Card
            item {
                SectionCard(
                    title = "হাইলাইট রঙ, জলছাপ ও PDF স্টাইল",
                    icon = Icons.Rounded.Palette
                ) {
                    Text("হেডার হাইলাইট রঙ", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SyllabusCatalog.headerAccentPresets.forEach { (hex, label) ->
                            val swatchColor = remember(hex) { Color(android.graphics.Color.parseColor(hex)) }
                            val selected = draft.headerColorHex.equals(hex, ignoreCase = true)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                        .clickable { draft = draft.copy(headerColorHex = hex) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = label, tint = Color.White)
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("ডিফল্ট সেট কোড", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SyllabusCatalog.setCodes.forEach { code ->
                            FilterChip(
                                selected = draft.defaultSetCode == code,
                                onClick = { draft = draft.copy(defaultSetCode = code) },
                                label = { Text(code) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PDF-এ জলছাপ (Watermark) দেখান", style = MaterialTheme.typography.bodyMedium)
                            Text("প্রতিষ্ঠানের নাম হালকা ছায়ায় থাকবে", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = draft.showWatermark,
                            onCheckedChange = { draft = draft.copy(showWatermark = it) }
                        )
                    }
                    if (draft.showWatermark) {
                        OutlinedTextField(
                            value = draft.watermarkText,
                            onValueChange = { draft = draft.copy(watermarkText = it) },
                            label = { Text("জলছাপ লেখা (খালি রাখলে প্রতিষ্ঠানের নাম)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("২-কলাম বোর্ড স্টাইল MCQ (PDF)", style = MaterialTheme.typography.bodyMedium)
                                Text("কম পৃষ্ঠায় বেশি প্রশ্ন প্রিন্ট করতে উপযোগী", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = draft.twoColumnMcqPdf,
                            onCheckedChange = { draft = draft.copy(twoColumnMcqPdf = it) }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { viewModel.saveInstitutionProfile(draft) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_institution_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("প্রতিষ্ঠানের তথ্য সেভ করুন", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
