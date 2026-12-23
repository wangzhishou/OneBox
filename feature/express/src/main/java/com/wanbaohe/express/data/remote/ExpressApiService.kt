package com.wanbaohe.express.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

@Serializable
data class ExpressConfigEnvelope(val data: ExpressConfigDto = ExpressConfigDto())

@Serializable
data class ExpressConfigDto(val enabled: Boolean = true, val queryPointsCost: Int = 50)

@Serializable
data class ExpressAutoRequest(val num: String)

@Serializable
data class ExpressAutoEnvelope(val data: ExpressAutoDto = ExpressAutoDto())

@Serializable
data class ExpressAutoDto(
    val candidates: List<ExpressCandidateDto> = emptyList(),
    val recognitionAvailable: Boolean = true,
)

@Serializable
data class ExpressCandidateDto(val com: String = "", val name: String = "")

@Serializable
data class ExpressQueryRequest(
    val com: String,
    val num: String,
    val phone: String? = null,
    val to: String? = null,
    val withEta: Boolean = false,
    val lang: String = "zh",
)

@Serializable
data class ExpressQueryEnvelope(val data: ExpressQueryDto? = null)

@Serializable
data class ExpressPlaceDto(
    val number: String = "",
    val name: String = "",
)

@Serializable
data class ExpressRouteDto(
    val from: ExpressPlaceDto? = null,
    val cur: ExpressPlaceDto? = null,
    val to: ExpressPlaceDto? = null,
)

@Serializable
data class ExpressCourierDto(
    val pickupManName: String = "",
    val pickupManPhone: String = "",
    val deliveryManName: String = "",
    val deliveryManPhone: String = "",
)

@Serializable
data class ExpressTraceDto(
    val time: String = "",
    val ftime: String = "",
    val context: String = "",
    val status: String = "",
    val statusCode: String = "",
    val areaName: String = "",
    val location: String = "",
)

@Serializable
data class ExpressPredictedDto(
    val arriveTime: String = "",
    val leaveTime: String = "",
    val province: String = "",
    val city: String = "",
    val district: String = "",
    val name: String = "",
    val state: String = "",
    val type: String = "",
)

@Serializable
data class ExpressQueryDto(
    val com: String = "",
    val nu: String = "",
    val state: String = "0",
    val isCheck: Boolean = false,
    val location: String = "",
    val isLoop: Boolean = false,
    val routeInfo: ExpressRouteDto? = null,
    val courierInfo: ExpressCourierDto? = null,
    val arrivalTime: String = "",
    val totalTime: String = "",
    val remainTime: String = "",
    val probability: String = "",
    val traces: List<ExpressTraceDto> = emptyList(),
    val predictedRoute: List<ExpressPredictedDto> = emptyList(),
    val fetchedAt: Long = 0L,
    val fromCache: Boolean = false,
    val pointsCharged: Int = 0,
    val pointsBalance: Int? = null,
)

interface ExpressApiService {

    @GET("api/express/config")
    suspend fun getConfig(): Response<ExpressConfigEnvelope>

    @POST("api/express/auto")
    suspend fun autoDetect(@Body body: ExpressAutoRequest): Response<ExpressAutoEnvelope>

    @POST("api/express/query")
    suspend fun query(@Body body: ExpressQueryRequest): Response<ExpressQueryEnvelope>
}
