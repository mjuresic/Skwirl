package com.mobile.skwirl.core.data.search

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

internal interface OpenMeteoGeocodingApi {
    /** A `null` [language] is left out, so the provider uses its default (English). */
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int,
        @Query("language") language: String?,
        @Query("format") format: String = "json",
    ): Response<ResponseBody>
}

// The fields of one `results` entry that Skwirl reads; the provider omits empty ones.
@Serializable
internal data class GeocodingResultDto(
    val name: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String? = null,
    @SerialName("country_code") val countryCode: String? = null,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
    /** GeoNames feature code, such as `PPL` (populated place) or `MT` (mountain). */
    @SerialName("feature_code") val featureCode: String? = null,
    val population: Long? = null,
)
