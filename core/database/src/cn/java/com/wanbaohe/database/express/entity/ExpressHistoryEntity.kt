package com.wanbaohe.database.express.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "express_history",
    indices = [
        Index(value = ["is_pinned", "last_success_at"]),
        Index(value = ["last_success_at"]),
    ],
)
data class ExpressHistoryEntity(
    @PrimaryKey val id: String,
    val com: String,
    val num: String,
    @ColumnInfo(name = "phone_last4") val phoneLast4: String? = null,
    val alias: String? = null,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    val state: String = "0",
    @ColumnInfo(name = "status_code") val statusCode: String? = null,
    @ColumnInfo(name = "is_check") val isCheck: Boolean = false,
    @ColumnInfo(name = "latest_context") val latestContext: String = "",
    @ColumnInfo(name = "latest_time") val latestTime: String = "",
    @ColumnInfo(name = "from_name") val fromName: String? = null,
    @ColumnInfo(name = "cur_name") val curName: String? = null,
    @ColumnInfo(name = "to_name") val toName: String? = null,
    val location: String = "",
    @ColumnInfo(name = "eta_text") val etaText: String? = null,
    @ColumnInfo(name = "courier_name") val courierName: String? = null,
    @ColumnInfo(name = "courier_phone") val courierPhone: String? = null,
    @ColumnInfo(name = "is_loop") val isLoop: Boolean = false,
    @ColumnInfo(name = "traces_json") val tracesJson: String = "[]",
    @ColumnInfo(name = "predicted_json") val predictedJson: String = "[]",
    @ColumnInfo(name = "last_queried_at") val lastQueriedAt: Long,
    @ColumnInfo(name = "last_success_at") val lastSuccessAt: Long,
    @ColumnInfo(name = "last_error_code") val lastErrorCode: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

data class ExpressHistorySummary(
    val id: String,
    val com: String,
    val num: String,
    @ColumnInfo(name = "phone_last4") val phoneLast4: String? = null,
    val alias: String? = null,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    val state: String = "0",
    @ColumnInfo(name = "status_code") val statusCode: String? = null,
    @ColumnInfo(name = "is_check") val isCheck: Boolean = false,
    @ColumnInfo(name = "latest_context") val latestContext: String = "",
    @ColumnInfo(name = "latest_time") val latestTime: String = "",
    @ColumnInfo(name = "cur_name") val curName: String? = null,
    @ColumnInfo(name = "last_success_at") val lastSuccessAt: Long,
    @ColumnInfo(name = "last_error_code") val lastErrorCode: String? = null,
)
