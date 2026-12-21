/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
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

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity

private const val GMS_PACKAGE = "com.google.android.gms"
private const val GMS_DOCUMENT_SCAN_ACTION = "com.google.android.gms.mlkit.ACTION_SCAN_DOCUMENT"

private class DocumentScannerImpl(
    private val context: ComponentActivity,
    private val scannerLauncher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>,
    private val onFailure: (Throwable) -> Unit
) : DocumentScanner {

    override fun scan() {
        runCatching {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setResultFormats(
                    GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                    GmsDocumentScannerOptions.RESULT_FORMAT_PDF
                )
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()

            val scanner = GmsDocumentScanning.getClient(options)

            scanner.getStartScanIntent(context)
                .addOnSuccessListener { intentSender ->
                    val scanIntent = Intent(GMS_DOCUMENT_SCAN_ACTION).setPackage(GMS_PACKAGE)
                    // 异常发生在 ML Kit 代理 Activity 内，必须在进入代理前确认扫描页仍可解析。
                    if (scanIntent.resolveActivity(context.packageManager) == null) {
                        AppToastHost.showFailureToast(R.string.something_went_wrong)
                        return@addOnSuccessListener
                    }
                    runCatching {
                        scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    }.onFailure(onFailure)
                }
                .addOnFailureListener(onFailure)
        }.onFailure(onFailure)
    }

}

@Composable
internal fun rememberDocumentScannerImpl(
    onSuccess: (ScanResult) -> Unit
): DocumentScanner {
    val context = LocalComponentActivity.current

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            runCatching {
                GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.apply {
                    onSuccess(
                        ScanResult(
                            imageUris = pages?.map { it.imageUri } ?: emptyList(),
                            pdfUri = pdf?.uri
                        )
                    )
                }
            }.onFailure(AppToastHost::showFailureToast)
        }
    }

    return remember(context, scannerLauncher) {
        DocumentScannerImpl(
            context = context,
            scannerLauncher = scannerLauncher,
            onFailure = AppToastHost::showFailureToast
        )
    }
}
