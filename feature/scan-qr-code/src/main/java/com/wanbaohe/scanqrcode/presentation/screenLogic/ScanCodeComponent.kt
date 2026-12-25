/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation.screenLogic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.model.scan.ScanHistoryEntry
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.scanqrcode.domain.ImageBarcodeReader
import com.wanbaohe.scanqrcode.domain.ScanCodeContentType
import com.wanbaohe.scanqrcode.domain.ScanCodeResultResolver
import com.wanbaohe.scanqrcode.domain.ScanHistoryRepository
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeHistoryItem
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ScanCodeComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val scanHistoryRepository: ScanHistoryRepository,
    private val scanCodeResultResolver: ScanCodeResultResolver,
    private val imageBarcodeReader: ImageBarcodeReader,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _state = mutableStateOf(ScanCodeUiState())
    val state by _state

    private var ephemeralOtpEntry: ScanHistoryEntry? = null
    private var imageDecodeJob: Job? = null
    private var lastDecodedRaw: String? = null
    private var lastDecodedAtMs: Long = 0L

    init {
        purgeSensitiveHistoryEntries()
        refreshState()
    }

    fun onScanned(qrType: QrType) {
        onBarcodeDecoded(qrType.raw)
    }

    fun onBarcodeDecoded(rawContent: String) {
        val raw = rawContent.trim()
        if (raw.isBlank()) return

        val now = System.currentTimeMillis()
        if (raw == lastDecodedRaw && now - lastDecodedAtMs < DEDUP_WINDOW_MS) return
        lastDecodedRaw = raw
        lastDecodedAtMs = now

        val type = scanCodeResultResolver.classify(raw)
        if (type == ScanCodeContentType.OTP_AUTH) {
            val entry = ScanHistoryEntry(
                raw = raw,
                scannedAtMillis = now,
            )
            ephemeralOtpEntry = entry
            refreshState(selected = entry.toUiItem(), bumpHit = true)
            return
        }

        ephemeralOtpEntry = null
        val savedEntry = scanHistoryRepository.save(raw)
        refreshState(selected = savedEntry.toUiItem(), bumpHit = true)

        if (type == ScanCodeContentType.INTERNAL_DEEPLINK) {
            scanCodeResultResolver.resolveScreen(raw)?.let(onNavigate)
        } else {
            com.wanbaohe.core.ui.review.ReviewPromptHost.notifySuccess(
                com.wanbaohe.core.ui.review.ReviewPromptTrigger.SCAN_QR_SUCCESS
            )
        }
    }

    fun decodeFromImage(image: Any, onFailure: () -> Unit = {}) {
        imageDecodeJob?.cancel()
        imageDecodeJob = componentScope.launch {
            _state.update { it.copy(isDecodingImage = true) }
            try {
                val result = runCatching { imageBarcodeReader.readBarcode(image) }
                    .getOrElse { Result.failure(it) }
                val decoded = result.getOrNull()
                if (decoded != null) {
                    onBarcodeDecoded(decoded.raw)
                } else {
                    onFailure()
                }
            } finally {
                _state.update { it.copy(isDecodingImage = false) }
            }
        }
    }

    fun selectResult(item: ScanCodeHistoryItem) {
        _state.update { it.copy(selected = item) }
    }

    fun dismissSelectedResult() {
        _state.update { it.copy(selected = null) }
    }

    fun openLatest() {
        state.selected?.entry?.raw?.let(::openRaw) ?: state.latest?.entry?.raw?.let(::openRaw)
    }

    fun openHistoryItem(item: ScanCodeHistoryItem) {
        openRaw(item.entry.raw)
    }

    fun removeHistoryItem(item: ScanCodeHistoryItem) {
        if (ephemeralOtpEntry?.isSameContent(item.entry) == true) {
            ephemeralOtpEntry = null
        } else {
            scanHistoryRepository.remove(item.entry.raw)
        }
        val nextSelected = _state.value.selected?.takeUnless { it.entry.raw == item.entry.raw }
        refreshState(selected = nextSelected)
    }

    fun clearHistory() {
        ephemeralOtpEntry = null
        scanHistoryRepository.clear()
        refreshState(selected = null)
    }

    private fun openRaw(raw: String) {
        scanCodeResultResolver.resolveScreen(raw)?.let(onNavigate)
    }

    private fun purgeSensitiveHistoryEntries() {
        val persisted = scanHistoryRepository.loadHistory()
        val sensitiveRaws = persisted
            .map { it.raw }
            .filter { scanCodeResultResolver.classify(it) == ScanCodeContentType.OTP_AUTH }
            .toMutableSet()
        scanHistoryRepository.loadLast()?.raw?.let { lastRaw ->
            if (scanCodeResultResolver.classify(lastRaw) == ScanCodeContentType.OTP_AUTH) {
                sensitiveRaws += lastRaw
            }
        }
        sensitiveRaws.forEach { raw ->
            scanHistoryRepository.remove(raw)
        }
    }

    private fun refreshState(
        selected: ScanCodeHistoryItem? = _state.value.selected,
        bumpHit: Boolean = false,
    ) {
        val history = scanHistoryRepository.loadHistory()
        val latest = ephemeralOtpEntry ?: scanHistoryRepository.loadLast()

        _state.value = _state.value.copy(
            latest = latest?.toUiItem(),
            history = history
                .filterNot { latest?.isSameContent(it) == true }
                .map { it.toUiItem() },
            selected = selected,
            hitCount = if (bumpHit) _state.value.hitCount + 1 else _state.value.hitCount,
        )
    }

    private fun ScanHistoryEntry.toUiItem(): ScanCodeHistoryItem {
        return ScanCodeHistoryItem(
            entry = this,
            type = scanCodeResultResolver.classify(raw)
        )
    }

    private fun ScanHistoryEntry.isSameContent(other: ScanHistoryEntry): Boolean {
        return raw == other.raw && scannedAtMillis == other.scannedAtMillis
    }

    private companion object {
        const val DEDUP_WINDOW_MS = 3000L
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ScanCodeComponent
    }
}
