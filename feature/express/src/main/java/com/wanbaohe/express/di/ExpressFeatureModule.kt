package com.wanbaohe.express.di

import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.navigation.ScreenExpress
import com.shifenmiao.common.handle.navigation.AppNavigationTarget
import com.shifenmiao.common.handle.navigation.AppNavigationTargetType
import com.shifenmiao.common.handle.navigation.ExtraAppNavigationTargetProvider
import com.shifenmiao.interfaces.singleton.AppContext
import com.wanbaohe.core.ui.utils.navigation.ExtraScreenEntriesProvider
import com.wanbaohe.express.R
import com.wanbaohe.express.service.DefaultExpressService
import com.wanbaohe.express.service.ExpressService
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ExpressServiceModule {
    @Binds
    @Singleton
    abstract fun bindExpressService(impl: DefaultExpressService): ExpressService
}

@Module
@InstallIn(SingletonComponent::class)
object ExpressEntriesModule {

    @Provides
    @IntoSet
    fun provideExpressExtraScreenEntries(): ExtraScreenEntriesProvider =
        object : ExtraScreenEntriesProvider {
            override fun provideScreens(): List<Screen> = listOf(ScreenExpress())
        }

    @Provides
    @IntoSet
    fun provideExpressExtraNavTargets(): ExtraAppNavigationTargetProvider =
        object : ExtraAppNavigationTargetProvider {
            override fun provideTargets(): List<AppNavigationTarget> {
                val base = ScreenExpress()
                return listOf(
                    AppNavigationTarget(
                        targetType = AppNavigationTargetType.SCREEN,
                        routeKey = base.routeKey,
                        canonicalName = "screen.${base.routeKey}",
                        title = AppContext.getContext().getString(R.string.express_title),
                        description = AppContext.getContext().getString(R.string.express_description),
                        aliases = listOf(
                            "express", "kuaidi", "kuaidi100", "parcel", "tracking",
                            "快递", "快递查询", "查快递", "包裹查询", "物流查询", "查物流",
                        ),
                        deeplink = ExpressService.HOME_DEEPLINK,
                        screenBuilder = { params ->
                            ScreenExpress(
                                num = params["num"]?.trim()?.takeIf { it.isNotEmpty() },
                                com = params["com"]?.trim()?.takeIf { it.isNotEmpty() },
                                historyId = (params["historyId"] ?: params["history_id"])
                                    ?.takeIf { it.isNotBlank() },
                            )
                        },
                    )
                )
            }
        }
}
