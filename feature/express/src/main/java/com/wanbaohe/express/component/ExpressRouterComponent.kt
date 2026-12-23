package com.wanbaohe.express.component

import android.content.Context
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.express.R
import com.wanbaohe.express.model.ExpressCandidate
import com.wanbaohe.express.model.ExpressConfig
import com.wanbaohe.express.model.ExpressErrorCode
import com.wanbaohe.express.model.ExpressHistoryDetailItem
import com.wanbaohe.express.model.ExpressHistoryFilter
import com.wanbaohe.express.model.ExpressHistorySummaryItem
import com.wanbaohe.express.model.ExpressQueryRequest
import com.wanbaohe.express.model.ExpressQueryResult
import com.wanbaohe.express.model.ExpressRouteParams
import com.wanbaohe.express.model.ExpressStatusGroup
import com.wanbaohe.express.model.ExpressStatusMapper
import com.wanbaohe.express.service.ExpressService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ExpressPage {
    data object Main : ExpressPage
    data object Detail : ExpressPage
}

data class ExpressUiState(
    val page: ExpressPage = ExpressPage.Main,
    val manualCom: String? = null,
    val autoCom: String? = null,
    val candidates: List<ExpressCandidate> = emptyList(),
    val isQuerying: Boolean = false,
    val queryErrorCode: ExpressErrorCode? = null,
    val filter: ExpressHistoryFilter = ExpressHistoryFilter.ALL,
    val history: List<ExpressHistorySummaryItem> = emptyList(),
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val deliveringCount: Int = 0,
    val exceptionCount: Int = 0,
    val detail: ExpressHistoryDetailItem? = null,
    val detailLoaded: Boolean = false,
    val detailCooldownSec: Int = 0,
    val config: ExpressConfig = ExpressConfig(),
    val phoneSheetVisible: Boolean = false,
    val carrierSheetVisible: Boolean = false,
    val noteTargetId: String? = null,
    val actionTargetId: String? = null,
) {
    val effectiveCom: String? get() = manualCom ?: autoCom
}

private data class ExpressBaseState(
    val page: ExpressPage = ExpressPage.Main,
    val manualCom: String? = null,
    val autoCom: String? = null,
    val candidates: List<ExpressCandidate> = emptyList(),
    val isQuerying: Boolean = false,
    val queryErrorCode: ExpressErrorCode? = null,
    val config: ExpressConfig = ExpressConfig(),
    val phoneSheetVisible: Boolean = false,
    val carrierSheetVisible: Boolean = false,
    val noteTargetId: String? = null,
    val actionTargetId: String? = null,
    val cooldownTick: Long = 0L,
)

