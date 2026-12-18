package com.dancijiyi.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** 联网失败的类型，便于 UI 给出不同提示。 */
sealed class NetworkError(message: String) : IOException(message) {
    /** 无网络 / DNS 失败。 */
    data object Offline : NetworkError("网络不可用，请检查网络连接")

    /** 连接或读取超时。 */
    data object Timeout : NetworkError("网络超时，请稍后重试")

    /** 服务器返回非 2xx。 */
    data class Http(val code: Int) : NetworkError("服务器返回错误（HTTP $code）")

    /** 其它异常，保留原始信息便于排查。 */
    data class Other(val detail: String) : NetworkError(detail)
}

/**
 * 极简 HTTP 客户端。
 *
 * 项目只做轻量的 JSON / 文本下载，没有必要引入 Retrofit + OkHttp 的完整依赖，
 * 用 `HttpURLConnection` 即可覆盖 GET、超时、gzip 与错误码处理，也更方便在没有
 * 网络依赖缓存的环境里构建。
 */
object HttpFetcher {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_BYTES = 8 * 1024 * 1024

    suspend fun fetchText(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching { request(url, headers) }
            .recoverCatching { throwable -> throw mapError(throwable) }
    }

    private fun mapError(throwable: Throwable): Throwable = when (throwable) {
        is NetworkError -> throwable
        is UnknownHostException -> NetworkError.Offline
        is SocketTimeoutException -> NetworkError.Timeout
        is SSLException -> NetworkError.Other("安全连接失败，请检查网络环境")
        is IOException -> NetworkError.Other(throwable.message ?: "网络请求失败")
        else -> throwable
    }

    private fun request(url: String, headers: Map<String, String>): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("Accept-Encoding", "gzip")
            setRequestProperty("User-Agent", "dancijiyi-app/1.0")
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw NetworkError.Http(code)
            }
            val stream = connection.inputStream
            val raw = if (connection.contentEncoding.equals("gzip", ignoreCase = true)) {
                java.util.zip.GZIPInputStream(stream)
            } else {
                stream
            }
            val bytes = raw.use { it.readBytes() }
            if (bytes.size > MAX_BYTES) {
                throw NetworkError.Other("返回内容过大，已取消下载")
            }
            return bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }
}