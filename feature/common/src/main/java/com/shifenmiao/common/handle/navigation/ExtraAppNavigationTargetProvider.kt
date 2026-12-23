package com.shifenmiao.common.handle.navigation

import android.util.Log
import com.shifenmiao.interfaces.singleton.AppContext
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

interface ExtraAppNavigationTargetProvider {
    fun provideTargets(): List<AppNavigationTarget>
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ExtraAppNavigationTargetMultibindsModule {
    @Multibinds
    abstract fun extraAppNavigationTargetProviders(): Set<ExtraAppNavigationTargetProvider>
}

@dagger.hilt.EntryPoint
@InstallIn(SingletonComponent::class)
interface ExtraAppNavigationTargetEntryPoint {
    fun extraAppNavigationTargetProviders(): Set<ExtraAppNavigationTargetProvider>
}

/** 返回 null 表示本次加载失败（如启动早期上下文未就绪），调用方不应缓存，下次访问重试。 */
internal fun loadExtraAppNavigationTargetsOrNull(): List<AppNavigationTarget>? = runCatching {
    EntryPointAccessors.fromApplication(
        AppContext.getContext(),
        ExtraAppNavigationTargetEntryPoint::class.java,
    ).extraAppNavigationTargetProviders().flatMap { it.provideTargets() }
}.onFailure {
    Log.w("AppNavigationRegistry", "extra navigation targets load deferred", it)
}.getOrNull()
