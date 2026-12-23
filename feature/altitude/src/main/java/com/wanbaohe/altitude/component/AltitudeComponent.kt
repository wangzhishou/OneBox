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

package com.wanbaohe.altitude.component

import android.annotation.SuppressLint
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.interfaces.singleton.AppContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.wanbaohe.core.ui.utils.BaseComponent
import com.t8rin.logger.makeLog
import com.wanbaohe.altitude.data.AltitudeRepository
import com.wanbaohe.altitude.data.sensor.BarometerAltitudeSource
import com.wanbaohe.altitude.data.sensor.GpsAltitudeSource
import com.wanbaohe.altitude.domain.AltitudeRecord
import com.wanbaohe.altitude.domain.AltitudeSource
import com.wanbaohe.altitude.domain.AltitudeUnit
import com.wanbaohe.altitude.domain.CitySnapshot
import com.wanbaohe.altitude.domain.WeatherSnapshot
import com.wanbaohe.altitude.ui.AltitudeAtmosphereProtocol
import com.wanbaohe.core.weather.domain.model.AirQuality
import com.wanbaohe.core.weather.domain.model.CityInfo
import com.wanbaohe.core.weather.domain.model.PlaceWeather
import com.wanbaohe.core.weather.domain.model.WeatherInfo
import com.wanbaohe.core.weather.domain.repository.WeatherRepository
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import androidx.compose.material3.ColorScheme
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update


private const val TREND_LIMIT = 50
/** 城市/天气刷新最小间隔（毫秒） */
private const val WEATHER_THROTTLE_MS = 60_000L
/** 自动保存触发阈值：海拔变化 >= 5m 或水平位移 >= 50m */
private const val AUTO_SAVE_ALTITUDE_DELTA_METERS = 5f
private const val AUTO_SAVE_DISTANCE_METERS = 50.0
/** 自动保存最小间隔（毫秒），防止定位刚收敛时连续落库 */
private const val AUTO_SAVE_MIN_INTERVAL_MS = 10_000L

/**
 * UI 状态（不可变快照）
 */
@Immutable
data class AltitudeUiState(
    /** 当前 GPS 海拔（米），null = 尚未收到第一个定位 */
    val currentAltitudeMeters: Float? = null,
    /** 水平精度（米） */
    val accuracyMeters: Float = 0f,
    /** 垂直精度（米，不支持时为 0） */
    val verticalAccuracyMeters: Float = 0f,
    /** GPS 垂直精度是否可用（API 26+） */
    val isVerticalAccuracyAvailable: Boolean = false,
    /** 显示单位 */
    val unit: AltitudeUnit = AltitudeUnit.METERS,
    /** GPS 是否可用（硬件/权限层面） */
    val isGpsAvailable: Boolean = true,
    /** 正在等待第一个 GPS 信号 */
    val isAcquiring: Boolean = true,
    /** 相对上次更新的高度变化（米），正=上升，负=下降，null=首次 */
    val altitudeDeltaMeters: Float? = null,
    /** 历史保存记录列表 */
    val history: List<AltitudeRecord> = emptyList(),
    /** 趋势图数据点（时间正序，最近 TREND_LIMIT 条） */
    val trendPoints: List<Float> = emptyList(),
    /** 保存对话框 */
    val showSaveDialog: Boolean = false,
    /** 清空确认对话框 */
    val showClearAllDialog: Boolean = false,
    /** 是否已获得定位权限 */
    val locationPermissionGranted: Boolean = true,
    /** 当前纬度（null = 尚未定位） */
    val latitude: Double? = null,
    /** 当前经度（null = 尚未定位） */
    val longitude: Double? = null,
    /**
     * 当前海拔数据来源：GPS / BAROMETER / null（尚未获取到）
     * GPS 优先；GPS 无高程时自动降级到气压计
     */
    val altitudeSource: AltitudeSource? = null,
    /** 城市/位置信息 */
    val cityInfo: CityInfo? = null,
    /** 当前天气信息 */
    val weatherInfo: WeatherInfo? = null,
    /** 实况、预报、空气、预警聚合 */
    val placeWeather: PlaceWeather? = null,
    /** 天气请求失败且没有可展示的数据 */
    val weatherUnavailable: Boolean = false,
    /** 底部选中标签页索引：0=INSTRUMENT, 1=HISTORY, 2=BOOKMARKS */
    val selectedTab: Int = 0,
    /** 当前选中的历史记录（详情底部弹窗） */
    val selectedRecord: AltitudeRecord? = null,
    /** 待删除的记录 ID（删除确认对话框） */
    val pendingDeleteId: Long? = null
) {
    /** 当前海拔按显示单位格式化 */
    val displayAltitude: String
        get() = currentAltitudeMeters
            ?.let { "%.1f".format(unit.fromMeters(it)) }
            ?: "--"

    /** 精度等级（0~3，越高越精准，用于信号格显示） */
    val accuracyLevel: Int
        get() = when {
            currentAltitudeMeters == null -> 0
            altitudeSource == AltitudeSource.BAROMETER -> 3   // 气压计精度稳定，视为满格
            accuracyMeters <= 5f -> 3
            accuracyMeters <= 15f -> 2
            accuracyMeters <= 40f -> 1
            else -> 0
        }

    /** 趋势状态标签：ASCENDING / DESCENDING / LEVEL */
    val trendBadge: String
        get() {
            val d = altitudeDeltaMeters ?: return "LEVEL"
            return when {
                d > 0.5f -> "ASCENDING"
                d < -0.5f -> "DESCENDING"
                else -> "LEVEL"
            }
        }
}

