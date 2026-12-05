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

package com.wanbaohe.core.ui.utils.permission

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

object PermissionUtils {

    fun Context.checkPermissions(
        permissions: List<String>
    ): PermissionResult {

        val permissionPreference = PermissionPreference(this)

        val permissionResult = PermissionResult()

        val permissionStatus: HashMap<String, PermissionStatus> = hashMapOf()

        permissions.forEach { permission ->
            if (hasPermissionAllowed(permission)) {
                permissionPreference.setPermissionAllowed(permission)
                permissionStatus[permission] = PermissionStatus.ALLOWED
            } else {
                // 永久拒绝 = 之前真正发起过系统请求,且系统不再建议展示 rationale
                // (用户勾选"不再询问")。未请求过时 rationale 同样为 false,需靠标记位区分。
                val canShowRationale = (this as? Activity)?.let {
                    ActivityCompat.shouldShowRequestPermissionRationale(it, permission)
                } ?: true
                permissionStatus[permission] = when {
                    permissionPreference.wasPermissionRequested(permission) && !canShowRationale -> {
                        PermissionStatus.DENIED_PERMANENTLY
                    }

                    else -> {
                        PermissionStatus.NOT_GIVEN
                    }
                }
            }
        }

        permissionResult.permissionStatus = permissionStatus

        val isAnyPermissionDeniedPermanently =
            permissionStatus.values.any { it == PermissionStatus.DENIED_PERMANENTLY }

        if (isAnyPermissionDeniedPermanently) {
            permissionResult.finalStatus = PermissionStatus.DENIED_PERMANENTLY
            return permissionResult
        }

        val isAnyPermissionNotGiven =
            permissionStatus.values.any { it == PermissionStatus.NOT_GIVEN }

        if (isAnyPermissionNotGiven) {
            permissionResult.finalStatus = PermissionStatus.NOT_GIVEN
            return permissionResult
        }

        permissionResult.finalStatus = PermissionStatus.ALLOWED
        return permissionResult
    }


    fun Context.askUserToRequestPermissionExplicitly() {
        val intent = Intent().apply {
            action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    fun Context.hasPermissionAllowed(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * 是否已获得图片读取权限：
     * - Android 14+ (API 34+)：完整相册权限 [Manifest.permission.READ_MEDIA_IMAGES]
     *   或部分相册权限 [Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED] 任一已授予即放行；
     * - Android 13 (API 33)：需要 [Manifest.permission.READ_MEDIA_IMAGES]；
     * - Android 12 及以下：需要 [Manifest.permission.READ_EXTERNAL_STORAGE]。
     */
    fun Context.hasMediaImagesAccess(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            hasPermissionAllowed(Manifest.permission.READ_MEDIA_IMAGES) ||
                hasPermissionAllowed(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            hasPermissionAllowed(Manifest.permission.READ_MEDIA_IMAGES)
        }
        else -> {
            hasPermissionAllowed(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /**
     * Android 14+ 是否处于“仅允许访问部分照片”状态：
     * 未授予完整 [Manifest.permission.READ_MEDIA_IMAGES]，但已授予 [Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED]。
     */
    fun Context.isPartialMediaImagesAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !hasPermissionAllowed(Manifest.permission.READ_MEDIA_IMAGES) &&
            hasPermissionAllowed(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

    fun Context.setPermissionsAllowed(permissions: List<String>) {
        permissions.forEach { permission ->
            PermissionPreference(this).setPermissionAllowed(permission)
        }
    }

    // 在真正发起系统权限请求前调用,标记"已请求过",供永久拒绝判定使用
    fun Context.markPermissionRequested(permission: String) {
        PermissionPreference(this).setPermissionRequested(permission)
    }

}


// 使用 SharedPreferences 替代 DataStore+runBlocking，权限标记数据量极小，无需异步
private class PermissionPreference(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences("permissionPreference", Context.MODE_PRIVATE)
    }

    fun wasPermissionRequested(permission: String): Boolean {
        return prefs.getInt(permission, 0) > 0
    }

    fun setPermissionRequested(permission: String) {
        prefs.edit().putInt(permission, 1).apply()
    }

    fun setPermissionAllowed(permission: String) {
        prefs.edit().putInt(permission, 0).apply()
    }

}