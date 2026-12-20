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

package com.wanbaohe.appmanager.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import com.wanbaohe.appmanager.R
import com.wanbaohe.appmanager.domain.ApkFileEntry
import com.wanbaohe.appmanager.domain.AppArchitectureReport
import com.wanbaohe.appmanager.domain.AppArchitectureSummary
import com.wanbaohe.appmanager.domain.AppExportResult
import com.wanbaohe.appmanager.domain.AppExtraInfo
import com.wanbaohe.appmanager.domain.AppManagerService
import com.wanbaohe.appmanager.domain.ArchitectureOverviewStats
import com.wanbaohe.appmanager.domain.ArchitectureScanProgress
import com.wanbaohe.appmanager.domain.ComponentItem
import com.wanbaohe.appmanager.domain.InstalledAppInfo
import com.wanbaohe.appmanager.domain.NativeLibAlignmentStatus
import com.wanbaohe.appmanager.domain.NativeLibInfo
import com.wanbaohe.appmanager.domain.Page16KbStatus
import com.wanbaohe.appmanager.domain.PermissionEntry
import com.wanbaohe.appmanager.domain.PreparedShareFile
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidAppManagerService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatchersHolder,
    private val storageRegistry: AppStorageRegistry,
    private val activityLogRecorder: ActivityLogRecorder,
) : AppManagerService {

    private data class CachedSummary(
        val lastUpdateTime: Long,
        val summary: AppArchitectureSummary,
    )

    private val summaryCache = ConcurrentHashMap<String, CachedSummary>()

    override suspend fun loadInstalledApps(): List<InstalledAppInfo> =
        withContext(dispatchers.ioDispatcher) {
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = queryLauncherActivities(pm, launcherIntent)
            val uniquePackages = LinkedHashSet<String>(resolved.size)
            for (info in resolved) {
                info.activityInfo?.packageName?.let { uniquePackages.add(it) }
            }
            // 确保自身始终可见
            uniquePackages.add(context.packageName)

            val selfPkg = context.packageName
            val apps = ArrayList<InstalledAppInfo>(uniquePackages.size)
            for (pkg in uniquePackages) {
                val pkgInfo = getPackageInfoCompat(pm, pkg, 0) ?: continue
                val appInfo = pkgInfo.applicationInfo ?: continue
                val sourceDir = appInfo.publicSourceDir ?: appInfo.sourceDir ?: continue
                val splitDirs = (appInfo.splitPublicSourceDirs ?: appInfo.splitSourceDirs)
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val apkSize = computeApkTotalBytes(sourceDir, splitDirs)
                val flags = appInfo.flags
                val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                    .getOrDefault(pkg)
                    .ifBlank { pkg }

                apps.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        appName = label,
                        versionName = pkgInfo.versionName.orEmpty().ifBlank { "1.0" },
                        versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo),
                        isSystemApp = isSystem,
                        isUpdatedSystemApp = isUpdatedSystem,
                        isSplitApk = splitDirs.isNotEmpty(),
                        splitCount = splitDirs.size + 1,
                        apkSizeBytes = apkSize,
                        sourceDir = sourceDir,
                        splitSourceDirs = splitDirs,
                        minSdk = appInfo.minSdkVersion,
                        targetSdk = appInfo.targetSdkVersion,
                        firstInstallTime = pkgInfo.firstInstallTime,
                        lastUpdateTime = pkgInfo.lastUpdateTime,
                        installerPackageName = getInstallerPackageCompat(pm, pkg),
                        uid = appInfo.uid,
                        canUninstall = !isSystem && pkg != selfPkg,
                    )
                )
            }
            apps.sortByDescending { it.apkSizeBytes }
            apps
        }

    override suspend fun loadAppExtraInfo(app: InstalledAppInfo): AppExtraInfo =
        withContext(dispatchers.ioDispatcher) {
            val pm = context.packageManager
            val signFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo = getPackageInfoCompat(
                pm,
                app.packageName,
                PackageManager.GET_PERMISSIONS or signFlag,
            )

            val sha256List = ArrayList<String>()
            val sha1List = ArrayList<String>()
            val sigBytes = extractSignatureBytes(pkgInfo)
            for (raw in sigBytes) {
                sha256List.add(digestHex("SHA-256", raw))
                sha1List.add(digestHex("SHA-1", raw))
            }

            val permissions = ArrayList<PermissionEntry>()
            val reqPerms = pkgInfo?.requestedPermissions
            val reqFlags = pkgInfo?.requestedPermissionsFlags
            if (reqPerms != null) {
                for (i in reqPerms.indices) {
                    val granted = reqFlags != null &&
                        i < reqFlags.size &&
                        (reqFlags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                    permissions.add(PermissionEntry(name = reqPerms[i], isGranted = granted))
                }
                permissions.sortWith(compareByDescending<PermissionEntry> { it.isGranted }.thenBy { it.name })
            }

            val apkEntries = buildList {
                val baseFile = File(app.sourceDir)
                add(ApkFileEntry(baseFile.name, app.sourceDir, baseFile.length().coerceAtLeast(0L)))
                app.splitSourceDirs.forEach { splitPath ->
                    val f = File(splitPath)
                    add(ApkFileEntry(f.name, splitPath, f.length().coerceAtLeast(0L)))
                }
            }

            val appInfo = pkgInfo?.applicationInfo
            AppExtraInfo(
                sha256Signatures = sha256List,
                sha1Signatures = sha1List,
                requestedPermissions = permissions,
                apkFiles = apkEntries,
                dataDir = appInfo?.dataDir,
                nativeLibraryDir = appInfo?.nativeLibraryDir,
            )
        }

    override suspend fun analyzeArchitecture(app: InstalledAppInfo): AppArchitectureReport =
        withContext(dispatchers.ioDispatcher) {
            val apkPaths = buildList {
                add(app.sourceDir)
                addAll(app.splitSourceDirs)
            }

            val nativeLibs = ArrayList<NativeLibInfo>()
            val abis = LinkedHashSet<String>()
            val metaInfVersions = LinkedHashMap<String, String?>()
            var hasOkHttp = false
            var hasKotlinMetadata = false
            var totalNativeBytes = 0L
            var hasReadError = false
            var has64Bit = false
            var unaligned64Count = 0
            var unknown64Count = 0

            for (apkPath in apkPaths) {
                val apkFile = File(apkPath)
                if (!apkFile.isFile || !apkFile.canRead()) {
                    hasReadError = true
                    continue
                }
                val sourceApkName = apkFile.name
                val opened = runCatching {
                    ZipFile(apkFile).use { zip ->
                        val entries = zip.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.isDirectory) continue
                            val name = entry.name

                            when {
                                name.startsWith("lib/") && name.endsWith(".so") -> {
                                    val parts = name.split('/')
                                    if (parts.size >= 3) {
                                        val abi = parts[1]
                                        val libFileName = parts.last()
                                        abis.add(abi)
                                        val elfResult = runCatching {
                                            zip.getInputStream(entry).use { ElfPageAlignmentParser.parse(it) }
                                        }.getOrNull()
                                        val classification = classifyNativeLib(abi, elfResult)
                                        if (classification.is64Bit) {
                                            has64Bit = true
                                            when (classification.alignmentStatus) {
                                                NativeLibAlignmentStatus.UNKNOWN -> unknown64Count++
                                                NativeLibAlignmentStatus.UNALIGNED -> unaligned64Count++
                                                NativeLibAlignmentStatus.ALIGNED_16KB,
                                                NativeLibAlignmentStatus.NOT_APPLICABLE_32BIT -> Unit
                                            }
                                        }
                                        val size = entry.size.coerceAtLeast(0L)
                                        totalNativeBytes += size
                                        nativeLibs.add(
                                            NativeLibInfo(
                                                fileName = libFileName,
                                                abi = abi,
                                                apkEntryName = name,
                                                sourceApkName = sourceApkName,
                                                sizeBytes = size,
                                                is64Bit = classification.is64Bit,
                                                minLoadAlignment = classification.minLoadAlignment,
                                                alignmentStatus = classification.alignmentStatus,
                                            )
                                        )
                                    }
                                }

                                name.startsWith("META-INF/") && name.endsWith(".version") -> {
                                    val versionText = runCatching {
                                        zip.getInputStream(entry).bufferedReader().use { it.readLine()?.trim() }
                                    }.getOrNull()
                                    metaInfVersions[name] = versionText
                                }

                                name == "META-INF/kotlin-tooling-metadata.json" -> {
                                    metaInfVersions[name] = null
                                }

                                !hasOkHttp && name.startsWith("okhttp3/") -> {
                                    hasOkHttp = true
                                }

                                !hasKotlinMetadata && name.startsWith("kotlin/") && name.endsWith(".kotlin_builtins") -> {
                                    hasKotlinMetadata = true
                                }
                            }
                        }
                    }
                }
                if (opened.isFailure) {
                    hasReadError = true
                }
            }

            nativeLibs.sortWith(
                compareBy<NativeLibInfo> {
                    when (it.alignmentStatus) {
                        NativeLibAlignmentStatus.UNALIGNED -> 0
                        NativeLibAlignmentStatus.UNKNOWN -> 1
                        NativeLibAlignmentStatus.ALIGNED_16KB -> 2
                        NativeLibAlignmentStatus.NOT_APPLICABLE_32BIT -> 3
                    }
                }.thenByDescending { it.sizeBytes }
            )

            val pm = context.packageManager
            val flags = PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS or
                PackageManager.MATCH_DISABLED_COMPONENTS
            val pkgInfo = getPackageInfoCompat(pm, app.packageName, flags)

            val activities = pkgInfo?.activities?.map { info ->
                ComponentItem(
                    name = info.name,
                    shortName = shortenClassName(app.packageName, info.name),
                    exported = info.exported,
                    enabled = info.enabled,
                    extra = info.permission,
                )
            }.orEmpty().sortedBy { it.shortName }

            val services = pkgInfo?.services?.map { info ->
                ComponentItem(
                    name = info.name,
                    shortName = shortenClassName(app.packageName, info.name),
                    exported = info.exported,
                    enabled = info.enabled,
                    extra = info.permission,
                )
            }.orEmpty().sortedBy { it.shortName }

            val receivers = pkgInfo?.receivers?.map { info ->
                ComponentItem(
                    name = info.name,
                    shortName = shortenClassName(app.packageName, info.name),
                    exported = info.exported,
                    enabled = info.enabled,
                    extra = info.permission,
                )
            }.orEmpty().sortedBy { it.shortName }

            val providers = pkgInfo?.providers?.map { info ->
                ComponentItem(
                    name = info.name,
                    shortName = shortenClassName(app.packageName, info.name),
                    exported = info.exported,
                    enabled = info.enabled,
                    extra = info.authority,
                )
            }.orEmpty().sortedBy { it.shortName }

            val allComponentNames = buildList(
                activities.size + services.size + receivers.size + providers.size
            ) {
                activities.forEach { add(it.name) }
                services.forEach { add(it.name) }
                receivers.forEach { add(it.name) }
                providers.forEach { add(it.name) }
            }

            val detectedSdks = ApkSdkDetector.detectAll(
                nativeLibNames = nativeLibs.map { it.fileName },
                metaInfVersions = metaInfVersions,
                hasOkHttp = hasOkHttp,
                hasKotlinMetadata = hasKotlinMetadata,
                componentClassNames = allComponentNames,
            )

            val pageStatus = resolvePage16KbStatus(
                totalNativeCount = nativeLibs.size,
                has64Bit = has64Bit,
                unaligned64Count = unaligned64Count,
                unknown64Count = unknown64Count,
                hasReadError = hasReadError,
            )
            val sortedAbis = sortAbis(abis)

            // 顺带回填概览缓存，避免重复扫描
            summaryCache[app.packageName] = CachedSummary(
                lastUpdateTime = app.lastUpdateTime,
                summary = AppArchitectureSummary(
                    app = app,
                    abis = sortedAbis,
                    page16KbStatus = pageStatus,
                    nativeLibCount = nativeLibs.size,
                    unaligned64LibCount = unaligned64Count,
                    frameworks = ApkSdkDetector.detectFrameworksFast(
                        nativeLibs.map { it.fileName },
                        metaInfVersions.keys,
                    ),
                ),
            )

            AppArchitectureReport(
                app = app,
                abis = sortedAbis,
                page16KbStatus = pageStatus,
                nativeLibs = nativeLibs,
                totalNativeSizeBytes = totalNativeBytes,
                detectedSdks = detectedSdks,
                activities = activities,
                services = services,
                receivers = receivers,
                providers = providers,
            )
        }

    override fun scanArchitectureOverview(
        apps: List<InstalledAppInfo>,
    ): Flow<ArchitectureScanProgress> = channelFlow {
        val total = apps.size
        if (total == 0) {
            send(
                ArchitectureScanProgress(
                    scanned = 0,
                    total = 0,
                    isComplete = true,
                    stats = buildOverviewStats(emptyList()),
                )
            )
            return@channelFlow
        }

        val completedCount = AtomicInteger(0)
        val semaphore = Semaphore(SCAN_CONCURRENCY)

        send(ArchitectureScanProgress(scanned = 0, total = total, isComplete = false, stats = null))

        val summaries = coroutineScope {
            apps.map { app ->
                async {
                    semaphore.withPermit {
                        val summary = scanSingleSummary(app)
                        val done = completedCount.incrementAndGet()
                        if (done % 4 == 0 && done < total) {
                            trySend(
                                ArchitectureScanProgress(
                                    scanned = done,
                                    total = total,
                                    isComplete = false,
                                    stats = null,
                                )
                            )
                        }
                        summary
                    }
                }
            }.awaitAll()
        }

        send(
            ArchitectureScanProgress(
                scanned = total,
                total = total,
                isComplete = true,
                stats = buildOverviewStats(summaries),
            )
        )
    }.flowOn(dispatchers.ioDispatcher)

    override suspend fun extractApk(app: InstalledAppInfo): AppExportResult =
        withContext(dispatchers.ioDispatcher) {
            runCatching {
                val safeName = sanitizeFileName("${app.appName}_v${app.versionName}")
                val isSplit = app.isSplitApk
                val ext = if (isSplit) "apks" else "apk"
                val fileName = "$safeName.$ext"
                val mimeType = if (isSplit) "application/zip" else "application/vnd.android.package-archive"

                val savedPath = writeToDownloads(
                    fileName = fileName,
                    mimeType = mimeType,
                    relativeSubDir = APK_DOWNLOAD_SUBDIR,
                ) { out ->
                    if (isSplit) {
                        writeSplitApksZip(app, out)
                    } else {
                        FileInputStream(app.sourceDir).use { input ->
                            input.copyTo(out, IO_BUFFER_SIZE)
                        }
                    }
                }

                try {
                    activityLogRecorder.recordAppExport(
                        packageName = app.packageName,
                        actionType = if (isSplit) "extract_apks" else "extract_apk",
                        title = fileName,
                        description = savedPath,
                        appTitle = context.getString(R.string.app_manager_title),
                    )
                } catch (_: Throwable) {
                    // 日志写入异常不阻断主流程
                }

                AppExportResult.Success(
                    displayName = fileName,
                    savedLocation = savedPath,
                    exportedCount = 1,
                )
            }.getOrElse { e ->
                AppExportResult.Failure(e.message ?: "Export failed")
            }
        }

    override suspend fun extractApksBatch(apps: List<InstalledAppInfo>): AppExportResult =
        withContext(dispatchers.ioDispatcher) {
            if (apps.isEmpty()) return@withContext AppExportResult.Failure("No apps selected")
            var successCount = 0
            var lastLocation = ""
            var lastError = ""
            for (app in apps) {
                when (val result = extractApk(app)) {
                    is AppExportResult.Success -> {
                        successCount++
                        lastLocation = result.savedLocation
                    }

                    is AppExportResult.Failure -> {
                        lastError = result.errorMessage
                    }
                }
            }
            if (successCount > 0) {
                AppExportResult.Success(
                    displayName = "$successCount",
                    savedLocation = lastLocation,
                    exportedCount = successCount,
                )
            } else {
                AppExportResult.Failure(lastError.ifBlank { "Batch export failed" })
            }
        }

    override suspend fun prepareShareApk(app: InstalledAppInfo): Result<PreparedShareFile> =
        withContext(dispatchers.ioDispatcher) {
            runCatching {
                val shareRoot = File(storageRegistry.dir(StorageDirectory.SHARE_STAGING), "app_manager")
                if (!shareRoot.exists()) shareRoot.mkdirs()
                // 清理旧的分享暂存包，避免缓存堆积
                shareRoot.listFiles()?.forEach { old ->
                    if (System.currentTimeMillis() - old.lastModified() > SHARE_CLEANUP_AGE_MS) {
                        old.delete()
                    }
                }

                val safeName = sanitizeFileName("${app.appName}_v${app.versionName}")
                val isSplit = app.isSplitApk
                val fileName = if (isSplit) "$safeName.apks" else "$safeName.apk"
                val mimeType = if (isSplit) "application/zip" else "application/vnd.android.package-archive"
                val targetFile = File(shareRoot, fileName)

                FileOutputStream(targetFile).use { out ->
                    if (isSplit) {
                        writeSplitApksZip(app, out)
                    } else {
                        FileInputStream(app.sourceDir).use { input ->
                            input.copyTo(out, IO_BUFFER_SIZE)
                        }
                    }
                }

                val uri = FileProvider.getUriForFile(context, context.fileProviderAuthority, targetFile)
                PreparedShareFile(uri = uri, mimeType = mimeType, displayName = fileName)
            }
        }

    override suspend fun extractIcon(app: InstalledAppInfo): AppExportResult =
        withContext(dispatchers.ioDispatcher) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(app.packageName)
                val bitmap = drawable.toBitmap(width = EXPORT_ICON_PX, height = EXPORT_ICON_PX)
                val safeName = sanitizeFileName("${app.appName}_icon")
                val fileName = "$safeName.png"

                val savedPath = writeToPictures(fileName = fileName) { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }

                try {
                    activityLogRecorder.recordAppExport(
                        packageName = app.packageName,
                        actionType = "extract_icon",
                        title = fileName,
                        description = savedPath,
                        appTitle = context.getString(R.string.app_manager_title),
                    )
                } catch (_: Throwable) {
                    // 日志写入异常不阻断主流程
                }

                AppExportResult.Success(
                    displayName = fileName,
                    savedLocation = savedPath,
                    exportedCount = 1,
                )
            }.getOrElse { e ->
                AppExportResult.Failure(e.message ?: "Icon export failed")
            }
        }

    // ── 内部工具方法 ──────────────────────────────────────────────────────────

    private fun scanSingleSummary(app: InstalledAppInfo): AppArchitectureSummary {
        summaryCache[app.packageName]?.let { cached ->
            if (cached.lastUpdateTime == app.lastUpdateTime) {
                return cached.summary
            }
        }

        val apkPaths = buildList {
            add(app.sourceDir)
            addAll(app.splitSourceDirs)
        }

        val abis = LinkedHashSet<String>()
        val nativeLibNames = ArrayList<String>()
        val metaInfNames = ArrayList<String>()
        var nativeCount = 0
        var has64Bit = false
        var unaligned64Count = 0
        var unknown64Count = 0
        var hasReadError = false

        for (apkPath in apkPaths) {
            val apkFile = File(apkPath)
            if (!apkFile.isFile || !apkFile.canRead()) {
                hasReadError = true
                continue
            }
            val opened = runCatching {
                ZipFile(apkFile).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.isDirectory) continue
                        val name = entry.name
                        when {
                            name.startsWith("lib/") && name.endsWith(".so") -> {
                                val parts = name.split('/')
                                if (parts.size >= 3) {
                                    val abi = parts[1]
                                    abis.add(abi)
                                    nativeLibNames.add(parts.last())
                                    nativeCount++
                                    val elfResult = runCatching {
                                        zip.getInputStream(entry).use { ElfPageAlignmentParser.parse(it) }
                                    }.getOrNull()
                                    val classification = classifyNativeLib(abi, elfResult)
                                    if (classification.is64Bit) {
                                        has64Bit = true
                                        when (classification.alignmentStatus) {
                                            NativeLibAlignmentStatus.UNKNOWN -> unknown64Count++
                                            NativeLibAlignmentStatus.UNALIGNED -> unaligned64Count++
                                            NativeLibAlignmentStatus.ALIGNED_16KB,
                                            NativeLibAlignmentStatus.NOT_APPLICABLE_32BIT -> Unit
                                        }
                                    }
                                }
                            }

                            name.startsWith("META-INF/androidx.compose.") -> {
                                metaInfNames.add(name)
                            }
                        }
                    }
                }
            }
            if (opened.isFailure) {
                hasReadError = true
            }
        }

        val status = resolvePage16KbStatus(
            totalNativeCount = nativeCount,
            has64Bit = has64Bit,
            unaligned64Count = unaligned64Count,
            unknown64Count = unknown64Count,
            hasReadError = hasReadError,
        )

        val summary = AppArchitectureSummary(
            app = app,
            abis = sortAbis(abis),
            page16KbStatus = status,
            nativeLibCount = nativeCount,
            unaligned64LibCount = unaligned64Count,
            frameworks = ApkSdkDetector.detectFrameworksFast(nativeLibNames, metaInfNames),
        )
        summaryCache[app.packageName] = CachedSummary(app.lastUpdateTime, summary)
        return summary
    }

    private fun buildOverviewStats(items: List<AppArchitectureSummary>): ArchitectureOverviewStats {
        var compatible = 0
        var needsAdaptation = 0
        var noNative = 0
        var only32 = 0
        var unknown = 0
        var splitCount = 0
        val abiCounts = LinkedHashMap<String, Int>()
        val frameworkCounts = LinkedHashMap<String, Int>()
        val targetSdkCounts = LinkedHashMap<Int, Int>()

        for (item in items) {
            when (item.page16KbStatus) {
                Page16KbStatus.COMPATIBLE -> compatible++
                Page16KbStatus.NEEDS_ADAPTATION -> needsAdaptation++
                Page16KbStatus.NO_NATIVE_LIBS -> noNative++
                Page16KbStatus.ONLY_32_BIT -> only32++
                Page16KbStatus.UNKNOWN -> unknown++
            }
            if (item.app.isSplitApk) splitCount++
            if (item.abis.isEmpty()) {
                abiCounts[NO_NATIVE_ABI_KEY] = (abiCounts[NO_NATIVE_ABI_KEY] ?: 0) + 1
            } else {
                item.abis.forEach { abi ->
                    abiCounts[abi] = (abiCounts[abi] ?: 0) + 1
                }
            }
            item.frameworks.forEach { fw ->
                frameworkCounts[fw] = (frameworkCounts[fw] ?: 0) + 1
            }
            val sdk = item.app.targetSdk
            targetSdkCounts[sdk] = (targetSdkCounts[sdk] ?: 0) + 1
        }

        val sortedItems = items.sortedWith(
            compareBy<AppArchitectureSummary> {
                when (it.page16KbStatus) {
                    Page16KbStatus.NEEDS_ADAPTATION -> 0
                    Page16KbStatus.ONLY_32_BIT -> 1
                    Page16KbStatus.UNKNOWN -> 2
                    Page16KbStatus.COMPATIBLE -> 3
                    Page16KbStatus.NO_NATIVE_LIBS -> 4
                }
            }.thenByDescending { it.app.apkSizeBytes }
        )

        return ArchitectureOverviewStats(
            totalScanned = items.size,
            compatible16KbCount = compatible,
            needsAdaptation16KbCount = needsAdaptation,
            noNativeLibsCount = noNative,
            only32BitCount = only32,
            unknownCount = unknown,
            splitApkCount = splitCount,
            abiCounts = abiCounts.entries
                .sortedByDescending { it.value }
                .associate { it.key to it.value },
            frameworkCounts = frameworkCounts.entries
                .sortedByDescending { it.value }
                .associate { it.key to it.value },
            targetSdkCounts = targetSdkCounts.entries
                .sortedByDescending { it.key }
                .associate { it.key to it.value },
            items = sortedItems,
        )
    }

    private data class NativeLibClassification(
        val is64Bit: Boolean,
        val minLoadAlignment: Long,
        val alignmentStatus: NativeLibAlignmentStatus,
    )

    private fun classifyNativeLib(
        abi: String,
        elfResult: ElfAlignmentResult?,
    ): NativeLibClassification {
        val is64Bit = if (elfResult?.isValidElf == true) {
            elfResult.is64Bit
        } else {
            isAbi64Bit(abi)
        }
        if (!is64Bit) {
            return NativeLibClassification(
                is64Bit = false,
                minLoadAlignment = elfResult?.minLoadAlignment ?: 0L,
                alignmentStatus = NativeLibAlignmentStatus.NOT_APPLICABLE_32BIT,
            )
        }
        val status = when {
            elfResult == null || !elfResult.isValidElf || elfResult.minLoadAlignment <= 0L ->
                NativeLibAlignmentStatus.UNKNOWN

            elfResult.is16KbAligned -> NativeLibAlignmentStatus.ALIGNED_16KB
            else -> NativeLibAlignmentStatus.UNALIGNED
        }
        return NativeLibClassification(
            is64Bit = true,
            minLoadAlignment = elfResult?.minLoadAlignment ?: 0L,
            alignmentStatus = status,
        )
    }

    private fun resolvePage16KbStatus(
        totalNativeCount: Int,
        has64Bit: Boolean,
        unaligned64Count: Int,
        unknown64Count: Int,
        hasReadError: Boolean,
    ): Page16KbStatus = when {
        unaligned64Count > 0 -> Page16KbStatus.NEEDS_ADAPTATION
        hasReadError -> Page16KbStatus.UNKNOWN
        totalNativeCount == 0 -> Page16KbStatus.NO_NATIVE_LIBS
        !has64Bit -> Page16KbStatus.ONLY_32_BIT
        unknown64Count > 0 -> Page16KbStatus.UNKNOWN
        else -> Page16KbStatus.COMPATIBLE
    }

    private fun writeSplitApksZip(app: InstalledAppInfo, outputStream: OutputStream) {
        val sources = buildList {
            add(File(app.sourceDir))
            app.splitSourceDirs.forEach { add(File(it)) }
        }
        val usedNames = HashSet<String>()
        ZipOutputStream(outputStream).use { zos ->
            zos.setMethod(ZipOutputStream.STORED)
            for (file in sources) {
                if (!file.isFile || !file.canRead()) continue
                var entryName = file.name
                var suffix = 1
                while (!usedNames.add(entryName)) {
                    entryName = "${file.nameWithoutExtension}_$suffix.apk"
                    suffix++
                }
                val crc = computeFileCrc32(file)
                val entry = ZipEntry(entryName).apply {
                    method = ZipEntry.STORED
                    size = file.length()
                    compressedSize = file.length()
                    this.crc = crc
                }
                zos.putNextEntry(entry)
                FileInputStream(file).use { input ->
                    input.copyTo(zos, IO_BUFFER_SIZE)
                }
                zos.closeEntry()
            }
        }
    }

    private fun computeFileCrc32(file: File): Long {
        val crc = CRC32()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        BufferedInputStream(FileInputStream(file)).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                crc.update(buffer, 0, read)
            }
        }
        return crc.value
    }

    private fun writeToDownloads(
        fileName: String,
        mimeType: String,
        relativeSubDir: String,
        writer: (OutputStream) -> Unit,
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/$relativeSubDir",
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore download entry")
            try {
                resolver.openOutputStream(uri)?.use(writer)
                    ?: error("Failed to open output stream")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            val resolvedName = queryMediaStoreDisplayName(uri) ?: fileName
            return "Download/$relativeSubDir/$resolvedName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                relativeSubDir,
            )
            if (!dir.exists()) dir.mkdirs()
            val outFile = resolveUniqueFile(dir, fileName)
            FileOutputStream(outFile).use(writer)
            return outFile.absolutePath
        }
    }

    private fun writeToPictures(
        fileName: String,
        writer: (OutputStream) -> Unit,
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$PICTURE_EXPORT_SUBDIR",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore image entry")
            try {
                resolver.openOutputStream(uri)?.use(writer)
                    ?: error("Failed to open image output stream")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            val resolvedName = queryMediaStoreDisplayName(uri) ?: fileName
            return "Pictures/$PICTURE_EXPORT_SUBDIR/$resolvedName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                PICTURE_EXPORT_SUBDIR,
            )
            if (!dir.exists()) dir.mkdirs()
            val outFile = resolveUniqueFile(dir, fileName)
            FileOutputStream(outFile).use(writer)
            return outFile.absolutePath
        }
    }

    private fun queryMediaStoreDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun resolveUniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dotIndex = fileName.lastIndexOf('.')
        val base = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    private fun computeApkTotalBytes(sourceDir: String, splitDirs: List<String>): Long {
        var total = File(sourceDir).length().coerceAtLeast(0L)
        for (path in splitDirs) {
            total += File(path).length().coerceAtLeast(0L)
        }
        return total
    }

    private fun queryLauncherActivities(pm: PackageManager, intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

    private fun getPackageInfoCompat(pm: PackageManager, packageName: String, flags: Int): PackageInfo? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
        }.getOrNull()

    private fun getInstallerPackageCompat(pm: PackageManager, packageName: String): String? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        }.getOrNull()

    private fun extractSignatureBytes(pkgInfo: PackageInfo?): List<ByteArray> {
        if (pkgInfo == null) return emptyList()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return emptyList()
            val signatures = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            signatures?.map { it.toByteArray() }.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.map { it.toByteArray() }.orEmpty()
        }
    }

    private fun digestHex(algorithm: String, input: ByteArray): String {
        val bytes = MessageDigest.getInstance(algorithm).digest(input)
        val sb = StringBuilder(bytes.size * 3)
        for (i in bytes.indices) {
            if (i > 0) sb.append(':')
            val v = bytes[i].toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    private fun shortenClassName(packageName: String, fullName: String): String =
        if (fullName.startsWith("$packageName.")) {
            fullName.removePrefix(packageName)
        } else {
            fullName
        }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(80)
            .ifBlank { "app" }

    private fun isAbi64Bit(abi: String): Boolean =
        abi == "arm64-v8a" || abi == "x86_64" || abi == "riscv64"

    private fun sortAbis(abis: Set<String>): List<String> {
        val priority = listOf("arm64-v8a", "armeabi-v7a", "armeabi", "x86_64", "x86", "riscv64")
        return abis.sortedWith(
            compareBy<String> { abi ->
                val idx = priority.indexOf(abi)
                if (idx >= 0) idx else priority.size
            }.thenBy { it }
        )
    }

    companion object {
        const val NO_NATIVE_ABI_KEY = "__NO_NATIVE__"
        private const val APK_DOWNLOAD_SUBDIR = "OneBox/APK"
        private const val PICTURE_EXPORT_SUBDIR = "OneBox"
        private const val EXPORT_ICON_PX = 512
        private const val IO_BUFFER_SIZE = 32 * 1024
        private const val SCAN_CONCURRENCY = 4
        private const val SHARE_CLEANUP_AGE_MS = 10 * 60 * 1000L
        private val HEX_CHARS = "0123456789ABCDEF".toCharArray()
    }
}
