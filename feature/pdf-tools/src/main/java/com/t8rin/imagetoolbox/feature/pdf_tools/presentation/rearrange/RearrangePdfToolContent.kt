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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.rearrange

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.data.coil.PdfImageRequest
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberPdfPages
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.BasePdfToolContent
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.PdfPreviewItem
import com.wanbaohe.pdftools.ui.LocalPdfCompactControls
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.rearrange.components.PageData
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.rearrange.components.PdfPagesRearrangeGrid
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.rearrange.screenLogic.RearrangePdfToolComponent

@Composable
fun RearrangePdfToolContent(
    component: RearrangePdfToolComponent
) {
    val pagesCount by rememberPdfPages(component.uri)

    LaunchedEffect(pagesCount, component.pages) {
        if (pagesCount > 0 && (component.pages.isEmpty() || component.pages.size != pagesCount)) {
            component.updatePages(
                List(pagesCount) {
                    PageData(
                        index = it,
                        request = PdfImageRequest(
                            data = component.uri,
                            pdfPage = it
                        )
                    )
                }
            )
        }
    }

    BasePdfToolContent(
        component = component,
        contentPicker = rememberFilePicker(
            mimeType = MimeType.Pdf,
            onSuccess = component::setUri
        ),
        isPickedAlready = component.initialUri != null,
        canShowScreenData = component.uri != null,
        title = stringResource(R.string.rearrange_pdf),
        controlsScrollable = false,
        controls = {
            component.uri?.let {
                PdfPreviewItem(
                    uri = it,
                    onRemove = { component.setUri(null) }
                )
                Spacer(Modifier.height(if (LocalPdfCompactControls.current) 2.dp else 16.dp))
            }
            PdfPagesRearrangeGrid(
                pages = component.pages,
                onReorder = component::updatePages
            )
        },
        onFilledPassword = { component.setUri(component.uri) }
    )
}
