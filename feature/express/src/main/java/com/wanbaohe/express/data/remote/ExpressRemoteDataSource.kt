package com.wanbaohe.express.data.remote

import com.wanbaohe.express.model.ExpressConfig
import com.wanbaohe.express.model.ExpressErrorCode
import com.wanbaohe.network.HttpErrorBodyParser
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RemoteCallResult<out T> {
    data class Ok<T>(val value: T) : RemoteCallResult<T>
    data class Err(val code: ExpressErrorCode, val httpCode: Int = 0) : RemoteCallResult<Nothing>
}

@Singleton
class ExpressRemoteDataSource @Inject constructor(
    private val api: ExpressApiService,
) {

    suspend fun fetchConfig(): RemoteCallResult<ExpressConfig> = safeCall {
        val response = api.getConfig()
        if (response.isSuccessful) {
            val data = response.body()?.data ?: return@safeCall RemoteCallResult.Err(ExpressErrorCode.SERVICE_UNAVAILABLE, 200)
            RemoteCallResult.Ok(ExpressConfig(enabled = data.enabled, queryPointsCost = data.queryPointsCost))
        } else {
            response.toErrorResult()
        }
    }

    suspend fun autoDetect(num: String): RemoteCallResult<Pair<List<ExpressCandidateRemote>, Boolean>> = safeCall {
        val response = api.autoDetect(ExpressAutoRequest(num))
        if (response.isSuccessful) {
            val dto = response.body()?.data
            val list = dto?.candidates.orEmpty()
                .filter { it.com.isNotBlank() }
                .map { ExpressCandidateRemote(com = it.com.lowercase(), name = it.name.ifBlank { null }) }
            RemoteCallResult.Ok(list to (dto?.recognitionAvailable ?: true))
        } else {
            response.toErrorResult()
        }
    }

    suspend fun query(body: ExpressQueryRequest): RemoteCallResult<ExpressQueryDto> = safeCall {
        val response = api.query(body)
        val dto = response.body()?.data
        if (response.isSuccessful && dto != null) {
            RemoteCallResult.Ok(dto)
        } else if (response.isSuccessful) {
            RemoteCallResult.Err(ExpressErrorCode.UPSTREAM_ERROR, 200)
        } else {
            response.toErrorResult()
        }
    }

    private inline fun <T> safeCall(block: () -> RemoteCallResult<T>): RemoteCallResult<T> = try {
        block()
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SocketTimeoutException) {
        RemoteCallResult.Err(ExpressErrorCode.UPSTREAM_TIMEOUT)
    } catch (_: IOException) {
        RemoteCallResult.Err(ExpressErrorCode.NETWORK)
    } catch (_: Exception) {
        RemoteCallResult.Err(ExpressErrorCode.UNKNOWN)
    }

    private fun Response<*>.toErrorResult(): RemoteCallResult.Err {
        val parsed = runCatching { HttpErrorBodyParser.parse(this) }.getOrNull()
        val code = parsed?.code.orEmpty()
        val mapped = when {
            code.equals("EXPRESS_PHONE_REQUIRED", ignoreCase = true) -> ExpressErrorCode.PHONE_REQUIRED
            parsed?.isContactVerificationRequired == true ||
                code.equals("CONTACT_VERIFICATION_REQUIRED", ignoreCase = true) -> ExpressErrorCode.CONTACT_VERIFICATION
            parsed?.isPointsInsufficient == true ||
                code.equals("POINTS_INSUFFICIENT", ignoreCase = true) -> ExpressErrorCode.INSUFFICIENT_POINTS
            code.equals("FEATURE_DISABLED", ignoreCase = true) -> ExpressErrorCode.FEATURE_DISABLED
            code.equals("NOT_FOUND", ignoreCase = true) && code() == 404 -> ExpressErrorCode.NO_RESULT
            code.equals("RATE_LIMITED", ignoreCase = true) || code() == 429 -> ExpressErrorCode.RATE_LIMITED
            code.equals("INVALID_PARAM", ignoreCase = true) -> ExpressErrorCode.UNSUPPORTED_COM
            code.equals("INVALID_REQUEST_BODY", ignoreCase = true) || code() == 400 -> ExpressErrorCode.INVALID_PARAMS
            code.equals("UPSTREAM_TIMEOUT", ignoreCase = true) || code() == 504 -> ExpressErrorCode.UPSTREAM_TIMEOUT
            code.equals("UPSTREAM_NOT_CONFIGURED", ignoreCase = true) -> ExpressErrorCode.SERVICE_UNAVAILABLE
            code() == 401 || code.startsWith("AUTH_") -> ExpressErrorCode.LOGIN_REQUIRED
            code() >= 500 -> ExpressErrorCode.SERVICE_UNAVAILABLE
            else -> ExpressErrorCode.UPSTREAM_ERROR
        }
        return RemoteCallResult.Err(mapped, code())
    }
}

data class ExpressCandidateRemote(
    val com: String,
    val name: String?,
)
