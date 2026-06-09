package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class XtreamCategory(
    @Json(name = "category_id") val categoryId: String,
    @Json(name = "category_name") val categoryName: String
)

@JsonClass(generateAdapter = true)
data class XtreamStream(
    @Json(name = "num") val num: Int? = 0,
    @Json(name = "name") val name: String,
    @Json(name = "stream_id") val streamId: String?,
    @Json(name = "stream_icon") val streamIcon: String? = null,
    @Json(name = "category_id") val categoryId: String? = null,
    @Json(name = "container_extension") val containerExtension: String? = "ts"
)

@JsonClass(generateAdapter = true)
data class XtreamSeries(
    @Json(name = "num") val num: Int? = 0,
    @Json(name = "name") val name: String,
    @Json(name = "series_id") val seriesId: String?,
    @Json(name = "cover") val cover: String? = null,
    @Json(name = "category_id") val categoryId: String? = null
)

@JsonClass(generateAdapter = true)
data class XtreamServerInfo(
    @Json(name = "url") val url: String?,
    @Json(name = "port") val port: String?,
    @Json(name = "server_protocol") val protocol: String?
)

@JsonClass(generateAdapter = true)
data class XtreamUserInfo(
    @Json(name = "username") val username: String?,
    @Json(name = "status") val status: String?,
    @Json(name = "exp_date") val expDate: String?,
    @Json(name = "max_connections") val maxConnections: String?
)

@JsonClass(generateAdapter = true)
data class XtreamAuthResponse(
    @Json(name = "user_info") val userInfo: XtreamUserInfo? = null,
    @Json(name = "server_info") val serverInfo: XtreamServerInfo? = null
)
