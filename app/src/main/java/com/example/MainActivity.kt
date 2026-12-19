package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.InstitutionScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.SavedPapersScreen
import com.example.ui.theme.ProshnopotroTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            ProshnopotroTheme {
                ProshnopotroApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProshnopotroApp(viewModel: MainViewModel = viewModel()) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val institution by viewModel.institutionProfile.collectAsStateWithLifecycle()
    val savedPapers by viewModel.savedPapers.collectAsStateWithLifecycle()
    val activePaper by viewModel.activePaper.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val showAnswers by viewModel.showAnswersInPreview.collectAsStateWithLifecycle()
    val includeAnswerKey by viewModel.includeAnswerKeyInExport.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                AppTab.GENERATOR -> "প্রশ্নপত্র"
                                AppTab.PREVIEW -> "প্রিভিউ ও প্রিন্ট"
                                AppTab.SAVED -> "সংরক্ষিত প্রশ্নপত্র"
                                AppTab.INSTITUTION -> "প্রতিষ্ঠান সেটিংস"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.primary
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelBn
                                    )
                                },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelBn
                                    )
                                },
                                label = { Text(tab.labelBn) }
                            )
                        }
                    }
                }

                when (currentTab) {
                    AppTab.GENERATOR -> GeneratorScreen(
                        config = config,
                        institution = institution,
                        generationState = generationState,
                        viewModel = viewModel,
                        contentPadding = innerPadding
                    )

                    AppTab.PREVIEW -> PreviewScreen(
                        paper = activePaper,
                        institution = institution,
                        showAnswers = showAnswers,
                        includeAnswerKeyInExport = includeAnswerKey,
                        viewModel = viewModel,
                        contentPadding = innerPadding
                    )

                    AppTab.SAVED -> SavedPapersScreen(
                        papers = savedPapers,
                        viewModel = viewModel,
                        contentPadding = innerPadding
                    )

                    AppTab.INSTITUTION -> InstitutionScreen(
                        savedProfile = institution,
                        viewModel = viewModel,
                        contentPadding = innerPadding
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.GENERATOR -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    AppTab.PREVIEW -> if (selected) Icons.Rounded.Description else Icons.Outlined.Description
    AppTab.SAVED -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    AppTab.INSTITUTION -> if (selected) Icons.Rounded.AccountBalance else Icons.Outlined.AccountBalance
}
