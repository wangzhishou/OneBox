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

package com.wanbaohe.core.ui.utils.content_pickers

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import com.wanbaohe.camera.CameraCaptureContract
import com.wanbaohe.camera.CameraCaptureRequest
import com.t8rin.dynamic.theme.LocalDynamicThemeState
import com.shifenmiao.model.event.PermissionRequest
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.CameraAlt
import com.t8rin.imagetoolbox.core.settings.presentation.model.PicturePickerMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils
import com.wanbaohe.core.ui.utils.helper.IntentUtils.parcelable
import com.wanbaohe.core.ui.utils.helper.IntentUtils.parcelableArrayList
import com.wanbaohe.core.ui.utils.helper.clipList
import com.wanbaohe.core.ui.utils.helper.createMediaPickerIntent
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import com.t8rin.imagetoolbox.core.utils.makeLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt


private class ImagePickerImpl(
    private val context: Context,
    private val mode: ImagePickerMode,
    private val currentAccent: Color,
    private val photoPickerSingle: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>,
    private val photoPickerMultiple: ManagedActivityResultLauncher<PickVisualMediaRequest, List<Uri>>,
    private val getContent: ManagedActivityResultLauncher<Intent, ActivityResult>,
    private val takePhoto: ManagedActivityResultLauncher<CameraCaptureRequest, Uri?>,
    private val onCreateTakePhotoUri: (Uri) -> Unit,
    private val imageExtension: String,
    private val pickerTitle: String?,
    private val onFailure: (Throwable) -> Unit,
) : ImagePicker {
    override fun pickImage() {
        val cameraAction = {
            val imagesFolder = File(context.cacheDir, "images")
            runCatching {
                imagesFolder.mkdirs()
                val file = File(imagesFolder, "${Random.nextLong()}.jpg")
                FileProvider.getUriForFile(
                    context,
                    context.fileProviderAuthority,
                    file
                )
            }.onFailure {
                it.makeLog("Image Picker")
            }.onSuccess {
                onCreateTakePhotoUri(it)
                takePhoto.launch(CameraCaptureRequest(outputUri = it))
            }
        }
        val photoPickerMediaType = resolvePhotoPickerMediaType(imageExtension)
        val singlePhotoPickerAction = {
            photoPickerSingle.launch(
                PickVisualMediaRequest(photoPickerMediaType)
            )
        }
        val multiplePhotoPickerAction = {
            photoPickerMultiple.launch(
                PickVisualMediaRequest(photoPickerMediaType)
            )
        }
        val galleryAction = {
            val intent = Intent(Intent.ACTION_PICK).apply {
                setDataAndType(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    "image/$imageExtension"
                )
                if (mode == ImagePickerMode.GalleryMultiple) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
            getContent.launch(
                Intent.createChooser(
                    intent,
                    context.getString(R.string.pick_image)
                )
            )
        }
        val embeddedAction = {
            getContent.launch(
                createMediaPickerIntent(
                    context = context,
                    allowMultiple = mode == ImagePickerMode.EmbeddedMultiple,
                    currentAccent = currentAccent,
                    imageExtension = imageExtension,
                    title = pickerTitle,
                )
            )
        }
        val getContentAction = {
            val intent = Intent().apply {
                type = "image/$imageExtension"
                action = Intent.ACTION_OPEN_DOCUMENT
                putExtra(
                    Intent.EXTRA_ALLOW_MULTIPLE,
                    mode == ImagePickerMode.GetContentMultiple
                )
            }
            getContent.launch(
                Intent.createChooser(
                    intent,
                    context.getString(R.string.pick_image)
                )
            )
        }

        mode.makeLog("Image Picker Start")

        val runAction: (() -> Any?) -> Unit = { action ->
            runCatching {
                action()
            }.onFailure {
                it.makeLog("Image Picker Failure")
                if (it is SecurityException && mode == ImagePickerMode.CameraCapture) {
                    onFailure(CameraException())
                } else onFailure(it)
            }.onSuccess {
                mode.makeLog("Image Picker Success")
            }
        }

        val runPhotoPickerWithFallback: (() -> Any?) -> Unit = { primaryAction ->
            runCatching {
                primaryAction()
            }.onFailure {
                it.makeLog("Image Picker PhotoPicker Fallback")
                // 极少数精简 ROM 缺少系统 PhotoPicker 时，自动降级为同样免权限的 SAF(OpenDocument)
                runAction(getContentAction)
            }.onSuccess {
                mode.makeLog("Image Picker Success")
            }
        }

        when (mode) {
            ImagePickerMode.PhotoPickerSingle -> runPhotoPickerWithFallback(singlePhotoPickerAction)
            ImagePickerMode.PhotoPickerMultiple -> runPhotoPickerWithFallback(multiplePhotoPickerAction)
            ImagePickerMode.CameraCapture -> {
                ContextUtils.requestPermissionAndExecute(
                    context = context,
                    permissions = arrayOf(Manifest.permission.CAMERA),
                    permissionRequest = PermissionRequest.CAMERA,
                    onGranted = { runAction(cameraAction) }
                )
            }

            // 系统相册/文件选择器靠返回 URI 的临时授权即可读图,不需要存储权限
            ImagePickerMode.GallerySingle,
            ImagePickerMode.GalleryMultiple -> runAction(galleryAction)

            ImagePickerMode.GetContentSingle,
            ImagePickerMode.GetContentMultiple -> runAction(getContentAction)

            // 直接打开内置选图器，由其页面内部完整承接权限申请、部分授权管理与免权限系统选择器兜底
            ImagePickerMode.Embedded,
            ImagePickerMode.EmbeddedMultiple -> runAction(embeddedAction)
        }
    }

    override fun pickImageWithMode(
        picker: Picker,
        picturePickerMode: PicturePickerMode
    ) {
        val multiple = picker == Picker.Multiple
        val mode = when (picturePickerMode) {
            PicturePickerMode.Embedded -> if (multiple) ImagePickerMode.EmbeddedMultiple else ImagePickerMode.Embedded
            PicturePickerMode.PhotoPicker -> if (multiple) ImagePickerMode.PhotoPickerMultiple else ImagePickerMode.PhotoPickerSingle
            PicturePickerMode.Gallery -> if (multiple) ImagePickerMode.GalleryMultiple else ImagePickerMode.GallerySingle
            PicturePickerMode.GetContent -> if (multiple) ImagePickerMode.GetContentMultiple else ImagePickerMode.GetContentSingle
            PicturePickerMode.CameraCapture -> ImagePickerMode.CameraCapture
        }

        val basePicker = ImagePickerImpl(
            context = context,
            mode = mode,
            currentAccent = currentAccent,
            photoPickerSingle = photoPickerSingle,
            photoPickerMultiple = photoPickerMultiple,
            getContent = getContent,
            takePhoto = takePhoto,
            onCreateTakePhotoUri = onCreateTakePhotoUri,
            imageExtension = imageExtension,
            pickerTitle = pickerTitle,
            onFailure = onFailure
        )

        basePicker.pickImage()
    }
}

@Stable
@Immutable
interface ImagePicker : ResultLauncher {

    fun pickImage()

    fun pickImageWithMode(
        picker: Picker,
        picturePickerMode: PicturePickerMode
    )

    override fun launch() = pickImage()

}

enum class ImagePickerMode {
    Embedded,
    EmbeddedMultiple,
    PhotoPickerSingle,
    PhotoPickerMultiple,
    GallerySingle,
    GalleryMultiple,
    GetContentSingle,
    GetContentMultiple,
    CameraCapture
}

enum class Picker {
    Single, Multiple
}

@Composable
fun localImagePickerMode(
    picker: Picker = Picker.Single,
    mode: PicturePickerMode = LocalSettingsState.current.picturePickerMode,
): ImagePickerMode {
    return remember(mode, picker) {
        derivedStateOf {
            val multiple = picker == Picker.Multiple

            when (mode) {
                PicturePickerMode.Embedded -> if (multiple) ImagePickerMode.EmbeddedMultiple else ImagePickerMode.Embedded
                PicturePickerMode.PhotoPicker -> if (multiple) ImagePickerMode.PhotoPickerMultiple else ImagePickerMode.PhotoPickerSingle
                PicturePickerMode.Gallery -> if (multiple) ImagePickerMode.GalleryMultiple else ImagePickerMode.GallerySingle
                PicturePickerMode.GetContent -> if (multiple) ImagePickerMode.GetContentMultiple else ImagePickerMode.GetContentSingle
                PicturePickerMode.CameraCapture -> ImagePickerMode.CameraCapture
            }
        }
    }.value
}

@Composable
fun rememberImagePicker(
    picker: Picker = Picker.Single,
    imageExtension: String = DefaultExtension,
    title: String? = null,
    onFailure: () -> Unit = {},
    onSuccess: (List<Uri>) -> Unit,
): ImagePicker = rememberImagePicker(
    mode = localImagePickerMode(picker = picker),
    imageExtension = imageExtension,
    title = title,
    onFailure = onFailure,
    onSuccess = onSuccess
)

@JvmName("rememberSingleImagePicker")
@Composable
fun rememberImagePicker(
    imageExtension: String = DefaultExtension,
    onFailure: () -> Unit = {},
    onSuccess: (Uri) -> Unit,
): ImagePicker = rememberImagePicker(
    mode = localImagePickerMode(picker = Picker.Single),
    imageExtension = imageExtension,
    onFailure = onFailure,
    onSuccess = {
        it.firstOrNull()?.let(onSuccess)
    }
)

@JvmName("rememberMultipleImagePicker")
@Composable
fun rememberImagePicker(
    imageExtension: String = DefaultExtension,
    onFailure: () -> Unit = {},
    onSuccess: (List<Uri>) -> Unit,
): ImagePicker = rememberImagePicker(
    mode = localImagePickerMode(picker = Picker.Multiple),
    imageExtension = imageExtension,
    onFailure = onFailure,
    onSuccess = onSuccess
)

@Composable
fun rememberImagePicker(
    mode: ImagePickerMode,
    imageExtension: String = DefaultExtension,
    title: String? = null,
    onFailure: () -> Unit = {},
    onSuccess: (List<Uri>) -> Unit,
): ImagePicker {
    val scope = rememberCoroutineScope()
    val context = LocalComponentActivity.current

    val photoPickerSingle = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            scope.launch {
                delay(300.milliseconds)
                uri?.takeIf {
                    it != Uri.EMPTY
                }?.let {
                    onSuccess(listOf(it))
                } ?: onFailure()
            }
        }
    )
    val photoPickerMultiple = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris ->
            scope.launch {
                delay(300.milliseconds)
                uris.takeIf { it.isNotEmpty() }?.let(onSuccess) ?: onFailure()
            }
        }
    )

    val getContent = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val intent = result.data
            val data = intent?.data
            val clipData = intent?.clipData

            val resultList: List<Uri> = clipData?.clipList()
                ?: if (data != null) {
                    listOf(data)
                } else if (intent?.action == Intent.ACTION_SEND_MULTIPLE) {
                    intent.parcelableArrayList<Uri>(Intent.EXTRA_STREAM) ?: emptyList()
                } else if (intent?.action == Intent.ACTION_SEND) {
                    listOfNotNull(intent.parcelable<Uri>(Intent.EXTRA_STREAM))
                } else {
                    emptyList()
                }

            scope.launch {
                delay(300.milliseconds)
                resultList.takeIf { it.isNotEmpty() }?.let(onSuccess) ?: onFailure()
            }
        }
    )

    var takePhotoUri by rememberSaveable {
        mutableStateOf<Uri?>(null)
    }
    val takePhoto = rememberLauncherForActivityResult(
        contract = CameraCaptureContract(),
        onResult = { resultUri ->
            scope.launch {
                val uri = takePhotoUri
                delay(300.milliseconds)
                if (resultUri != null && uri != null && uri != Uri.EMPTY) {
                    onSuccess(listOf(resultUri))
                } else onFailure()
                takePhotoUri = null
            }
        }
    )

    val currentAccent = LocalDynamicThemeState.current.colorTuple.value.primary

    return remember(
        imageExtension,
        currentAccent,
        photoPickerSingle,
        photoPickerMultiple,
        getContent,
        takePhoto,
        mode,
        title,
    ) {
        derivedStateOf {
            ImagePickerImpl(
                context = context,
                mode = mode,
                currentAccent = currentAccent,
                photoPickerSingle = photoPickerSingle,
                photoPickerMultiple = photoPickerMultiple,
                getContent = getContent,
                takePhoto = takePhoto,
                onCreateTakePhotoUri = {
                    takePhotoUri = it
                },
                imageExtension = imageExtension,
                pickerTitle = title,
                onFailure = {
                    onFailure()

                    when (it) {
                        is CameraException -> {
                            AppToastHost.showToast(
                                message = context.getString(R.string.grant_camera_permission_to_capture_image),
                                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraAlt
                            )
                        }

                        else -> AppToastHost.handleFileSystemFailure(it)
                    }
                }
            )
        }
    }.value
}

private class CameraException : Throwable("No Camera permission")

private fun resolvePhotoPickerMediaType(
    imageExtension: String
): ActivityResultContracts.PickVisualMedia.VisualMediaType {
    val cleanExt = imageExtension.trim().trimStart('.').lowercase(Locale.ROOT)
    if (cleanExt.isEmpty() || cleanExt == DefaultExtension) {
        return ActivityResultContracts.PickVisualMedia.ImageOnly
    }
    val mimeType = if (cleanExt.contains('/')) {
        cleanExt.takeIf { it.startsWith("image/") }
    } else {
        MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(cleanExt)
            ?.takeIf { it.startsWith("image/") }
    }
    return mimeType?.let(ActivityResultContracts.PickVisualMedia::SingleMimeType)
        ?: ActivityResultContracts.PickVisualMedia.ImageOnly
}

private const val DefaultExtension: String = "*"