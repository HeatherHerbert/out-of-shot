package uk.heatherherbert.outofshot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import uk.heatherherbert.outofshot.data.preferences.PromoPreferences
import uk.heatherherbert.outofshot.ui.editor.EditorScreen
import uk.heatherherbert.outofshot.ui.editor.EditorViewModel
import uk.heatherherbert.outofshot.ui.home.HomeScreen
import uk.heatherherbert.outofshot.ui.home.HomeViewModel
import uk.heatherherbert.outofshot.ui.picker.MediaPickerScreen
import uk.heatherherbert.outofshot.ui.picker.MediaPickerViewModel
import uk.heatherherbert.outofshot.ui.theme.OutOfShotTheme

private const val ROUTE_HOME = "home"
private const val ROUTE_PICKER_NEW = "picker_new"
private const val ROUTE_PICKER_APPEND = "picker_append"
private const val ROUTE_EDITOR = "editor"

/** Single-activity entry point hosting Out of Shot's Compose navigation graph. */
@AndroidEntryPoint
@UnstableApi
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var promoPreferences: PromoPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            lifecycleScope.launch {
                promoPreferences.recordAppLaunch()
            }
        }
        enableEdgeToEdge()
        setContent {
            OutOfShotTheme {
                OutOfShotApp()
            }
        }
    }
}

@UnstableApi
@Composable
private fun OutOfShotApp() {
    val navController = rememberNavController()
    val editorViewModel: EditorViewModel = hiltViewModel()

    NavHost(navController = navController, startDestination = ROUTE_HOME) {
        composable(ROUTE_HOME) {
            val homeViewModel: HomeViewModel = hiltViewModel()
            val drafts by homeViewModel.drafts.collectAsStateWithLifecycle()
            val showTeleprompterPromo by homeViewModel.showTeleprompterPromo
                .collectAsStateWithLifecycle()
            HomeScreen(
                drafts = drafts,
                showTeleprompterPromo = showTeleprompterPromo,
                onDismissTeleprompterPromo = homeViewModel::dismissTeleprompterPromo,
                onNewProject = { navController.navigate(ROUTE_PICKER_NEW) },
                onOpenDraft = { draftId ->
                    editorViewModel.loadDraft(draftId)
                    navController.navigate(ROUTE_EDITOR)
                },
                onRenameDraft = homeViewModel::renameDraft,
                onDuplicateDraft = homeViewModel::duplicateDraft,
                onDeleteDraft = homeViewModel::deleteDraft,
            )
        }

        composable(ROUTE_PICKER_NEW) {
            val pickerViewModel: MediaPickerViewModel = hiltViewModel()
            val pickerState by pickerViewModel.uiState.collectAsStateWithLifecycle()
            MediaPickerScreen(
                uiState = pickerState,
                onFilterChange = pickerViewModel::loadMedia,
                onAlbumChange = pickerViewModel::selectAlbum,
                onToggleItem = pickerViewModel::toggleSelection,
                onConfirm = { items ->
                    editorViewModel.startNewProject(items)
                    pickerViewModel.clearSelection()
                    navController.navigate(ROUTE_EDITOR) {
                        popUpTo(ROUTE_HOME)
                    }
                },
                onPickBlank = {
                    editorViewModel.startBlankProject()
                    navController.navigate(ROUTE_EDITOR) {
                        popUpTo(ROUTE_HOME)
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(ROUTE_PICKER_APPEND) {
            val pickerViewModel: MediaPickerViewModel = hiltViewModel()
            val pickerState by pickerViewModel.uiState.collectAsStateWithLifecycle()
            MediaPickerScreen(
                uiState = pickerState,
                onFilterChange = pickerViewModel::loadMedia,
                onAlbumChange = pickerViewModel::selectAlbum,
                onToggleItem = pickerViewModel::toggleSelection,
                onConfirm = { items ->
                    editorViewModel.appendClips(items)
                    pickerViewModel.clearSelection()
                    navController.popBackStack()
                },
                onPickBlank = {
                    editorViewModel.appendBlankClip()
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(ROUTE_EDITOR) {
            val uiState by editorViewModel.uiState.collectAsStateWithLifecycle()
            val exportState by editorViewModel.exportState.collectAsStateWithLifecycle()
            EditorScreen(
                uiState = uiState,
                exportState = exportState,
                viewModel = editorViewModel,
                onBack = { navController.popBackStack(ROUTE_HOME, inclusive = false) },
                onAddClipPicker = { navController.navigate(ROUTE_PICKER_APPEND) },
            )
        }
    }
}
