package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.AppScreen
import com.example.data.CharacterModelMode
import com.example.data.CharacterModelSettings
import com.example.data.GameMode
import com.example.data.GlbModelInfo
import com.example.data.HudControlId
import com.example.data.HudControlLayout
import com.example.data.HudSnapshot
import com.example.data.LocalStorage
import com.example.data.PlayerStats
import com.example.data.SensitivitySettings
import com.example.data.defaultHudLayouts
import com.example.engine.GameWorld
import com.example.engine.GlbCharacterState
import com.example.engine.GlbLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = LocalStorage(app.applicationContext)
    val soundEngine = SoundEngine(app.applicationContext)
    val glbState = GlbCharacterState()

    val world: GameWorld = GameWorld(
        soundEngine = soundEngine,
        onMatchFinished = { won, kills, headshots, damage, roundsWon ->
            viewModelScope.launch {
                storage.recordMatchResult(won, kills, headshots, damage, roundsWon)
            }
        }
    )

    private val _screen = MutableStateFlow(AppScreen.LOBBY)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _showSensitivity = MutableStateFlow(false)
    val showSensitivity: StateFlow<Boolean> = _showSensitivity.asStateFlow()

    private val _showStats = MutableStateFlow(false)
    val showStats: StateFlow<Boolean> = _showStats.asStateFlow()

    private val _showCharacterModal = MutableStateFlow(false)
    val showCharacterModal: StateFlow<Boolean> = _showCharacterModal.asStateFlow()

    private val _showPause = MutableStateFlow(false)
    val showPause: StateFlow<Boolean> = _showPause.asStateFlow()

    private val _showShop = MutableStateFlow(false)
    val showShop: StateFlow<Boolean> = _showShop.asStateFlow()

    private val _sensitivity = MutableStateFlow(SensitivitySettings())
    val sensitivity: StateFlow<SensitivitySettings> = _sensitivity.asStateFlow()

    private val _characterModel = MutableStateFlow(CharacterModelSettings())
    val characterModel: StateFlow<CharacterModelSettings> = _characterModel.asStateFlow()

    private val _glbInfo = MutableStateFlow<GlbModelInfo?>(null)
    val glbInfo: StateFlow<GlbModelInfo?> = _glbInfo.asStateFlow()

    private val _glbLoading = MutableStateFlow(false)
    val glbLoading: StateFlow<Boolean> = _glbLoading.asStateFlow()

    private val _glbError = MutableStateFlow<String?>(null)
    val glbError: StateFlow<String?> = _glbError.asStateFlow()

    private val _hudLayouts = MutableStateFlow(defaultHudLayouts())
    val hudLayouts: StateFlow<Map<HudControlId, HudControlLayout>> = _hudLayouts.asStateFlow()

    private val _stats = MutableStateFlow(PlayerStats())
    val stats: StateFlow<PlayerStats> = _stats.asStateFlow()

    private val _snapshot = MutableStateFlow(HudSnapshot())
    val snapshot: StateFlow<HudSnapshot> = _snapshot.asStateFlow()

    private var returnToPlayingAfterHudEditor = false
    private var toastMsg = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = toastMsg.asStateFlow()

    init {
        viewModelScope.launch {
            storage.sensitivityFlow.collectLatest { s ->
                _sensitivity.value = s
                world.settings = s
                soundEngine.sfxEnabled = s.sfxEnabled
                soundEngine.vibrationEnabled = s.vibrationEnabled
            }
        }
        viewModelScope.launch {
            storage.hudLayoutsFlow.collectLatest { h ->
                _hudLayouts.value = h
            }
        }
        viewModelScope.launch {
            storage.statsFlow.collectLatest { st ->
                _stats.value = st
            }
        }
        viewModelScope.launch {
            val savedModel = storage.characterModelFlow.first()
            _characterModel.value = savedModel
            glbState.settings = savedModel
            // Auto-load saved custom GLB or bundled assets/character.glb off the main thread
            val loaded = withContext(Dispatchers.IO) {
                val ctx = getApplication<Application>().applicationContext
                GlbLoader.loadCustomFromInternal(ctx, savedModel.glbFileName)
                    ?: GlbLoader.loadBundledAsset(ctx)
            }
            if (loaded != null) {
                glbState.setModel(loaded)
                _glbInfo.value = loaded.info
                if (savedModel.glbFileName.isBlank() && loaded.info.isBundledAsset) {
                    val auto = savedModel.copy(mode = CharacterModelMode.GLB, glbFileName = loaded.info.fileName)
                    _characterModel.value = auto
                    glbState.settings = auto
                }
            } else if (savedModel.mode == CharacterModelMode.GLB) {
                val fallback = savedModel.copy(mode = CharacterModelMode.PROCEDURAL)
                _characterModel.value = fallback
                glbState.settings = fallback
            }
        }
        // Poll snapshot smoothly at ~60Hz while playing
        viewModelScope.launch {
            var lastPhase: com.example.data.MatchPhase? = null
            while (isActive) {
                if (_screen.value == AppScreen.PLAYING) {
                    val snap = world.snapshot
                    _snapshot.value = snap
                    if (snap.mode == GameMode.CLASH_SQUAD && snap.phase != lastPhase) {
                        if (snap.phase == com.example.data.MatchPhase.BUY_PHASE) {
                            _showShop.value = true
                        } else if (lastPhase == com.example.data.MatchPhase.BUY_PHASE && snap.phase == com.example.data.MatchPhase.ACTIVE) {
                            _showShop.value = false
                        }
                        lastPhase = snap.phase
                    } else if (snap.mode != GameMode.CLASH_SQUAD) {
                        lastPhase = snap.phase
                    }
                } else {
                    lastPhase = null
                }
                delay(16L)
            }
        }
    }

    fun startGame(mode: GameMode) {
        soundEngine.playClick()
        _showPause.value = false
        _showShop.value = (mode == GameMode.CLASH_SQUAD)
        _showSensitivity.value = false
        _showStats.value = false
        world.startMatch(mode)
        _snapshot.value = world.snapshot
        _screen.value = AppScreen.PLAYING
    }

    fun returnToLobby() {
        soundEngine.playClick()
        _showPause.value = false
        _showShop.value = false
        _showSensitivity.value = false
        _showStats.value = false
        world.setupLobbyShowcase()
        _screen.value = AppScreen.LOBBY
    }

    fun openSensitivity() {
        soundEngine.playClick()
        _showSensitivity.value = true
    }

    fun closeSensitivity() {
        soundEngine.playClick()
        _showSensitivity.value = false
    }

    fun updateSensitivity(newSettings: SensitivitySettings) {
        _sensitivity.value = newSettings
        world.settings = newSettings
        soundEngine.sfxEnabled = newSettings.sfxEnabled
        soundEngine.vibrationEnabled = newSettings.vibrationEnabled
        viewModelScope.launch {
            storage.saveSensitivity(newSettings)
        }
    }

    fun openStats() {
        soundEngine.playClick()
        _showStats.value = true
    }

    fun closeStats() {
        soundEngine.playClick()
        _showStats.value = false
    }

    fun openCharacterModal() {
        soundEngine.playClick()
        _glbError.value = null
        _showCharacterModal.value = true
    }

    fun closeCharacterModal() {
        soundEngine.playClick()
        _showCharacterModal.value = false
    }

    fun updateCharacterModel(newSettings: CharacterModelSettings) {
        _characterModel.value = newSettings
        glbState.settings = newSettings
        viewModelScope.launch {
            storage.saveCharacterModel(newSettings)
        }
    }

    fun importGlb(uri: Uri) {
        _glbLoading.value = true
        _glbError.value = null
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val result = withContext(Dispatchers.IO) {
                val displayName = resolveDisplayName(ctx, uri) ?: "personagem.glb"
                val stream = ctx.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure<GlbLoader.CpuGlbModel>(
                        IllegalArgumentException("Não foi possível abrir o arquivo selecionado.")
                    )
                stream.use { input ->
                    GlbLoader.copyAndValidateToInternal(ctx, input, displayName)
                }
            }
            _glbLoading.value = false
            result.onSuccess { cpu ->
                glbState.setModel(cpu)
                _glbInfo.value = cpu.info
                val next = _characterModel.value.copy(
                    mode = CharacterModelMode.GLB,
                    glbFileName = cpu.info.fileName
                )
                _characterModel.value = next
                glbState.settings = next
                storage.saveCharacterModel(next)
                soundEngine.playBuy()
                showToast("Personagem .glb carregado!")
            }.onFailure { err ->
                _glbError.value = err.message ?: "Erro ao ler arquivo .glb."
            }
        }
    }

    fun removeCustomGlb() {
        soundEngine.playClick()
        _glbError.value = null
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val fallbackBundled = withContext(Dispatchers.IO) {
                GlbLoader.deleteCustomFromInternal(ctx)
                GlbLoader.loadBundledAsset(ctx)
            }
            glbState.setModel(fallbackBundled)
            _glbInfo.value = fallbackBundled?.info
            val next = _characterModel.value.copy(
                mode = CharacterModelMode.PROCEDURAL,
                glbFileName = fallbackBundled?.info?.fileName ?: ""
            )
            _characterModel.value = next
            glbState.settings = next
            storage.saveCharacterModel(next)
            showToast("Voltando para o personagem procedural")
        }
    }

    private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()
    }

    fun openHudEditor(fromMatch: Boolean) {
        soundEngine.playClick()
        returnToPlayingAfterHudEditor = fromMatch
        if (fromMatch) {
            world.paused = true
            _showPause.value = false
            _showShop.value = false
        }
        _screen.value = AppScreen.HUD_EDITOR
    }

    fun closeHudEditor() {
        soundEngine.playClick()
        if (returnToPlayingAfterHudEditor) {
            world.paused = true
            _showPause.value = true
            _screen.value = AppScreen.PLAYING
        } else {
            _screen.value = AppScreen.LOBBY
        }
    }

    fun saveHudLayouts(layouts: Map<HudControlId, HudControlLayout>) {
        soundEngine.playBuy()
        _hudLayouts.value = layouts
        viewModelScope.launch {
            storage.saveHudLayouts(layouts)
        }
        showToast("HUD salvo no aparelho!")
    }

    fun resetHudLayouts() {
        soundEngine.playClick()
        val defaults = defaultHudLayouts()
        _hudLayouts.value = defaults
        viewModelScope.launch {
            storage.resetHudLayouts()
        }
        showToast("HUD restaurado para o padrão")
    }

    fun togglePause() {
        soundEngine.playClick()
        val next = !_showPause.value
        _showPause.value = next
        world.paused = next
    }

    fun openShop() {
        soundEngine.playClick()
        _showShop.value = true
    }

    fun closeShop(endBuyPhase: Boolean = false) {
        soundEngine.playClick()
        _showShop.value = false
        if (endBuyPhase) {
            world.endBuyPhaseNow()
        }
    }

    fun buyWeapon(weaponId: String) {
        world.buyWeapon(weaponId)
        _snapshot.value = world.snapshot
    }

    fun buyArmor(type: String) {
        world.buyArmor(type)
        _snapshot.value = world.snapshot
    }

    fun handleBackPress() {
        when {
            _showCharacterModal.value -> closeCharacterModal()
            _showSensitivity.value -> closeSensitivity()
            _showStats.value -> closeStats()
            _showShop.value -> closeShop(false)
            _screen.value == AppScreen.HUD_EDITOR -> closeHudEditor()
            _screen.value == AppScreen.PLAYING -> togglePause()
        }
    }

    private fun showToast(message: String) {
        viewModelScope.launch {
            toastMsg.value = message
            delay(2000L)
            if (toastMsg.value == message) toastMsg.value = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
