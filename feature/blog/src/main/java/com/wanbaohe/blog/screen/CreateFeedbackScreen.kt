/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.wanbaohe.blog.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.LabelText
import com.wanbaohe.base.ui.button.PrimaryButton
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.components.LoadingOverlay
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.logic.CommonComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.upload.rememberImageUploader
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.controls.selection.DataMultipleSelector
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.other.ToastDuration
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.blog.logic.CreateFeedbackComponent
import com.wanbaohe.blog.logic.FeedbackError
import com.wanbaohe.blog.ui.ImageUploadGallery
import com.shifenmiao.common.upload.UploadingImage
import kotlinx.coroutines.launch

@Composable
fun CreateFeedbackScreen(
    createFeedbackComponent: CreateFeedbackComponent,
    appComponent: AppComponent
) {
    val feedbackRequest by createFeedbackComponent.feedbackRequest.collectAsState()
    val tags by createFeedbackComponent.tags.collectAsState()
    val selectTags by createFeedbackComponent.selectedTags.collectAsState()
    val isDataChange by createFeedbackComponent.isDataChange.collectAsState()
    val isCheckError by createFeedbackComponent.isCheckError.collectAsState()
    var isLoading by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    // 提交失败的原因就地展示, 不靠一闪而过的 toast: 用户写的内容还在, 直接再点一次即可
    var submitError by remember { mutableStateOf<FeedbackError?>(null) }
    var feedbackTitle by rememberSaveable { mutableStateOf(feedbackRequest.title) }
    val onBack = {
        if (isDataChange) {
            showExitDialog = true
        } else {
            createFeedbackComponent.onGoBack()
        }
    }
    val markdownCode = remember {
        mutableStateOf(TextFieldValue(feedbackRequest.content))
    }

    val localActivity = LocalComponentActivity.current
    val uploadingImages = remember { mutableStateListOf<UploadingImage>() }

    val imageFilePickerAndUploader = rememberImageUploader(
        localActivity = localActivity,
        commonComponent = appComponent as CommonComponent,
        onPickerSuccess = { files ->
            files.forEachIndexed { index, uri ->
                val newUploadingImage = UploadingImage(localUri = uri.toString())
                uploadingImages.add(index, newUploadingImage)
            }
        },
        onUploadFailure = { index, msg ->
            if (index >= 0) {
                uploadingImages[index] = uploadingImages[index].copy(isError = true)
            } else {
                ActionUtils.showError(msg)
            }
        },
        onImageUploaded = { index, strapiImages ->
            strapiImages.firstOrNull()?.let { strapiImage ->
                uploadingImages[index] = uploadingImages[index].copy(
                    id = strapiImage.id,
                    progress = 1f,
                    strapiImage = strapiImage,
                    isUploaded = true,
                    isError = false
                )
                strapiImage.id?.let { imageId ->
                    createFeedbackComponent.addImage(imageId)
                }
            }
        },
        onProgressUpdate = { index, progress ->
            if (index >= 0) {
                uploadingImages[index] = uploadingImages[index].copy(progress = progress)
            }
        }
    )

    BaseScreen(
        title = stringResource(id = R.string.feedback_create),
        onGoBack = onBack,
        supportGlassEffect = true,
        actions = {}
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                // 键盘弹出时收缩滚动视口，标题/正文输入与提交按钮都留在键盘上方。
                .imePadding()
                .padding(AppTheme.dimens.pageHorizontal),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap)
        ) {
            item {
                DataMultipleSelector(
                    showEdit = false,
                    modifier = Modifier,
                    value = selectTags,
                    color = Color.Unspecified,
                    selectedItemColor = MaterialTheme.colorScheme.secondaryContainer,
                    onValueChange = {
                        createFeedbackComponent.setSelected(it)
                    },
                    entries = tags,
                    title = stringResource(R.string.select_groups),
                    titleIcon = null,
                    itemContentText = {
                        it.name
                    },
                    onNewItemChange = {
                    },
                    onDeleteChange = {
                    },
                    onEditItemChange = { _, _ ->
                    }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.feedback_title_hint),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "*",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                GlassOutlinedTextField(
                    value = feedbackTitle,
                    onValueChange = {
                        feedbackTitle = it
                        submitError = null
                        createFeedbackComponent.updateTitle(it)
                    },
                    placeholder = {
                        LabelText(
                            text = stringResource(R.string.feedback_title_placeholder)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isError = isCheckError && feedbackRequest.title.isEmpty(),
                    colors = AppTheme.colors.getOutlinedTextFieldColors(),
                    shape = AppTheme.shapes.getTextFieldShape()
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.feedback_content_hint),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "*",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                GlassOutlinedTextField(
                    isError = isCheckError && feedbackRequest.content.isEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    value = markdownCode.value,
                    onValueChange = {
                        markdownCode.value = it
                        submitError = null
                        createFeedbackComponent.updateContent(it.text)
                    },
                    placeholder = {
                        LabelText(
                            text = stringResource(R.string.feedback_placeholder)
                        )
                    },
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                    shape = AppTheme.shapes.getTextFieldShape(),
                    colors = AppTheme.colors.getOutlinedTextFieldColors(),
                )

                if (isCheckError) {
                    Text(
                        text = stringResource(id = R.string.fields_required),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            item {
                Text(
                    text = stringResource(id = R.string.feedback_upload_image),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                ImageUploadGallery(
                    modifier = Modifier.fillMaxWidth(),
                    images = uploadingImages,
                    onAddClick = {
                        // 上传需要登录 (Strapi Authenticated 角色才有 upload 权限),
                        // 未登录先弹统一登录组件, 登录成功后自动继续打开文件选择器.
                        ActionUtils.showLogin(source = "feedback_upload_image") {
                            imageFilePickerAndUploader.pickImage()
                        }
                    },
                    onImageRemove = { strapiImage ->
                        uploadingImages.removeAll {
                            it.localUri == strapiImage.localUri
                        }
                    }
                )
            }

            submitError?.let { error ->
                item {
                    SubmissionErrorHint(message = stringResource(error.messageRes()))
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        coroutineScope.launch {
                            isLoading = true
                            submitError = null
                            createFeedbackComponent.submitFeedback(
                                onFailed = { error ->
                                    isLoading = false
                                    submitError = error
                                },
                                onSuccess = {
                                    AppToastHost.showToast(
                                        message = getString(R.string.feedback_onSuccess),
                                        duration = ToastDuration.Long
                                    )
                                    isLoading = false
                                    createFeedbackComponent.onGoBack()
                                }
                            )
                        }
                    },
                    text = stringResource(id = R.string.feedback_submit)
                )
            }

        }

        if (isLoading) {
            LoadingOverlay()
        }
    }

    ExitWithoutSavingDialog(
        onExit = createFeedbackComponent.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog
    )
}

/**
 * 提交失败的原地提示: 说清是哪种失败、内容没丢、下一步怎么做。
 */
@Composable
private fun SubmissionErrorHint(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@StringRes
private fun FeedbackError.messageRes(): Int = when (this) {
    FeedbackError.Network -> R.string.feedback_error_network
    FeedbackError.Auth -> R.string.feedback_error_auth
    FeedbackError.Invalid -> R.string.feedback_error_invalid
    FeedbackError.RateLimited -> R.string.feedback_error_rate_limited
    FeedbackError.Server -> R.string.feedback_error_server
    FeedbackError.Unknown -> R.string.feedback_failed
}
