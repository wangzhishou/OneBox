package com.wanbaohe.periodic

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
    @AssistedFactory
    interface Factory {
        operator fun invoke(componentContext: ComponentContext, onGoBack: () -> Unit): PeriodicTableComponent
    }
}
