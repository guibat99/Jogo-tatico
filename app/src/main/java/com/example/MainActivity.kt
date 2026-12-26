package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.AppScreen
import com.example.data.MatchPhase
import com.example.engine.ClockTowerGLView
import com.example.ui.CharacterModelSheet
import com.example.ui.CombatScreen
import com.example.ui.GameViewModel
import com.example.ui.HudEditorScreen
import com.example.ui.LobbyScreen
import com.example.ui.MatchOverOverlay
import com.example.ui.PauseOverlay
import com.example.ui.RoundEndBanner
import com.example.ui.SensitivitySheet
import com.example.ui.ShopOverlay
import com.example.ui.StatsModal
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            MyApplicationTheme {
                val screen by viewModel.screen.collectAsState()
                val snapshot by viewModel.snapshot.collectAsState()
                val sensitivity by viewModel.sensitivity.collectAsState()
                val hudLayouts by viewModel.hudLayouts.collectAsState()
                val stats by viewModel.stats.collectAsState()
                val showSensitivity by viewModel.showSensitivity.collectAsState()
                val showCharacterModal by viewModel.showCharacterModal.collectAsState()
                val showStats by viewModel.showStats.collectAsState()
                val showPause by viewModel.showPause.collectAsState()
                val showShop by viewModel.showShop.collectAsState()
                val characterModel by viewModel.characterModel.collectAsState()
                val glbInfo by viewModel.glbInfo.collectAsState()
                val glbLoading by viewModel.glbLoading.collectAsState()
                val glbError by viewModel.glbError.collectAsState()

                val glbPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importGlb(uri)
                    }
                }

                BackHandler(enabled = screen != AppScreen.LOBBY || showSensitivity || showStats || showCharacterModal) {
                    viewModel.handleBackPress()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (screen) {
                        AppScreen.LOBBY -> {
                            LobbyScreen(
                                stats = stats,
                                settings = sensitivity,
                                characterModel = characterModel,
                                onPlay = { viewModel.startGame(it) },
                                onOpenSensitivity = { viewModel.openSensitivity() },
                                onOpenHudEditor = { viewModel.openHudEditor(fromMatch = false) },
                                onOpenCharacter = { viewModel.openCharacterModal() },
                                onOpenStats = { viewModel.openStats() }
                            )
                        }

                        AppScreen.PLAYING -> {
                            // Live 3D OpenGL ES 2.0 Clock Tower world
                            ClockTowerGLView(
                                world = viewModel.world,
                                glbState = viewModel.glbState,
                                modifier = Modifier.fillMaxSize()
                            )

                            CombatScreen(
                                world = viewModel.world,
                                snapshot = snapshot,
                                hudLayouts = hudLayouts,
                                settings = sensitivity,
                                onOpenShop = { viewModel.openShop() },
                                onPause = { viewModel.togglePause() }
                            )

                            if (showShop && (snapshot.phase == MatchPhase.BUY_PHASE || snapshot.mode == com.example.data.GameMode.TRAINING_CAPA)) {
                                ShopOverlay(
                                    snapshot = snapshot,
                                    onBuyWeapon = { viewModel.buyWeapon(it) },
                                    onBuyArmor = { viewModel.buyArmor(it) },
                                    onReadyOrClose = { endBuy -> viewModel.closeShop(endBuy) }
                                )
                            }

                            if (snapshot.phase == MatchPhase.ROUND_END) {
                                RoundEndBanner(snapshot)
                            }

                            if (snapshot.phase == MatchPhase.MATCH_OVER) {
                                MatchOverOverlay(
                                    snapshot = snapshot,
                                    onPlayAgain = { viewModel.startGame(snapshot.mode) },
                                    onBackToLobby = { viewModel.returnToLobby() }
                                )
                            }

                            if (showPause) {
                                PauseOverlay(
                                    onResume = { viewModel.togglePause() },
                                    onOpenSensitivity = { viewModel.openSensitivity() },
                                    onOpenHudEditor = { viewModel.openHudEditor(fromMatch = true) },
                                    onExitToLobby = { viewModel.returnToLobby() }
                                )
                            }
                        }

                        AppScreen.HUD_EDITOR -> {
                            HudEditorScreen(
                                initialLayouts = hudLayouts,
                                onSave = { viewModel.saveHudLayouts(it) },
                                onReset = { viewModel.resetHudLayouts() },
                                onClose = { viewModel.closeHudEditor() }
                            )
                        }
                    }

                    if (showSensitivity) {
                        SensitivitySheet(
                            settings = sensitivity,
                            onChange = { viewModel.updateSensitivity(it) },
                            onClose = { viewModel.closeSensitivity() }
                        )
                    }

                    if (showStats) {
                        StatsModal(
                            stats = stats,
                            onClose = { viewModel.closeStats() }
                        )
                    }

                    if (showCharacterModal) {
                        CharacterModelSheet(
                            settings = characterModel,
                            glbInfo = glbInfo,
                            loading = glbLoading,
                            errorMessage = glbError,
                            onChange = { viewModel.updateCharacterModel(it) },
                            onImportGlb = {
                                glbPickerLauncher.launch(arrayOf("model/gltf-binary", "application/octet-stream", "*/*"))
                            },
                            onRemoveGlb = { viewModel.removeCustomGlb() },
                            onClose = { viewModel.closeCharacterModal() }
                        )
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