private data class DetailLoadResult(
    val loaded: Boolean,
    val detail: ExpressHistoryDetailItem?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExpressRouterComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted params: ExpressRouteParams,
    @Assisted private val onGoBack: () -> Unit,
    private val service: ExpressService,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    @AssistedFactory
    interface Factory {
        fun create(
            componentContext: ComponentContext,
            params: ExpressRouteParams,
            onGoBack: () -> Unit,
        ): ExpressRouterComponent
    }

    val initialNumInput: String = params.num.orEmpty()

    private val _base = MutableStateFlow(
        ExpressBaseState(
            page = if (!params.historyId.isNullOrBlank()) ExpressPage.Detail else ExpressPage.Main,
            manualCom = params.com?.lowercase(),
        )
    )
    private val _detailId = MutableStateFlow(params.historyId?.takeIf { it.isNotBlank() })
    private val _filter = MutableStateFlow(ExpressHistoryFilter.ALL)

    private val cooldownDeadlines = ConcurrentHashMap<String, Long>()
    private var cooldownTickerJob: Job? = null
    private var pendingPhoneNum: String = ""
    private var pendingPhoneCom: String? = null
    private var autoSuggestJob: Job? = null

    private val detailFlow = _detailId.flatMapLatest { id ->
        if (id == null) {
            flowOf(DetailLoadResult(loaded = true, detail = null))
        } else {
            service.observeDetail(id)
                .map { DetailLoadResult(loaded = true, detail = it) }
                .onStart { emit(DetailLoadResult(loaded = false, detail = null)) }
        }
    }

    private val initialUiState = ExpressUiState(
        page = if (!params.historyId.isNullOrBlank()) ExpressPage.Detail else ExpressPage.Main,
        manualCom = params.com?.lowercase(),
        detailLoaded = params.historyId.isNullOrBlank(),
    )

    val uiState: StateFlow<ExpressUiState> = combine(
        _base,
        _filter,
        service.observeSummaries(),
        detailFlow,
    ) { base, filter, summaries, detailLoad ->
        val filtered = summaries.filter { ExpressStatusMapper.matchesFilter(it, filter) }
        val detail = detailLoad.detail
        ExpressUiState(
            page = base.page,
            manualCom = base.manualCom,
            autoCom = base.autoCom,
            candidates = base.candidates,
            isQuerying = base.isQuerying,
            queryErrorCode = base.queryErrorCode,
            filter = filter,
            history = filtered,
            totalCount = summaries.size,
            activeCount = summaries.count {
                ExpressStatusMapper.groupOf(it.state, it.statusCode, it.isCheck) == ExpressStatusGroup.ACTIVE
            },
            deliveringCount = summaries.count {
                it.state == "5" && ExpressStatusMapper.groupOf(it.state, it.statusCode, it.isCheck) == ExpressStatusGroup.ACTIVE
            },
            exceptionCount = summaries.count {
                ExpressStatusMapper.groupOf(it.state, it.statusCode, it.isCheck) == ExpressStatusGroup.EXCEPTION
            },
            detail = detail,
            detailLoaded = detailLoad.loaded,
            detailCooldownSec = detail?.let { remainingCooldownSec(it.num) } ?: 0,
            config = base.config,
            phoneSheetVisible = base.phoneSheetVisible,
            carrierSheetVisible = base.carrierSheetVisible,
            noteTargetId = base.noteTargetId,
            actionTargetId = base.actionTargetId,
        )
    }.flowOn(defaultDispatcher).stateIn(componentScope, SharingStarted.Eagerly, initialUiState)

    init {
        componentScope.launch(ioDispatcher) {
            val cfg = service.getConfig()
            _base.update { it.copy(config = cfg) }
        }
    }

    fun goBackToParent() = onGoBack()

    fun onBackArrow() {
        if (!handleBack()) onGoBack()
    }

    fun handleBack(): Boolean {
        val b = _base.value
        return when {
            b.phoneSheetVisible -> {
                _base.update { it.copy(phoneSheetVisible = false) }
                true
            }
            b.carrierSheetVisible -> {
                _base.update { it.copy(carrierSheetVisible = false) }
                true
            }
            b.noteTargetId != null -> {
                _base.update { it.copy(noteTargetId = null) }
                true
            }
            b.actionTargetId != null -> {
                _base.update { it.copy(actionTargetId = null) }
                true
            }
            b.page == ExpressPage.Detail -> {
                _base.update { it.copy(page = ExpressPage.Main, queryErrorCode = null) }
                _detailId.value = null
                true
            }
            else -> false
        }
    }

    fun onNumInputChange(text: String) {
        val clean = cleanInput(text)
        currentCleanNum = clean
        val localCandidates = service.suggestLocal(clean)
        _base.update {
            it.copy(
                autoCom = localCandidates.firstOrNull()?.com,
                candidates = localCandidates,
                queryErrorCode = null,
            )
        }
        autoSuggestJob?.cancel()
        if (clean.length in 6..40 && localCandidates.isEmpty() && clean.any { ch -> ch.isDigit() }) {
            autoSuggestJob = componentScope.launch(ioDispatcher) {
                delay(450L)
                val remote = service.recognizeRemote(clean)
                if (remote.isNotEmpty()) {
                    _base.update { current ->
                        if (currentCleanNum == clean) {
                            current.copy(
                                autoCom = remote.first().com,
                                candidates = mergeCandidates(remote, localCandidates),
                            )
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    private var currentCleanNum: String = initialNumInput.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT)
    private fun cleanInput(text: String): String =
        text.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT)

    private fun mergeCandidates(
        remote: List<ExpressCandidate>,
        local: List<ExpressCandidate>,
    ): List<ExpressCandidate> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<ExpressCandidate>(remote.size + local.size)
        (remote + local).forEach { c ->
            if (c.com.isNotBlank() && seen.add(c.com)) out.add(c)
        }
        return out.take(4)
    }

    fun selectCarrier(com: String?) {
        _base.update { it.copy(manualCom = com, carrierSheetVisible = false, queryErrorCode = null) }
    }

    fun openCarrierSheet() = _base.update { it.copy(carrierSheetVisible = true) }

    fun dismissCarrierSheet() = _base.update { it.copy(carrierSheetVisible = false) }

    fun dismissPhoneSheet() = _base.update { it.copy(phoneSheetVisible = false) }

    fun submitPhoneFromSheet(rawPhone: String): Boolean {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length !in 4..15 || pendingPhoneNum.isBlank()) return false
        requestQueryWithGate(num = pendingPhoneNum, com = pendingPhoneCom, phone = digits)
        return true
    }

    fun setFilter(filter: ExpressHistoryFilter) = _filter.update { filter }

    fun openDetail(id: String) {
        _detailId.value = id
        _base.update { it.copy(page = ExpressPage.Detail, queryErrorCode = null) }
    }

    fun openNoteEditor(id: String) = _base.update { it.copy(noteTargetId = id, actionTargetId = null) }

    fun dismissNoteSheet() = _base.update { it.copy(noteTargetId = null) }

    fun openActionSheet(id: String) = _base.update { it.copy(actionTargetId = id) }

    fun closeActionSheet() = _base.update { it.copy(actionTargetId = null) }

    fun requestQueryFromInput(rawNum: String, phone: String? = null) {
        requestQueryWithGate(num = rawNum, com = _base.value.manualCom, phone = phone)
    }

    fun refreshDetail(detail: ExpressHistoryDetailItem, phone: String? = null) {
        if (remainingCooldownSec(detail.num) > 0) {
            ActionUtils.showToast(R.string.express_err_cooldown_short)
            return
        }
        requestQueryWithGate(num = detail.num, com = detail.com, phone = phone ?: detail.phoneLast4)
    }

    fun requestQueryWithGate(num: String, com: String?, phone: String?) {
        pendingPhoneNum = num
        pendingPhoneCom = com
        val point = _base.value.config.queryPointsCost.coerceAtLeast(0)
        ActionUtils.ensureLoginAndCheckPoints(
            source = ExpressService.SOURCE_POINTS,
            point = point,
            requireVerified = true,
            onPointsFailure = {
                ActionUtils.showToast(R.string.express_no_points)
                AppEventBus.emit(
                    MainClickEvent(from = MainClickEventFrom.HOME, type = MainShowType.BUY_COFFEE)
                )
            },
            onSuccess = {
                if (!_base.value.isQuerying) {
                    _base.update { it.copy(isQuerying = true, queryErrorCode = null) }
                    componentScope.launch(ioDispatcher) {
                        val result = service.query(
                            ExpressQueryRequest(
                                num = num,
                                com = com,
                                phone = phone,
                            )
                        )
                        handleQueryResult(result, attemptedNum = num)
                    }
                }
            },
        )
    }

    private fun handleQueryResult(result: ExpressQueryResult, attemptedNum: String) {
        when (result) {
            is ExpressQueryResult.Success -> {
                _base.update {
                    it.copy(
                        isQuerying = false,
                        queryErrorCode = null,
                        phoneSheetVisible = false,
                        page = ExpressPage.Detail,
                    )
                }
                _detailId.value = result.id
                startCooldownFor(result.detail.num, ExpressService.QUERY_COOLDOWN_SECONDS)
            }
            is ExpressQueryResult.Failure -> {
                _base.update {
                    it.copy(
                        isQuerying = false,
                        queryErrorCode = result.code,
                        phoneSheetVisible = result.code == ExpressErrorCode.PHONE_REQUIRED,
                    )
                }
                if (result.code == ExpressErrorCode.RATE_LIMITED || result.code == ExpressErrorCode.COOLDOWN) {
                    val seconds = if (result.code == ExpressErrorCode.COOLDOWN && result.cooldownSeconds > 0) {
                        result.cooldownSeconds
                    } else {
                        ExpressService.QUERY_COOLDOWN_SECONDS
                    }
                    startCooldownFor(attemptedNum, seconds)
                }
            }
        }
    }

    private fun cooldownKey(num: String): String =
        num.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT)

    private fun remainingCooldownSec(num: String): Int {
        val key = cooldownKey(num)
        val deadline = cooldownDeadlines[key] ?: return 0
        val remainMs = deadline - System.currentTimeMillis()
        if (remainMs <= 0L) {
            cooldownDeadlines.remove(key)
            return 0
        }
        return ((remainMs + 999L) / 1000L).toInt()
    }

    private fun startCooldownFor(num: String, seconds: Int) {
        cooldownDeadlines[cooldownKey(num)] = System.currentTimeMillis() + seconds * 1000L
        _base.update { it.copy(cooldownTick = it.cooldownTick + 1L) }
        cooldownTickerJob?.cancel()
        cooldownTickerJob = componentScope.launch(ioDispatcher) {
            while (cooldownDeadlines.isNotEmpty()) {
                delay(1000L)
                cooldownDeadlines.keys.forEach { key -> remainingCooldownSec(key) }
                _base.update { it.copy(cooldownTick = it.cooldownTick + 1L) }
            }
        }
    }

    fun togglePin(item: ExpressHistorySummaryItem) {
        componentScope.launch(ioDispatcher) { service.setPinned(item.id, !item.isPinned) }
    }

    fun togglePinById(id: String, currentPinned: Boolean) {
        componentScope.launch(ioDispatcher) { service.setPinned(id, !currentPinned) }
    }

    fun saveAlias(id: String, alias: String) {
        _base.update { it.copy(noteTargetId = null) }
        componentScope.launch(ioDispatcher) { service.updateAlias(id, alias) }
    }

    fun deleteItem(id: String) {
        _base.update { it.copy(actionTargetId = null) }
        if (uiState.value.detail?.id == id) {
            _detailId.value = null
            _base.update { it.copy(page = ExpressPage.Main) }
        }
        componentScope.launch(ioDispatcher) { service.deleteHistory(id) }
    }

    fun clearHistory() {
        componentScope.launch(ioDispatcher) {
            service.clearHistory()
            AppToastHost.showActionToast(
                message = context.getString(R.string.express_history_cleared),
                actionLabel = context.getString(R.string.express_undo),
                onAction = {
                    componentScope.launch(ioDispatcher) { service.undoClearHistory() }
                },
            )
        }
    }
}
