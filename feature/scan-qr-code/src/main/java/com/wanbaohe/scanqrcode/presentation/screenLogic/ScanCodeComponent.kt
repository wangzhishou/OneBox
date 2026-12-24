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
import com.wanbaohe.scanqrcode.domain.ScanCodeContentType
import com.wanbaohe.scanqrcode.domain.ScanCodeResultResolver
import com.wanbaohe.scanqrcode.domain.ScanHistoryRepository
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeHistoryItem
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeUiState
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

class ScanCodeComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val scanHistoryRepository: ScanHistoryRepository,
    private val scanCodeResultResolver: ScanCodeResultResolver
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _state = mutableStateOf(ScanCodeUiState())
    val state by _state

    // 2FA 密钥二维码仅暂存内存供本次点击导入，绝不写入明文扫码历史
    private var ephemeralOtpEntry: ScanHistoryEntry? = null

    init {
        purgeSensitiveHistoryEntries()
        refreshState()
    }

    fun onScanned(qrType: QrType) {
        val raw = qrType.raw.trim()
        if (raw.isBlank()) return

        val type = scanCodeResultResolver.classify(raw)
        if (type == ScanCodeContentType.OTP_AUTH) {
            ephemeralOtpEntry = ScanHistoryEntry(
                raw = raw,
                scannedAtMillis = System.currentTimeMillis(),
            )
            refreshState()
            return
        }

        ephemeralOtpEntry = null
        scanHistoryRepository.save(raw)
        refreshState()

        if (type == ScanCodeContentType.INTERNAL_DEEPLINK) {
            scanCodeResultResolver.resolveScreen(raw)?.let(onNavigate)
        } else {
            com.wanbaohe.core.ui.review.ReviewPromptHost.notifySuccess(
                com.wanbaohe.core.ui.review.ReviewPromptTrigger.SCAN_QR_SUCCESS
            )
        }
    }

    fun openLatest() {
        state.latest?.entry?.raw?.let(::openRaw)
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
        refreshState()
    }

    fun clearHistory() {
        ephemeralOtpEntry = null
        scanHistoryRepository.clear()
        refreshState()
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

    private fun refreshState() {
        val history = scanHistoryRepository.loadHistory()
        val latest = ephemeralOtpEntry ?: scanHistoryRepository.loadLast()

        _state.value = ScanCodeUiState(
            latest = latest?.toUiItem(),
            history = history
                .filterNot { latest?.isSameContent(it) == true }
                .map { it.toUiItem() }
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

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ScanCodeComponent
    }
}

