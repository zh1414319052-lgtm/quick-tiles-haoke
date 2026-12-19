package com.flxholle.quicktiles.updates

import com.flxholle.quicktiles.updates.HaokeUpdateModels.HaokeUpdateError
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object HaokeUpdateTransport {
    const val DEFAULT_TIMEOUT_MS = 12_000

    data class Response(
        val statusCode: Int,
        val body: String,
    )

    fun interface Fetcher {
        fun fetch(url: String, timeoutMs: Int): Response
    }

    val defaultFetcher = Fetcher { urlStr, timeoutMs ->
        val parsed = URL(urlStr)
        if (parsed.protocol != "https") {
            throw HaokeUpdateError("INSECURE_URL")
        }
        val conn = (parsed.openConnection() as? HttpURLConnection)
            ?: throw HaokeUpdateError("NETWORK_ERROR")
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.useCaches = false
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Cache-Control", "no-cache")

            val code = conn.responseCode
            if (code in 300..399) {
                throw HaokeUpdateError("REDIRECT_REJECTED")
            }
            if (code == 404) {
                return@Fetcher Response(404, "")
            }
            if (code != HttpURLConnection.HTTP_OK) {
                throw HaokeUpdateError("HTTP_$code")
            }

            val contentLen = conn.contentLength
            if (contentLen > HaokeUpdateValidator.MAX_ENVELOPE_BYTES) {
                throw HaokeUpdateError("INVALID_ENVELOPE")
            }
            val bodyBytes = conn.inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read < 0) break
                    total += read
                    if (total > HaokeUpdateValidator.MAX_ENVELOPE_BYTES) {
                        throw HaokeUpdateError("INVALID_ENVELOPE")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            Response(code, String(bodyBytes, HaokeUpdateValidator.UTF8))
        } catch (e: HaokeUpdateError) {
            throw e
        } catch (_: IOException) {
            throw HaokeUpdateError("NETWORK_ERROR")
        } finally {
            conn.disconnect()
        }
    }
}
