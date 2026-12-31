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

package com.wanbaohe.profile.clearspace.ui

import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.utils.humanFileSize
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClearCache
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStorage
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.storage.StorageDirectoryUsage
import com.wanbaohe.core.storage.StorageTier
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.other.RevealDirection
import com.wanbaohe.core.ui.widget.other.RevealValue
import com.wanbaohe.core.ui.widget.other.SwipeToReveal
import com.wanbaohe.core.ui.widget.other.rememberRevealState
import com.wanbaohe.core.ui.widget.other.reset
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.profile.clearspace.model.AppStorageSnapshot
import com.wanbaohe.profile.clearspace.model.CacheBucket
import com.wanbaohe.profile.clearspace.model.CacheBucketKind

internal fun LazyListScope.appStorageItems(
    snapshot: AppStorageSnapshot?,
    isLoading: Boolean,
    clearingKey: String?,
    onClearAllCaches: () -> Unit,
    onClearDirectory: (StorageDirectory) -> Unit,
    onClearTier: (StorageTier) -> Unit,
    onClearBucket: (String) -> Unit,
    onOpenDirectory: (StorageDirectory) -> Unit,
    onOpenBucket: (String) -> Unit,
    onOpenLocalModels: () -> Unit,
) {
    item(key = "device_overview", contentType = "overview") {
        AppStorageOverviewCard(
            snapshot = snapshot,
            isLoading = isLoading,
            isClearingAll = clearingKey == "all_caches",
            onClearAllCaches = onClearAllCaches,
        )
    }

    if (snapshot == null) return

    val cacheRows = buildList {
        snapshot.breakdown.details
            .filter { it.directory.tier == StorageTier.CACHE && it.bytes > 0L }
            .forEach { add(CacheRow.Registered(it)) }
        snapshot.cacheBuckets.forEach { add(CacheRow.Extra(it)) }
    }.sortedByDescending { it.bytes }
    val resourceDetails = snapshot.breakdown.details
        .filter { it.directory.tier == StorageTier.RESOURCES && it.bytes > 0L }
        .sortedByDescending { it.bytes }
    val modelDetails = snapshot.breakdown.details
        .filter { it.directory.tier == StorageTier.MODELS && it.bytes > 0L }
        .sortedByDescending { it.bytes }

    item(key = "header_cache", contentType = "section_header") {
        StorageTierHeader(
            title = stringResource(R.string.clear_space_tier_cache),
            totalBytes = snapshot.totalCacheBytes,
            actionLabel = if (snapshot.totalCacheBytes > 0L) stringResource(R.string.clear_space_action_clear) else null,
            actionIcon = Icons.Outlined.LineDeleteOutline,
            isBusy = clearingKey == "all_caches" || clearingKey == StorageTier.CACHE.name,
            onAction = onClearAllCaches,
        )
    }

    items(
        items = cacheRows,
        key = { it.key },
        contentType = { "storage_row" },
    ) { row ->
        when (row) {
            is CacheRow.Registered -> StorageDirectoryRow(
                item = row.usage,
                isBusy = clearingKey == row.usage.directory.name || clearingKey == "all_caches",
                onClear = { onClearDirectory(row.usage.directory) },
                onOpen = { onOpenDirectory(row.usage.directory) },
            )

            is CacheRow.Extra -> StorageItemRow(
                icon = cacheBucketIcon(row.bucket),
                title = bucketLabel(row.bucket),
                subtitle = stringResource(R.string.clear_space_file_count_format, row.bucket.fileCount),
                bytes = row.bucket.bytes,
                isClearable = true,
                isBusy = clearingKey == row.bucket.id || clearingKey == "all_caches" || clearingKey == StorageTier.CACHE.name,
                onClear = { onClearBucket(row.bucket.id) },
                onOpen = { onOpenBucket(row.bucket.id) },
            )
        }
    }

    if (resourceDetails.isNotEmpty()) {
        item(key = "header_resources", contentType = "section_header") {
            StorageTierHeader(
                title = stringResource(R.string.clear_space_tier_resources),
                totalBytes = snapshot.totalResourcesBytes,
                actionLabel = stringResource(R.string.clear_space_action_clear),
                actionIcon = Icons.Outlined.LineDeleteOutline,
                isBusy = clearingKey == StorageTier.RESOURCES.name,
                onAction = { onClearTier(StorageTier.RESOURCES) },
            )
        }
        items(
            items = resourceDetails,
            key = { "dir_${it.directory.name}" },
            contentType = { "storage_row" },
        ) { item ->
            StorageDirectoryRow(
                item = item,
                isBusy = clearingKey == item.directory.name || clearingKey == StorageTier.RESOURCES.name,
                onClear = { onClearDirectory(item.directory) },
                onOpen = { onOpenDirectory(item.directory) },
            )
        }
    }

    if (modelDetails.isNotEmpty()) {
        item(key = "header_models", contentType = "section_header") {
            StorageTierHeader(
                title = stringResource(R.string.clear_space_tier_models),
                totalBytes = snapshot.totalModelsBytes,
                actionLabel = stringResource(R.string.clear_space_action_manage),
                actionIcon = Icons.Outlined.LineSettings,
                isBusy = clearingKey == StorageTier.MODELS.name,
                onAction = onOpenLocalModels,
            )
        }
        items(
            items = modelDetails,
            key = { "dir_${it.directory.name}" },
            contentType = { "storage_row" },
        ) { item ->
            StorageDirectoryRow(
                item = item,
                isBusy = clearingKey == item.directory.name,
                onClear = { onClearDirectory(item.directory) },
                onOpen = { onOpenDirectory(item.directory) },
            )
        }
    }

    item(key = "user_data_protected", contentType = "protected_row") {
        ProtectedUserDataCard(totalBytes = snapshot.totalUserDataBytes)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppStorageOverviewCard(
    snapshot: AppStorageSnapshot?,
    isLoading: Boolean,
    isClearingAll: Boolean,
    onClearAllCaches: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineStorage,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.clear_space_device_storage),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (isLoading) {
                    GlassCircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else if (snapshot != null) {
                    Text(
                        text = stringResource(
                            R.string.clear_space_app_total_format,
                            humanFileSize(snapshot.totalAppBytes),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (snapshot != null) {
                GlassLinearProgressIndicator(
                    progress = { snapshot.device.usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.surfaceContainer,
                )
                Text(
                    text = stringResource(
                        R.string.clear_space_device_usage_format,
                        humanFileSize(snapshot.device.usedBytes),
                        humanFileSize(snapshot.device.totalBytes),
                        humanFileSize(snapshot.device.availableBytes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val cacheBytes = snapshot.totalCacheBytes
                GlassButton(
                    onClick = onClearAllCaches,
                    enabled = !isClearingAll && cacheBytes > 0L,
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    if (isClearingAll) {
                        GlassCircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.LineClearCache,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.clear_space_action_clear_all_cache,
                            humanFileSize(cacheBytes),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StorageTierHeader(
    title: String,
    totalBytes: Long,
    actionLabel: String?,
    actionIcon: ImageVector,
    isBusy: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = humanFileSize(totalBytes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null) {
            GlassIconButton(
                onClick = onAction,
                enabled = !isBusy,
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionLabel,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun StorageDirectoryRow(
    item: StorageDirectoryUsage,
    isBusy: Boolean,
    onClear: () -> Unit,
    onOpen: () -> Unit,
) {
    StorageItemRow(
        icon = storageItemIcon(item.directory),
        title = directoryLabel(item.directory),
        subtitle = stringResource(R.string.clear_space_file_count_format, item.fileCount),
        bytes = item.bytes,
        isClearable = item.directory.tier.isClearableByCleaner,
        isBusy = isBusy,
        onClear = onClear,
        onOpen = onOpen,
    )
}

@Composable
private fun StorageItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    bytes: Long,
    isClearable: Boolean,
    isBusy: Boolean,
    onClear: () -> Unit,
    onOpen: () -> Unit,
) {
    val revealState = rememberRevealState()
    LaunchedEffect(isBusy) {
        if (isBusy) revealState.reset()
    }
    LaunchedEffect(revealState.currentValue) {
        if (
            revealState.currentValue == RevealValue.FullyRevealedStart &&
            isClearable && !isBusy
        ) {
            onClear()
            revealState.animateTo(RevealValue.Default)
        }
    }
    SwipeToReveal(
        modifier = Modifier.fillMaxWidth(),
        enableSwipe = isClearable && !isBusy,
        directions = setOf(RevealDirection.EndToStart),
        maxRevealDp = 76.dp,
        state = revealState,
        alphaTransformEnabled = true,
        revealedContentEnd = {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(76.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = stringResource(R.string.clear_space_action_clear),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        swipeableContent = {
            GlassCard(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .glassBackground(
                                style = GlassStyle.Medium,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small,
                                borderWidth = 0.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = humanFileSize(bytes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isBusy) {
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassCircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.LineKeyboardArrowRight,
                            contentDescription = stringResource(R.string.clear_space_action_browse),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(OneBoxDesignSystem.chevronSize),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ProtectedUserDataCard(totalBytes: Long) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.clear_space_tier_user_data),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = humanFileSize(totalBytes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassSurface(
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = stringResource(R.string.clear_space_protected_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun directoryLabel(directory: StorageDirectory): String = when (directory) {
    StorageDirectory.SPEECH_TEMP,
    StorageDirectory.VOICE_STUDIO_AUDIO -> stringResource(R.string.voice_studio_title)
    StorageDirectory.TTS_CACHE -> stringResource(R.string.clear_space_dir_tts_cache)
    StorageDirectory.IMAGE_CACHE -> stringResource(R.string.clear_space_dir_image_cache)
    StorageDirectory.LOGS -> stringResource(R.string.clear_space_dir_logs)
    StorageDirectory.SHARE_STAGING -> stringResource(R.string.clear_space_dir_share_staging)
    StorageDirectory.TMP -> stringResource(R.string.clear_space_dir_tmp)
    StorageDirectory.DOWNLOADED_FONTS -> stringResource(R.string.clear_space_dir_downloaded_fonts)
    StorageDirectory.TEXT_CARD_PAPERS -> stringResource(R.string.clear_space_dir_text_card_papers)
    StorageDirectory.REMOTE_RESOURCES -> stringResource(R.string.clear_space_dir_remote_resources)
    StorageDirectory.POETRY_DATA -> stringResource(R.string.clear_space_dir_poetry_data)
    StorageDirectory.LLM_MODELS -> stringResource(R.string.clear_space_dir_llm_models)
    StorageDirectory.LLM_INFERENCE_CACHE -> stringResource(R.string.clear_space_dir_llm_inference_cache)
    StorageDirectory.OCR_MODELS -> stringResource(R.string.clear_space_dir_ocr_models)
    StorageDirectory.CUTOUT_MODELS -> stringResource(R.string.clear_space_dir_cutout_models)
    StorageDirectory.BOARD_WEIGHTS -> stringResource(R.string.profile_item_local_models)
    StorageDirectory.XIANGQI_WEIGHTS -> stringResource(R.string.clear_space_dir_xiangqi_weights)
    StorageDirectory.UI_AUTOMATION_SCREENSHOTS -> stringResource(R.string.clear_space_bucket_ui_automation)
    else -> directory.relativePath
}

@Composable
internal fun bucketLabel(bucket: CacheBucket): String = when (bucket.kind) {
    CacheBucketKind.COIL -> stringResource(R.string.clear_space_bucket_coil)
    CacheBucketKind.WEBVIEW -> stringResource(R.string.clear_space_bucket_webview)
    CacheBucketKind.HTTP -> stringResource(R.string.clear_space_bucket_http)
    CacheBucketKind.IMAGE_COMPRESSED -> stringResource(R.string.clear_space_bucket_image_compressed)
    CacheBucketKind.CAMERA_WATERMARK -> stringResource(R.string.clear_space_bucket_camera_watermark)
    CacheBucketKind.UI_AUTOMATION -> stringResource(R.string.clear_space_bucket_ui_automation)
    CacheBucketKind.CODE_CACHE -> stringResource(R.string.clear_space_bucket_code)
    CacheBucketKind.LOOSE_FILES -> stringResource(R.string.clear_space_bucket_loose)
    CacheBucketKind.OTHER -> bucket.rawName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.clear_space_bucket_loose)
}

private sealed interface CacheRow {
    val bytes: Long
    val key: String

    data class Registered(val usage: StorageDirectoryUsage) : CacheRow {
        override val bytes: Long = usage.bytes
        override val key: String = "dir_${usage.directory.name}"
    }

    data class Extra(val bucket: CacheBucket) : CacheRow {
        override val bytes: Long = bucket.bytes
        override val key: String = "bucket_${bucket.id}"
    }
}
