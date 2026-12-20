/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.appmanager.domain

import android.net.Uri
import androidx.compose.runtime.Immutable

enum class AppManagerTab(val route: String) {
    USER("user"),
    SYSTEM("system"),
    ARCHITECTURE("architecture");

    companion object {
        fun fromRoute(route: String): AppManagerTab =
            entries.find { it.route == route } ?: USER
    }
}

enum class AppSortOption {
    SIZE_DESC,
    NAME_ASC,
    UPDATE_TIME_DESC,
    INSTALL_TIME_DESC,
}

enum class Page16KbStatus {
    COMPATIBLE,
    NEEDS_ADAPTATION,
    NO_NATIVE_LIBS,
    ONLY_32_BIT,
    UNKNOWN,
}

enum class NativeLibAlignmentStatus {
    ALIGNED_16KB,
    UNALIGNED,
    UNKNOWN,
    NOT_APPLICABLE_32BIT,
}

enum class SdkCategory {
    FRAMEWORK,
    NETWORK,
    UI,
    ANALYTICS,
    PUSH,
    ADS,
    PAYMENT,
    MAP,
    MEDIA,
    STORAGE,
    AI,
    OTHER,
}

enum class ArchOverviewFilter {
    ALL,
    NEEDS_16KB,
    COMPATIBLE_16KB,
    NO_NATIVE,
    ONLY_32_BIT,
    UNKNOWN,
    SPLIT_APK,
}

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean,
    val isSplitApk: Boolean,
    val splitCount: Int,
    val apkSizeBytes: Long,
    val sourceDir: String,
    val splitSourceDirs: List<String>,
    val minSdk: Int,
    val targetSdk: Int,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val installerPackageName: String?,
    val uid: Int,
    val canUninstall: Boolean,
)

@Immutable
data class PermissionEntry(
    val name: String,
    val isGranted: Boolean,
)

@Immutable
data class ApkFileEntry(
    val fileName: String,
    val path: String,
    val sizeBytes: Long,
)

@Immutable
data class AppExtraInfo(
    val sha256Signatures: List<String>,
    val sha1Signatures: List<String>,
    val requestedPermissions: List<PermissionEntry>,
    val apkFiles: List<ApkFileEntry>,
    val dataDir: String?,
    val nativeLibraryDir: String?,
)

@Immutable
data class NativeLibInfo(
    val fileName: String,
    val abi: String,
    val apkEntryName: String,
    val sourceApkName: String,
    val sizeBytes: Long,
    val is64Bit: Boolean,
    val minLoadAlignment: Long,
    val alignmentStatus: NativeLibAlignmentStatus,
)

@Immutable
data class DetectedSdkInfo(
    val name: String,
    val category: SdkCategory,
    val version: String? = null,
    val evidence: String,
)

@Immutable
data class ComponentItem(
    val name: String,
    val shortName: String,
    val exported: Boolean,
    val enabled: Boolean,
    val extra: String? = null,
)

@Immutable
data class AppArchitectureReport(
    val app: InstalledAppInfo,
    val abis: List<String>,
    val page16KbStatus: Page16KbStatus,
    val nativeLibs: List<NativeLibInfo>,
    val totalNativeSizeBytes: Long,
    val detectedSdks: List<DetectedSdkInfo>,
    val activities: List<ComponentItem>,
    val services: List<ComponentItem>,
    val receivers: List<ComponentItem>,
    val providers: List<ComponentItem>,
)

@Immutable
data class AppArchitectureSummary(
    val app: InstalledAppInfo,
    val abis: List<String>,
    val page16KbStatus: Page16KbStatus,
    val nativeLibCount: Int,
    val unaligned64LibCount: Int,
    val frameworks: List<String>,
)

@Immutable
data class ArchitectureOverviewStats(
    val totalScanned: Int,
    val compatible16KbCount: Int,
    val needsAdaptation16KbCount: Int,
    val noNativeLibsCount: Int,
    val only32BitCount: Int,
    val unknownCount: Int,
    val splitApkCount: Int,
    val abiCounts: Map<String, Int>,
    val frameworkCounts: Map<String, Int>,
    val targetSdkCounts: Map<Int, Int>,
    val items: List<AppArchitectureSummary>,
)

@Immutable
data class ArchitectureScanProgress(
    val scanned: Int,
    val total: Int,
    val isComplete: Boolean,
    val stats: ArchitectureOverviewStats?,
)

@Immutable
data class PreparedShareFile(
    val uri: Uri,
    val mimeType: String,
    val displayName: String,
)

sealed interface AppExportResult {
    data class Success(
        val displayName: String,
        val savedLocation: String,
        val exportedCount: Int = 1,
    ) : AppExportResult

    data class Failure(
        val errorMessage: String,
    ) : AppExportResult
}
