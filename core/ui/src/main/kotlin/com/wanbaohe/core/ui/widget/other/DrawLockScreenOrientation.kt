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

package com.wanbaohe.core.ui.widget.other

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity


@Composable
fun DrawLockScreenOrientation() {
    if (!LocalSettingsState.current.lockDrawOrientation) return

    val activity = LocalComponentActivity.current
    DisposableEffect(activity) {
        val originalOrientation = activity.requestedOrientation
        activity.lockOrientation()
        onDispose {
            activity.requestedOrientation = originalOrientation
        }
    }
}

@Composable
fun LockScreenOrientation(
    mode: Int? = null
) {
    val activity = LocalComponentActivity.current
    DisposableEffect(activity, mode) {
        val originalOrientation = activity.requestedOrientation
        activity.lockOrientation(mode)
        onDispose {
            activity.requestedOrientation = originalOrientation
        }
    }
}

private fun Activity.lockOrientation(mode: Int? = null) {
    val currentDisplay = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        display
    } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
    }

    val rotation = currentDisplay?.rotation ?: Surface.ROTATION_0
    val orientation: Int = when (resources.configuration.orientation) {
        Configuration.ORIENTATION_LANDSCAPE -> {
            if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_90) {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
        }

        Configuration.ORIENTATION_PORTRAIT -> {
            if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_270) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            }
        }

        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    requestedOrientation = mode ?: orientation
}