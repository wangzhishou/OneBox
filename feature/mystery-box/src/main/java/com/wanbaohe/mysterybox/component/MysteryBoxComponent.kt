package com.wanbaohe.mysterybox.component

import androidx.compose.ui.graphics.Color
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.common.handle.navigation.DeeplinkRecentRecorder
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.mysterybox.audio.MysteryBoxAcousticEngine
import com.wanbaohe.mysterybox.service.MysteryBoxApiException
import com.wanbaohe.mysterybox.service.MysteryBoxService
import com.wanbaohe.mysterybox.ui.MysteryBoxStageProtocol
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MysteryBoxComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val service: MysteryBoxService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val acousticEngine = MysteryBoxAcousticEngine()

    private val _uiState = MutableStateFlow(
        MysteryBoxUiState(
            isLoggedIn = TokenStorage.isLogin(),
            discoveredItems = service.loadDiscoveredItems(),
            soundEnabled = service.isSoundEnabled(),
        )
    )
    val uiState: StateFlow<MysteryBoxUiState> = _uiState.asStateFlow()

    @Volatile
    private var candidates: List<MysteryBoxToolCandidate> = emptyList()

    @Volatile
    private var stageController: EngineController? = null

    private var cooldownJob: Job? = null

    fun acquireStageController(): EngineController {
        stageController?.let { return it }
        return synchronized(this) {
            stageController ?: EngineController(MysteryBoxStageProtocol.GAME_ID).also {
                stageController = it
            }
        }
    }

    init {
        acousticEngine.setMuted(!_uiState.value.soundEnabled)

        componentContext.lifecycle.doOnDestroy {
            cooldownJob?.cancel()
            acousticEngine.release()
            synchronized(this) {
                stageController?.close()
                stageController = null
            }
        }

        componentScope.launch {
            service.observeToolCandidates().collect { list ->
                candidates = list
                _uiState.update { it.copy(catalogSize = list.size) }
            }
        }

        refreshStatus()
    }

    fun refreshStatus() {
        val loggedIn = TokenStorage.isLogin()
        _uiState.update { it.copy(isLoggedIn = loggedIn, isLoadingStatus = true) }
        componentScope.launch {
            val result = service.fetchStatus()
            result.onSuccess { status ->
                _uiState.update { state ->
                    state.copy(
                        isLoadingStatus = false,
                        isLoggedIn = TokenStorage.isLogin(),
                        enabled = status.enabled,
                        dailyLimit = status.dailyLimit,
                        usedToday = status.usedToday,
                        remainingCount = status.remainingCount,
                        cooldownSec = status.cooldownSec,
                        nextAvailableAtSec = status.nextAvailableAt,
                        maxPoints = status.maxPoints,
                    )
                }
                startCooldownTickerIfNeeded(status.nextAvailableAt)
            }.onFailure {
                _uiState.update { it.copy(isLoadingStatus = false) }
            }
        }
    }

    fun onLoginStateChanged() {
        val nowLoggedIn = TokenStorage.isLogin()
        if (nowLoggedIn != _uiState.value.isLoggedIn) {
            refreshStatus()
        }
    }

    fun pauseSession() {
        stageController?.setPaused(true)
    }

    fun resumeSession() {
        stageController?.setPaused(false)
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        service.setSoundEnabled(next)
        acousticEngine.setMuted(!next)
        _uiState.update { it.copy(soundEnabled = next) }
        if (next) {
            acousticEngine.playTapKnock(0.6f)
        }
    }

    fun setDiscoveredSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showDiscoveredSheet = visible) }
    }

    fun syncTheme(
        primary: Color,
        secondary: Color,
        tertiary: Color,
        surface: Color,
        isDark: Boolean,
    ) {
        stageController?.let {
            MysteryBoxStageProtocol.sendTheme(
                controller = it,
                primary = primary,
                secondary = secondary,
                tertiary = tertiary,
                surface = surface,
                isDark = isDark,
            )
        }
    }

    fun syncStageState(
        heroCenterX: Float,
        heroCenterYFromBottom: Float,
        heroRadius: Float,
        chargeLevel: Float,
        lidOpenTarget: Float,
        rewardGlow: Float,
    ) {
        stageController?.let {
            MysteryBoxStageProtocol.sendStageState(
                controller = it,
                heroCenterX = heroCenterX,
                heroCenterYFromBottom = heroCenterYFromBottom,
                heroRadius = heroRadius,
                chargeLevel = chargeLevel,
                lidOpenTarget = lidOpenTarget,
                rewardGlow = rewardGlow,
            )
        }
    }

    fun syncPlayback(staticMode: Boolean, paused: Boolean) {
        stageController?.let { MysteryBoxStageProtocol.sendPlayback(it, staticMode, paused) }
    }

    fun orbitStage(deltaYawRad: Float, deltaPitchRad: Float) {
        stageController?.let { MysteryBoxStageProtocol.sendOrbitDelta(it, deltaYawRad, deltaPitchRad) }
    }

    fun onStageTap(normX: Float, normYFromBottom: Float) {
        stageController?.let { MysteryBoxStageProtocol.triggerRipple(it, normX, normYFromBottom, 1.0f) }
        acousticEngine.playTapKnock(0.8f)
        if (_uiState.value.phase == MysteryBoxPhase.IDLE && !_uiState.value.isDrawing) {
            openMysteryBox()
        }
    }

    fun resetToClosed() {
        if (_uiState.value.isDrawing || _uiState.value.isClaiming) return
        _uiState.update {
            it.copy(
                phase = MysteryBoxPhase.IDLE,
                currentReveal = null,
            )
        }
        acousticEngine.playTapKnock(0.55f)
    }

    /**
     * Opens the Mystery Box:
     * 1. Picks an undiscovered-biased real tool from the local catalog.
     * 2. Plays charging animation & sound while requesting server draw (or guest preview).
     * 3. Pops the 3D lid open with particle burst & crystalline chime.
     */
    fun openMysteryBox() {
        val state = _uiState.value
        if (state.isDrawing || state.isClaiming) return

        val discoveredKeys = state.discoveredItems.map { it.toolKey }.toSet()
        val pickedTool = service.pickNextTool(
            candidates = candidates,
            discoveredKeys = discoveredKeys,
            lastToolKey = state.currentReveal?.tool?.toolKey,
        ) ?: return

        _uiState.update {
            it.copy(
                phase = MysteryBoxPhase.CHARGING,
                isDrawing = true,
                currentReveal = null,
            )
        }
        acousticEngine.playChargePulse()

        componentScope.launch {
            val chargeStart = System.currentTimeMillis()
            val loggedIn = TokenStorage.isLogin()

            if (!loggedIn) {
                // Guest mode: still let users enjoy the 3D unbox & feature discovery (no points)
                ensureMinChargeDuration(chargeStart)
                finishReveal(
                    tool = pickedTool,
                    drawToken = "",
                    rewardPoints = 0,
                    hasReward = false,
                    minClaimDelaySec = 0,
                )
                return@launch
            }

            val drawResult = service.draw(pickedTool.toolKey)
            ensureMinChargeDuration(chargeStart)

            drawResult.onSuccess { resp ->
                _uiState.update {
                    it.copy(
                        remainingCount = resp.remainingCount,
                        dailyLimit = resp.dailyLimit,
                        usedToday = (resp.dailyLimit - resp.remainingCount).coerceAtLeast(0),
                        nextAvailableAtSec = resp.nextAvailableAt,
                    )
                }
                startCooldownTickerIfNeeded(resp.nextAvailableAt)
                finishReveal(
                    tool = pickedTool,
                    drawToken = resp.drawToken,
                    rewardPoints = resp.rewardPoints,
                    hasReward = resp.hasReward,
                    minClaimDelaySec = resp.minClaimDelaySec,
                )
            }.onFailure { err ->
                // Even if daily quota is exhausted or network hiccups, let the user still discover the tool
                // cleanly with 0 reward points while surfacing any actionable message.
                val apiErr = err as? MysteryBoxApiException
                if (apiErr != null && apiErr.message.isNotBlank()) {
                    AppToastHost.showToast(apiErr.message)
                }
                finishReveal(
                    tool = pickedTool,
                    drawToken = "",
                    rewardPoints = 0,
                    hasReward = false,
                    minClaimDelaySec = 0,
                )
            }
        }
    }

    private suspend fun ensureMinChargeDuration(startMillis: Long) {
        val elapsed = System.currentTimeMillis() - startMillis
        val remain = MIN_CHARGE_ANIM_MS - elapsed
        if (remain > 0) delay(remain)
    }

    private fun finishReveal(
        tool: MysteryBoxToolCandidate,
        drawToken: String,
        rewardPoints: Int,
        hasReward: Boolean,
        minClaimDelaySec: Int,
    ) {
        val updatedDiscovered = service.recordDiscoveredItem(tool, rewardPoints)
        val rewardGlow = when {
            rewardPoints >= 15 -> 1.0f
            rewardPoints > 0 -> 0.72f
            else -> 0.25f
        }
        stageController?.let { MysteryBoxStageProtocol.triggerOpenBurst(it, rewardGlow) }
        acousticEngine.playReveal(rewardPoints)

        _uiState.update {
            it.copy(
                phase = MysteryBoxPhase.REVEALED,
                isDrawing = false,
                discoveredItems = updatedDiscovered,
                currentReveal = MysteryBoxReveal(
                    tool = tool,
                    drawToken = drawToken,
                    rewardPoints = rewardPoints,
                    hasReward = hasReward && drawToken.isNotBlank() && rewardPoints > 0,
                    minClaimDelaySec = minClaimDelaySec,
                    revealedAtMillis = System.currentTimeMillis(),
                    claimed = false,
                ),
            )
        }
    }

    /**
     * Triggered when user clicks "立即体验":
     * - If this draw carries a pending server reward token, claims it first (waiting out any
     *   remaining anti-abuse minClaimDelaySec smoothly), shows a crisp toast, and navigates directly
     *   into the discovered tool.
     * - Otherwise navigates immediately into the discovered tool.
     */
    fun experienceCurrentTool() {
        val reveal = _uiState.value.currentReveal ?: return
        if (_uiState.value.isClaiming) return

        val needsClaim = reveal.hasReward && !reveal.claimed && reveal.drawToken.isNotBlank() && TokenStorage.isLogin()
        if (!needsClaim) {
            navigateToTool(reveal.tool)
            return
        }

        _uiState.update { it.copy(isClaiming = true) }
        componentScope.launch {
            val minDelayMs = (reveal.minClaimDelaySec.coerceAtLeast(0)) * 1000L
            val elapsed = System.currentTimeMillis() - reveal.revealedAtMillis
            if (elapsed < minDelayMs) {
                delay(minDelayMs - elapsed)
            }

            val result = service.claim(
                drawToken = reveal.drawToken,
                toolKey = reveal.tool.toolKey,
            )
            result.onSuccess { resp ->
                acousticEngine.playClaimSparkle()
                _uiState.update { state ->
                    state.copy(
                        isClaiming = false,
                        remainingCount = resp.remainingCount,
                        dailyLimit = resp.dailyLimit,
                        usedToday = (resp.dailyLimit - resp.remainingCount).coerceAtLeast(0),
                        nextAvailableAtSec = resp.nextAvailableAt,
                        currentReveal = state.currentReveal?.copy(claimed = true),
                    )
                }
                startCooldownTickerIfNeeded(resp.nextAvailableAt)
                if (resp.grantedPoints > 0 && !resp.idempotent) {
                    AppToastHost.showToast(
                        AppContext.getContext().getString(R.string.mystery_box_reward_claimed_toast, resp.grantedPoints)
                    )
                }
                navigateToTool(reveal.tool)
            }.onFailure { err ->
                _uiState.update { it.copy(isClaiming = false) }
                val apiErr = err as? MysteryBoxApiException
                val tip = when {
                    apiErr?.statusCode == 403 && apiErr.code == "CONTACT_VERIFICATION_REQUIRED" ->
                        AppContext.getString(R.string.mystery_box_verify_needed)
                    !apiErr?.message.isNullOrBlank() -> apiErr!!.message
                    else -> err.message.orEmpty()
                }
                if (tip.isNotBlank()) {
                    AppToastHost.showToast(tip)
                }
                // Still let the user experience the tool even if claim was rejected
                navigateToTool(reveal.tool)
            }
        }
    }

    fun openDiscoveredTool(item: MysteryBoxDiscoveredItem) {
        val match = candidates.firstOrNull { it.toolKey == item.toolKey }
        if (match != null) {
            _uiState.update { it.copy(showDiscoveredSheet = false) }
            navigateToTool(match)
        }
    }

    private fun navigateToTool(tool: MysteryBoxToolCandidate) {
        DeeplinkRecentRecorder.recordItem(tool.itemId)
        onNavigate(tool.targetScreen)
    }

    private fun startCooldownTickerIfNeeded(nextAvailableAtSec: Long) {
        cooldownJob?.cancel()
        if (nextAvailableAtSec <= 0L) {
            _uiState.update { it.copy(cooldownRemainingSec = 0) }
            return
        }
        cooldownJob = componentScope.launch {
            while (true) {
                val nowSec = System.currentTimeMillis() / 1000L
                val remain = (nextAvailableAtSec - nowSec).toInt().coerceAtLeast(0)
                _uiState.update { it.copy(cooldownRemainingSec = remain) }
                if (remain <= 0) break
                delay(1000L)
            }
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): MysteryBoxComponent
    }

    private companion object {
        const val MIN_CHARGE_ANIM_MS = 560L
    }
}
