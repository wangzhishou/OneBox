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

package com.wanbaohe.markuplayers.presentation.screenLogic.controllers

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.markuplayers.data.recipe.MarkupBatchProcessor
import com.wanbaohe.markuplayers.domain.project.MarkupDocument
import com.wanbaohe.markuplayers.domain.recipe.BatchProgress
import com.wanbaohe.markuplayers.domain.recipe.BatchReport
import com.wanbaohe.markuplayers.domain.recipe.MarkupBatchCancelledException
import com.wanbaohe.markuplayers.domain.recipe.MarkupRecipe
import com.wanbaohe.markuplayers.domain.recipe.RecipeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 配方管理与批量处理领域协作者：从 [com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent]
 * 拆出，独立维护配方列表、批处理选图队列与执行状态。
 */
internal class MarkupRecipeController(
    private val scope: CoroutineScope,
    private val recipeStore: RecipeStore,
    private val batchProcessor: MarkupBatchProcessor,
) {
    private val _recipes = mutableStateOf<List<MarkupRecipe>>(emptyList())
    val recipes: List<MarkupRecipe> by _recipes

    private val _recipeError = mutableStateOf<String?>(null)
    val recipeError: String? by _recipeError

    private val _batchProgress = mutableStateOf<BatchProgress?>(null)
    val batchProgress: BatchProgress? by _batchProgress

    private val _batchReport = mutableStateOf<BatchReport?>(null)
    val batchReport: BatchReport? by _batchReport

    private val _batchImageCount = mutableIntStateOf(0)
    val batchImageCount: Int by _batchImageCount

    private var batchImages: List<String> = emptyList()
    private var batchJob: Job? = null

    fun refreshRecipes() {
        scope.launch {
            try {
                _recipes.value = recipeStore.listRecipes()
                _recipeError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                failure.makeLog(LOG_TAG)
                _recipeError.value = failure.message
            }
        }
    }

    fun saveRecipeFromDocument(name: String, document: MarkupDocument) {
        val recipe = try {
            MarkupRecipe.fromDocument(name, document)
        } catch (failure: Exception) {
            _recipeError.value = failure.message
            return
        }
        scope.launch {
            try {
                recipeStore.saveRecipe(recipe)
                refreshRecipes()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                failure.makeLog(LOG_TAG)
                _recipeError.value = failure.message
            }
        }
    }

    fun deleteRecipe(recipe: MarkupRecipe) {
        scope.launch {
            try {
                recipeStore.deleteRecipe(recipe.id)
                _recipes.update { list -> list.filterNot { it.id == recipe.id } }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                failure.makeLog(LOG_TAG)
                _recipeError.value = failure.message
            }
        }
    }

    fun setBatchImages(uris: List<Uri>) {
        batchImages = uris.map { it.toString() }
        _batchImageCount.value = batchImages.size
        _batchReport.value = null
    }

    fun runBatch(recipe: MarkupRecipe) {
        if (batchJob?.isActive == true || batchImages.isEmpty()) return
        _batchReport.value = null
        _recipeError.value = null
        batchJob = scope.launch {
            try {
                val report = batchProcessor.process(recipe, batchImages) { progress ->
                    _batchProgress.value = progress
                }
                _batchReport.value = report
            } catch (cancelled: MarkupBatchCancelledException) {
                _batchReport.value = cancelled.report
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                failure.makeLog(LOG_TAG)
                _recipeError.value = failure.message
            } finally {
                _batchProgress.value = null
            }
        }
    }

    fun cancelBatch() {
        batchJob?.cancel()
    }

    private companion object {
        const val LOG_TAG = "MarkupRecipeController"
    }
}
