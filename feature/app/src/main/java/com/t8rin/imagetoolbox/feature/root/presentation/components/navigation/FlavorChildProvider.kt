package com.t8rin.imagetoolbox.feature.root.presentation.components.navigation

import com.arkivanov.decompose.ComponentContext
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

interface FlavorChildProvider {
    fun create(
        config: Screen,
        componentContext: ComponentContext,
        onGoBack: () -> Unit,
        onNavigate: (Screen) -> Unit,
    ): NavigationChild?
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FlavorChildProviderMultibindsModule {
    @Multibinds
    abstract fun flavorChildProviders(): Set<FlavorChildProvider>
}
