package com.zametki.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zametki.app.ui.editor.NoteEditorScreen
import com.zametki.app.ui.editor.NoteEditorViewModel
import com.zametki.app.ui.home.HomeScreen
import com.zametki.app.ui.home.HomeViewModel
import com.zametki.app.ui.theme.ZametkiTheme
import kotlinx.coroutines.launch

private sealed interface AppScreen {
    data object Home : AppScreen
    data class Editor(
        val noteId: Long,
        val preselectedCategoryId: Long?,
        val sessionKey: Long = System.nanoTime()
    ) : AppScreen
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val app = application as ZametkiApp

        setContent {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.factory(
                    repository = app.notesRepository,
                    prefs = app.preferencesRepository
                )
            )
            val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val isDark = homeState.settings.isDarkTheme

            LaunchedEffect(isDark) {
                if (isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        )
                    )
                }
            }

            ZametkiTheme(darkTheme = isDark) {
                ZametkiRootNavigation(
                    app = app,
                    homeViewModel = homeViewModel
                )
            }
        }
    }
}

@Composable
private fun ZametkiRootNavigation(
    app: ZametkiApp,
    homeViewModel: HomeViewModel
) {
    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            if (targetState is AppScreen.Editor) {
                (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(240)) { -it / 6 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 6 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "screen_transition"
    ) { screen ->
        when (screen) {
            is AppScreen.Home -> {
                HomeScreen(
                    viewModel = homeViewModel,
                    onOpenNewNote = { activeCategoryId ->
                        currentScreen = AppScreen.Editor(
                            noteId = 0L,
                            preselectedCategoryId = activeCategoryId
                        )
                    },
                    onOpenExistingNote = { id ->
                        currentScreen = AppScreen.Editor(
                            noteId = id,
                            preselectedCategoryId = null
                        )
                    },
                    snackbarHostState = snackbarHostState
                )
            }

            is AppScreen.Editor -> {
                val editorViewModel: NoteEditorViewModel = viewModel(
                    key = "editor_${screen.noteId}_${screen.sessionKey}",
                    factory = NoteEditorViewModel.factory(
                        noteId = screen.noteId,
                        defaultCategoryId = screen.preselectedCategoryId,
                        repository = app.notesRepository
                    )
                )
                NoteEditorScreen(
                    viewModel = editorViewModel,
                    onNavigateBack = {
                        currentScreen = AppScreen.Home
                    },
                    onDeleteExistingNote = { idToDelete ->
                        currentScreen = AppScreen.Home
                        homeViewModel.deleteSingleNoteWithUndo(idToDelete) {
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Заметка удалена",
                                    actionLabel = "Отменить",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    homeViewModel.undoDelete()
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}
