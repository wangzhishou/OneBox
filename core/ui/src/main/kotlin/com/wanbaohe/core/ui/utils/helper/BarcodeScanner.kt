/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.core.ui.utils.helper

import androidx.activity.ComponentActivity
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.utils.toQrType
import com.t8rin.logger.makeLog
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.ScanCustomCode
import io.github.g00fy2.quickie.config.BarcodeFormat
import io.github.g00fy2.quickie.config.ScannerConfig

import com.shifenmiao.model.event.PermissionRequest
import com.t8rin.imagetoolbox.core.utils.getString
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt

private class BarcodeScannerImpl(
    private val scannerLauncher: ManagedActivityResultLauncher<ScannerConfig, QRResult>,
    private val isHapticsEnabled: () -> Boolean,
) : BarcodeScanner {

    override fun scan(contextActivity: ComponentActivity) {

        ContextUtils.requestPermissionAndExecute(
            permissionRequest = PermissionRequest.CAMERA,
            context = contextActivity,
            permissions = arrayOf(android.Manifest.permission.CAMERA),
            onGranted = {
                runCatching {
                    val config = ScannerConfig.build {
                        setBarcodeFormats(listOf(BarcodeFormat.ALL_FORMATS))
                        setOverlayStringRes(R.string.scan_barcode)
                        setHapticSuccessFeedback(isHapticsEnabled())
                        setShowTorchToggle(true)
                        setShowCloseButton(true)
                        setKeepScreenOn(true)
                    }.makeLog("Barcode Scanner")

                    scannerLauncher.launch(config)
                }
            }
        )
    }
}

@Stable
@Immutable
interface BarcodeScanner {
    fun scan(contextActivity: ComponentActivity)
}

@Composable
fun rememberBarcodeScanner(
    onSuccess: (QrType) -> Unit
): BarcodeScanner {

    val scannerLauncher = rememberLauncherForActivityResult(ScanCustomCode()) { result ->
        result.makeLog("Barcode Scanner")

        when (result) {
            is QRResult.QRError -> AppToastHost.showFailureToast(result.exception)

            QRResult.QRMissingPermission -> {
                AppToastHost.showToast(
                    message = getString(R.string.grant_camera_permission_to_scan_qr_code),
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraAlt
                )
            }

            is QRResult.QRSuccess -> onSuccess(result.content.toQrType())

            QRResult.QRUserCanceled -> Unit
        }
    }


    val hapticsEnabled by rememberUpdatedState(LocalSettingsState.current.hapticsStrength > 0)

    return remember(scannerLauncher) {
        BarcodeScannerImpl(
            scannerLauncher = scannerLauncher,
            isHapticsEnabled = { hapticsEnabled },
        )
    }
}