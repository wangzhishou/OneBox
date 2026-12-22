package com.wanbaohe.periodic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.interfaces.chemistry.Element
import com.wanbaohe.core.interfaces.chemistry.PeriodicTableService
import com.wanbaohe.core.ui.utils.BaseComponent
import dagger.Binds
import dagger.Module
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

@Module
@InstallIn(SingletonComponent::class)
internal interface ChemistryModule {
    @Binds
    fun table(service: OfflinePeriodicTable): PeriodicTableService
}

internal class OfflinePeriodicTable @Inject constructor() : PeriodicTableService {
    override val elements = elementData

    override fun search(query: String, names: List<String>): List<Element> {
        val term = query.trim()
        if (term.isEmpty()) return elements
        return elements.filter {
            it.number.toString() == term || it.symbol.contains(term, ignoreCase = true) ||
                names[it.number - 1].contains(term, ignoreCase = true)
        }.sortedByDescending { it.symbol.equals(term, ignoreCase = true) }
    }
}

class PeriodicTableComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchers: DispatchersHolder,
    internal val table: PeriodicTableService,
) : BaseComponent(dispatchers, componentContext) {
    // 页面状态随组件存活:旋转只重组 Compose,壳层切换(竖屏抽屉/横屏 Rail)会销毁页面组合,
    // remember/rememberSaveable 均不可靠,选中元素、图层与相机因此统一托管在这里。
    internal var number by mutableIntStateOf(DEFAULT_ELEMENT)
    internal var layer by mutableStateOf(Layer.Families)
    internal var kelvin by mutableIntStateOf(ROOM_TEMP_K)
    internal var highlight by mutableStateOf(Highlight())
    internal var search by mutableStateOf(false)
    internal var details by mutableStateOf(false)
    internal val camera = TableCamera(componentScope)

    @AssistedFactory
    interface Factory {
        operator fun invoke(componentContext: ComponentContext, onGoBack: () -> Unit): PeriodicTableComponent
    }

    private companion object {
        const val DEFAULT_ELEMENT = 26
        const val ROOM_TEMP_K = 298
    }
}
