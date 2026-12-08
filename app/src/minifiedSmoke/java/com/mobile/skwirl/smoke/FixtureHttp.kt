package com.mobile.skwirl.smoke

import android.content.res.AssetManager
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.time.Duration
import java.time.Instant

/** An OkHttp client that answers every request with [body] and never touches the network. */
internal fun fixtureClient(body: String): OkHttpClient =
    OkHttpClient
        .Builder()
        .addInterceptor { chain ->
            Response
                .Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(HTTP_OK)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

internal fun AssetManager.readText(name: String): String = open(name).bufferedReader().use { it.readText() }

/**
 * The recorded forecast moved forward by whole days, so that its hours cover [now]. Without this the cache would drop
 * every hour as past coverage. Only the Unix timestamps change.
 */
internal fun String.shiftedTo(now: Instant): String {
    val recordedAt =
        requireNotNull(CURRENT_TIME.find(this)) { "fixture has no current time" }.groupValues[1].toLong()
    val day = Duration.ofDays(1).seconds
    val shift = Math.floorDiv(now.epochSecond - recordedAt, day) * day
    return UNIX_TIME.replace(this) { (it.value.toLong() + shift).toString() }
}

private const val HTTP_OK = 200
private val CURRENT_TIME = Regex(""""current":\{"time":(\d+)""")
private val UNIX_TIME = Regex("""(?<![\d.])1\d{9}(?![\d.])""")
