package com.t8rin.imagetoolbox.feature.root.presentation.components.navigation

import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.navigation.ScreenExpress
import androidx.compose.runtime.Composable
import com.arkivanov.decompose.ComponentContext
import com.wanbaohe.express.component.ExpressRouterComponent
import com.wanbaohe.express.model.ExpressRouteParams
import com.wanbaohe.express.screen.ExpressScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

private class ExpressNavigationChild(
    private val component: ExpressRouterComponent,
) : NavigationChild {
    @Composable
    override fun Content() {
        ExpressScreen(component = component)
    }
}

class ExpressFlavorChildProvider @Inject constructor(
    private val factory: ExpressRouterComponent.Factory,
) : FlavorChildProvider {
    override fun create(
        config: Screen,
        componentContext: ComponentContext,
        onGoBack: () -> Unit,
        onNavigate: (Screen) -> Unit,
    ): NavigationChild? {
        val expressConfig = config as? ScreenExpress ?: return null
        val component = factory.create(
            componentContext = componentContext,
            params = ExpressRouteParams(
                num = expressConfig.num,
                com = expressConfig.com,
                historyId = expressConfig.historyId,
            ),
            onGoBack = onGoBack,
        )
        return ExpressNavigationChild(component)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ExpressFlavorChildModule {
    @Binds
    @IntoSet
    abstract fun bindExpressFlavorChildProvider(impl: ExpressFlavorChildProvider): FlavorChildProvider
}