/**
 * 海拔仪 Component（GPS-only）
 */
class AltitudeComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val repository: AltitudeRepository,
    private val gpsSource: GpsAltitudeSource,
    private val barometerSource: BarometerAltitudeSource,
    private val weatherRepository: WeatherRepository,
    private val shareProvider: ImageShareProvider<Bitmap>
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController: EngineController = EngineController("altitude_atmosphere")

    private val _uiState = MutableStateFlow(
        AltitudeUiState(
            isGpsAvailable = gpsSource.isAvailable,
            locationPermissionGranted = gpsSource.hasPermission()
        )
    )
    val uiState = _uiState.asStateFlow()

    fun setPaused(paused: Boolean) {
        engineController.setPaused(paused)
    }

    fun syncAtmosphere(state: AltitudeUiState) {
        engineController.dispatchPayload(
            AltitudeAtmosphereProtocol.CMD_SET_ATMOSPHERE,
            AltitudeAtmosphereProtocol.encodeAtmosphere(state),
        )
    }

    fun syncTheme(colorScheme: ColorScheme) {
        engineController.dispatchPayload(
            AltitudeAtmosphereProtocol.CMD_SET_THEME,
            AltitudeAtmosphereProtocol.encodeTheme(colorScheme),
        )
    }

    fun updateInteraction(
        tiltX: Float,
        tiltY: Float,
        scrollProgress: Float,
        heroCenterX: Float = 0.5f,
        heroCenterY: Float = 0.77f,
        heroRadius: Float = 0.12f,
    ) {
        engineController.dispatchPayload(
            AltitudeAtmosphereProtocol.CMD_SET_INTERACTION,
            AltitudeAtmosphereProtocol.encodeInteraction(
                tiltX, tiltY, scrollProgress, heroCenterX, heroCenterY, heroRadius,
            ),
        )
    }

    fun updateEngineSnapshot(@Suppress("UNUSED_PARAMETER") snapshot: EngineSnapshot) = Unit

    /** 上一次海拔读数（用于计算 delta） */
    private var previousAltitudeMeters: Float? = null

    /** 上次城市/天气请求的时间戳，用于节流 */
    private var lastWeatherFetchMs: Long = 0L

    /** 上次请求对应的地点。换了位置不受 60 秒节流限制 */
    private var lastWeatherPlaceKey: String? = null

    /** 出口 IP 没解析出城市，改用最近一条带坐标的保存记录 */
    private var networkCityFailed = false

    private var savedWeatherFallbackStarted = false

    private var hasLoadedHistory = false
    private var lastSavedAltitudeMeters: Float? = null
    private var lastSavedLatitude: Double? = null
    private var lastSavedLongitude: Double? = null
    private var lastAutoSaveMs: Long = 0L

    init {
        componentScope.launch(ioDispatcher) {
            restoreLatestWeather()
        }
        if (gpsSource.hasPermission()) {
            startGpsTracking()
            startBarometerFallback()
        } else {
            requestCurrentCityWeather()
        }

        lifecycle.doOnDestroy {
            engineController.close()
        }

        // 订阅历史记录（实时更新）
        repository.getAll()
            .onEach { records ->
                val latest = records.firstOrNull()
                val isInitialLoad = !hasLoadedHistory
                if (isInitialLoad) {
                    hasLoadedHistory = true
                    lastSavedAltitudeMeters = latest?.altitudeMeters?.takeIf { it.isFinite() }
                    lastSavedLatitude = latest?.latitude
                    lastSavedLongitude = latest?.longitude
                }
                val trend = records.take(TREND_LIMIT).reversed()
                    .map { it.altitudeMeters }
                    .filter { it.isFinite() }
                _uiState.update { current ->
                    val base = current.copy(history = records, trendPoints = trend)
                    if (current.locationPermissionGranted) base else base.withSavedAltitude(latest)
                }
                if (isInitialLoad && _uiState.value.locationPermissionGranted) {
                    maybeAutoSave(_uiState.value)
                } else if (!_uiState.value.locationPermissionGranted && networkCityFailed) {
                    fallbackSavedWeather(latest)
                }
            }
            .catch { }
            .launchIn(componentScope)
    }

    /** 进页面先摆上次成功的天气，刷新失败时也留着。已有更新的结果就不覆盖。 */
    private suspend fun restoreLatestWeather() {
        val latest = weatherRepository.latestPlace() ?: return
        val place = latest.place.withClientUpdatedAt(latest.updatedAt)
        if (place.current.temp.isBlank() && place.current.text.isBlank()) return
        _uiState.update { current ->
            if (current.placeWeather != null) return@update current
            current.copy(
                cityInfo = latest.city.takeIf { it.name.isNotBlank() } ?: current.cityInfo,
                placeWeather = place,
                weatherInfo = place.current,
                weatherUnavailable = false,
            )
        }
    }

    /**
     * 没有定位权限时，海拔数字可以先摆上次保存的读数。
     * 天气不跟这条记录走，保留当前已经展示的缓存。
     */
    private fun AltitudeUiState.withSavedAltitude(record: AltitudeRecord?): AltitudeUiState {
        if (record == null) {
            return copy(
                currentAltitudeMeters = null,
                accuracyMeters = 0f,
                latitude = null,
                longitude = null,
                altitudeSource = null,
                isAcquiring = false,
            )
        }
        return copy(
            currentAltitudeMeters = record.altitudeMeters.takeIf { it.isFinite() },
            accuracyMeters = record.accuracyMeters.takeIf { it.isFinite() } ?: 0f,
            latitude = record.latitude,
            longitude = record.longitude,
            altitudeSource = record.source,
            isAcquiring = false,
        )
    }

    /** 不申请定位权限，用出口 IP 查当前城市的天气。失败后再退回保存记录。 */
    private fun requestCurrentCityWeather() {
        componentScope.launch(ioDispatcher) {
            val city = weatherRepository.getCityFromNetwork().getOrNull()
            if (_uiState.value.locationPermissionGranted) return@launch
            if (city != null) {
                publishCityWeather(city)
                return@launch
            }
            networkCityFailed = true
            val record = _uiState.value.history.firstOrNull()
            if (record?.latitude != null && record.longitude != null) {
                fallbackSavedWeather(record)
            } else {
                _uiState.update { state ->
                    if (state.placeWeather == null) state.copy(weatherUnavailable = true) else state
                }
            }
        }
    }

    private fun fallbackSavedWeather(record: AltitudeRecord?) {
        if (savedWeatherFallbackStarted || _uiState.value.locationPermissionGranted) return
        val lat = record?.latitude ?: return
        val lon = record.longitude ?: return
        savedWeatherFallbackStarted = true
        componentScope.launch(ioDispatcher) {
            val city = weatherRepository.getCityAtLocation(lat, lon).getOrNull() ?: run {
                _uiState.update { state ->
                    if (!state.locationPermissionGranted && state.placeWeather == null) {
                        state.copy(weatherUnavailable = true)
                    } else {
                        state
                    }
                }
                return@launch
            }
            publishCityWeather(city)
        }
    }

    private suspend fun publishCityWeather(city: CityInfo) {
        if (_uiState.value.locationPermissionGranted) return
        val place = weatherRepository.getPlaceWeather(city.lat, city.lon)
        if (_uiState.value.locationPermissionGranted) return
        applyConfirmedSnapshot(city, place) { !_uiState.value.locationPermissionGranted }
    }

    /**
     * 城市和天气一起请求。只有这份天气确认属于该城市时才替换当前快照。
     * 请求失败时保留原来的城市、天气和更新时间。
     */
    private fun fetchPlaceSnapshot(lat: Double, lon: Double) {
        componentScope.launch(ioDispatcher) {
            val cityDeferred = async { weatherRepository.getCityAtLocation(lat, lon).getOrNull() }
            val weatherDeferred = async { weatherRepository.getPlaceWeather(lat, lon) }
            val city = cityDeferred.await()
            val weather = weatherDeferred.await()
            if (city != null) makeLog("City: ${city.name}, ${city}")
            weather.exceptionOrNull()?.let { makeLog("Weather error: ${it.message}") }
            applyConfirmedSnapshot(city, weather) { stillAt(lat, lon) }
        }
    }

    private suspend fun applyConfirmedSnapshot(
        city: CityInfo?,
        weather: Result<PlaceWeather>,
        stillValid: () -> Boolean,
    ) {
        if (!stillValid()) return
        val place = weather.getOrNull()
        val confirmedCity = city?.takeIf { it.name.isNotBlank() || it.id.isNotBlank() }
        if (place != null && confirmedCity != null) {
            if (!stillValid()) return
            _uiState.update { state ->
                state.copy(
                    cityInfo = confirmedCity,
                    placeWeather = place,
                    weatherInfo = place.current,
                    weatherUnavailable = false,
                )
            }
            val updatedAt = place.clientUpdatedAtMillis()
            if (updatedAt > 0L) {
                weatherRepository.rememberLatestPlace(confirmedCity, place, updatedAt)
            }
            return
        }
        if (place != null) {
            _uiState.update { state ->
                if (state.placeWeather != null) state
                else state.copy(
                    placeWeather = place,
                    weatherInfo = place.current,
                    weatherUnavailable = false,
                )
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                cityInfo = confirmedCity ?: state.cityInfo,
                weatherUnavailable = state.placeWeather == null,
            )
        }
    }

    private fun stillAt(lat: Double, lon: Double): Boolean {
        val state = _uiState.value
        val currentLat = state.latitude ?: return false
        val currentLon = state.longitude ?: return false
        return kotlin.math.abs(currentLat - lat) < 0.01 &&
            kotlin.math.abs(currentLon - lon) < 0.01
    }

    /**
     * 节流调用：获取城市和天气信息（至少间隔 WEATHER_THROTTLE_MS）
     */
    private fun fetchLocationDataThrottled() {
        val lat = _uiState.value.latitude ?: return
        val lon = _uiState.value.longitude ?: return
        val placeKey = "%.2f,%.2f".format(lat, lon)
        val now = System.currentTimeMillis()
        if (placeKey == lastWeatherPlaceKey && now - lastWeatherFetchMs < WEATHER_THROTTLE_MS) return
        lastWeatherPlaceKey = placeKey
        lastWeatherFetchMs = now
        fetchPlaceSnapshot(lat, lon)
    }

    // ─── 事件 ──────────────────────────────────────────────────────────────

    /**
     * 用户授予定位权限后调用，更新状态并启动 GPS 追踪
     */
    fun onLocationPermissionGranted() {
        if (_uiState.value.locationPermissionGranted) return  // 已在追踪，忽略重复调用
        networkCityFailed = false
        lastWeatherFetchMs = 0L
        _uiState.value = _uiState.value.copy(
            locationPermissionGranted = true,
            isAcquiring = true
        )
        startGpsTracking()
        startBarometerFallback()
    }

    fun toggleUnit() {
        _uiState.value = _uiState.value.copy(
            unit = if (_uiState.value.unit == AltitudeUnit.METERS) AltitudeUnit.FEET
                   else AltitudeUnit.METERS
        )
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index, selectedRecord = null) }
    }

    /** 截图分享：将传入的 Bitmap 通过 ImageShareProvider 分享 */
    fun shareBitmap(bitmap: Bitmap, onComplete: () -> Unit) {
        componentScope.launch {
            shareProvider.shareImage(
                imageInfo = ImageInfo(
                    width = bitmap.width,
                    height = bitmap.height,
                    imageFormat = ImageFormat.Png.Lossless
                ),
                image = bitmap,
                onComplete = onComplete
            )
        }
    }

    fun showSaveDialog() { _uiState.value = _uiState.value.copy(showSaveDialog = true) }
    fun dismissSaveDialog() { _uiState.value = _uiState.value.copy(showSaveDialog = false) }

    fun saveRecord(note: String) {
        val uiState = _uiState.value
        val meters = uiState.currentAltitudeMeters ?: return
        val source = uiState.altitudeSource ?: AltitudeSource.GPS
        markSavedBaseline(meters, uiState.latitude, uiState.longitude)
        componentScope.launch(defaultDispatcher) {
            repository.save(
                AltitudeRecord(
                    altitudeMeters = meters,
                    source = source,
                    accuracyMeters = uiState.accuracyMeters,
                    latitude = uiState.latitude,
                    longitude = uiState.longitude,
                    citySnapshot = uiState.cityInfo?.toSnapshot(),
                    weatherSnapshot = uiState.weatherInfo?.toSnapshot(uiState.placeWeather?.air),
                    note = note.trim()
                )
            )
        }
        _uiState.value = _uiState.value.copy(showSaveDialog = false)
    }

    private fun markSavedBaseline(meters: Float, lat: Double?, lon: Double?) {
        lastSavedAltitudeMeters = meters
        lastSavedLatitude = lat
        lastSavedLongitude = lon
        lastAutoSaveMs = System.currentTimeMillis()
    }

    private fun maybeAutoSave(state: AltitudeUiState) {
        if (!hasLoadedHistory || !state.locationPermissionGranted) return
        val meters = state.currentAltitudeMeters?.takeIf { it.isFinite() } ?: return
        val source = state.altitudeSource ?: return

        val prevAlt = lastSavedAltitudeMeters
        val prevLat = lastSavedLatitude
        val prevLon = lastSavedLongitude
        val lat = state.latitude
        val lon = state.longitude

        val isFirstRecord = prevAlt == null
        val altitudeChanged = prevAlt != null &&
            kotlin.math.abs(meters - prevAlt) >= AUTO_SAVE_ALTITUDE_DELTA_METERS
        val gainedCoordinates = (prevLat == null || prevLon == null) && lat != null && lon != null
        val locationChanged = prevLat != null && prevLon != null && lat != null && lon != null &&
            haversineDistanceMeters(prevLat, prevLon, lat, lon) >= AUTO_SAVE_DISTANCE_METERS

        if (!isFirstRecord && !altitudeChanged && !gainedCoordinates && !locationChanged) return

        val now = System.currentTimeMillis()
        if (!isFirstRecord && now - lastAutoSaveMs < AUTO_SAVE_MIN_INTERVAL_MS) return

        markSavedBaseline(meters, lat, lon)
        componentScope.launch(defaultDispatcher) {
            repository.save(
                AltitudeRecord(
                    altitudeMeters = meters,
                    source = source,
                    accuracyMeters = state.accuracyMeters,
                    latitude = lat,
                    longitude = lon,
                    citySnapshot = state.cityInfo?.toSnapshot(),
                    weatherSnapshot = state.weatherInfo?.toSnapshot(state.placeWeather?.air),
                    note = ""
                )
            )
        }
    }

    fun deleteRecord(id: Long) {
        componentScope.launch(defaultDispatcher) { repository.deleteById(id) }
    }

    fun requestDelete(id: Long) {
        _uiState.value = _uiState.value.copy(pendingDeleteId = id)
    }

    fun confirmDelete() {
        val id = _uiState.value.pendingDeleteId ?: return
        componentScope.launch(defaultDispatcher) { repository.deleteById(id) }
        _uiState.value = _uiState.value.copy(pendingDeleteId = null)
    }

    fun dismissDeleteDialog() {
        _uiState.value = _uiState.value.copy(pendingDeleteId = null)
    }

    fun showClearAllDialog() { _uiState.value = _uiState.value.copy(showClearAllDialog = true) }
    fun dismissClearAllDialog() { _uiState.value = _uiState.value.copy(showClearAllDialog = false) }

    fun clearAll() {
        val current = _uiState.value
        val meters = current.currentAltitudeMeters?.takeIf { it.isFinite() }
        if (meters != null) {
            // 用当前读数锁住基线，避免清空后原地被自动保存立刻写回
            markSavedBaseline(meters, current.latitude, current.longitude)
        } else {
            lastSavedAltitudeMeters = null
            lastSavedLatitude = null
            lastSavedLongitude = null
            lastAutoSaveMs = System.currentTimeMillis()
        }
        componentScope.launch(defaultDispatcher) { repository.clearAll() }
        _uiState.update { it.copy(showClearAllDialog = false, selectedRecord = null) }
    }

    fun selectRecord(record: AltitudeRecord) {
        _uiState.update { it.copy(selectedRecord = record, selectedTab = 0) }
    }

    fun dismissRecordDetail() {
        _uiState.update { it.copy(selectedRecord = null) }
    }

    fun backToHistoryFromPreview() {
        _uiState.update { it.copy(selectedRecord = null, selectedTab = 1) }
    }

    // ─── 私有 ─────────────────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    private fun startGpsTracking() {
        gpsSource.altitudeFlow()
            .onEach { reading ->
                val altitudeFloat = reading.altitudeMeters?.toFloat()?.takeIf { it.isFinite() }
                _uiState.value = if (altitudeFloat != null) {
                    // 收到有效 GPS 高程：更新全部字段，GPS 优先覆盖气压计
                    val delta = previousAltitudeMeters?.let { altitudeFloat - it }
                    previousAltitudeMeters = altitudeFloat
                    _uiState.value.copy(
                        currentAltitudeMeters = altitudeFloat,
                        accuracyMeters = reading.accuracyMeters,
                        verticalAccuracyMeters = reading.verticalAccuracyMeters,
                        isVerticalAccuracyAvailable = reading.isVerticalAccuracyAvailable,
                        isAcquiring = false,
                        altitudeDeltaMeters = delta,
                        latitude = reading.latitude,
                        longitude = reading.longitude,
                        altitudeSource = AltitudeSource.GPS
                    )
                } else {
                    // 只有经纬度（无可信高程）：更新坐标，保持其他状态
                    _uiState.value.copy(
                        accuracyMeters = reading.accuracyMeters,
                        latitude = reading.latitude,
                        longitude = reading.longitude
                    )
                }
                maybeAutoSave(_uiState.value)
                fetchLocationDataThrottled()
            }
            .catch { _uiState.value = _uiState.value.copy(isAcquiring = false) }
            .launchIn(componentScope)
    }

    /**
     * 气压计兜底：设备有气压传感器时，在 GPS 高程不可用时提供海拔数据。
     * 一旦 GPS 给出有效高程（altitudeSource == GPS），气压计读数自动让位。
     */
    private fun startBarometerFallback() {
        if (!barometerSource.isAvailable) return
        barometerSource.altitudeFlow()
            .onEach { baroMeters ->
                if (!baroMeters.isFinite()) return@onEach
                // 仅当当前没有 GPS 高程时才使用气压计值
                if (_uiState.value.altitudeSource != AltitudeSource.GPS) {
                    val delta = previousAltitudeMeters?.let { baroMeters - it }
                    previousAltitudeMeters = baroMeters
                    _uiState.value = _uiState.value.copy(
                        currentAltitudeMeters = baroMeters,
                        verticalAccuracyMeters = 0f,
                        isVerticalAccuracyAvailable = false,
                        isAcquiring = false,
                        altitudeDeltaMeters = delta,
                        altitudeSource = AltitudeSource.BAROMETER
                    )
                    maybeAutoSave(_uiState.value)
                }
            }
            .catch { }
            .launchIn(componentScope)
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit
        ): AltitudeComponent
    }
}

