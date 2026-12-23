package com.wanbaohe.core.ui.utils.navigation

import android.util.Log

import com.shifenmiao.interfaces.singleton.AppContext
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

interface ExtraScreenEntriesProvider {
    fun provideScreens(): List<Screen>
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ExtraScreenEntriesMultibindsModule {
    @Multibinds
    abstract fun extraScreenEntriesProviders(): Set<ExtraScreenEntriesProvider>
}

@dagger.hilt.EntryPoint
@InstallIn(SingletonComponent::class)
interface ExtraScreenEntriesEntryPoint {
    fun extraScreenEntriesProviders(): Set<ExtraScreenEntriesProvider>
}

/** 返回 null 表示本次加载失败（如启动早期上下文未就绪），调用方不应缓存，下次访问重试。 */
internal fun loadExtraScreenEntriesOrNull(): List<Screen>? = runCatching {
    EntryPointAccessors.fromApplication(
        AppContext.getContext(),
        ExtraScreenEntriesEntryPoint::class.java,
    ).extraScreenEntriesProviders().flatMap { it.provideScreens() }
}.onFailure {
    Log.w("ScreenConstants", "extra screen entries load deferred", it)
}.getOrNull()