private fun CityInfo.toSnapshot() = CitySnapshot(
    name = name,
    adm2 = adm2,
    adm1 = adm1,
    country = country,
    tz = tz,
    utcOffset = utcOffset
)

private fun WeatherInfo.toSnapshot(air: AirQuality?) = WeatherSnapshot(
    forecast = buildString {
        if (text.isNotBlank()) append(text)
        if (temp.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(temp).append("°C")
        }
        if (windDir.isNotBlank() || windScale.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(windDir)
            if (windScale.isNotBlank()) {
                if (windDir.isNotBlank()) append(" · ")
                append(AppContext.getString(CoreR.string.altitude_wind_scale, windScale))
            }
        }
    },
    text = text,
    temp = temp,
    feelsLike = feelsLike,
    windDir = windDir,
    windScale = windScale,
    windSpeed = windSpeed,
    humidity = humidity,
    pressure = pressure,
    obsTime = obsTime,
    updateTime = updateTime,
    dew = dew,
    cloud = cloud,
    vis = vis,
    precip = precip,
    icon = icon,
    uvIndex = uvIndex,
    aqi = air?.aqi.orEmpty(),
    aqiCategory = air?.category.orEmpty(),
)

private fun haversineDistanceMeters(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double,
): Double {
    val earthRadiusMeters = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat / 2.0).let { it * it } +
        kotlin.math.cos(Math.toRadians(lat1)) *
        kotlin.math.cos(Math.toRadians(lat2)) *
        kotlin.math.sin(dLon / 2.0).let { it * it }
    val c = 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt((1.0 - a).coerceAtLeast(0.0)))
    return earthRadiusMeters * c
}

