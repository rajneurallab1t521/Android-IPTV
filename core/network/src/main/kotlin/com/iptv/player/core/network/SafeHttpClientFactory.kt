package com.iptv.player.core.network

import com.iptv.player.core.common.UrlValidator
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Enforces safe redirect handling:
 * - Only allows http/https redirect targets.
 * - Caps redirects at [maxRedirects].
 * - Strips Authorization and Cookie headers when redirecting to a different host.
 */
class SafeRedirectInterceptor(
    private val maxRedirects: Int = 5,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var response = chain.proceed(request)
        var redirectCount = 0

        while (response.code in REDIRECT_CODES) {
            val location = response.header("Location") ?: return response
            val resolvedUrl = request.url.resolve(location)
                ?: throw IOException("Invalid redirect target")

            if (!UrlValidator.isSafeNetworkUrl(resolvedUrl.toString())) {
                response.close()
                throw IOException("Blocked redirect to unsupported URL scheme")
            }

            redirectCount++
            if (redirectCount > maxRedirects) {
                response.close()
                throw IOException("Too many redirects ($maxRedirects)")
            }

            val crossOrigin = !resolvedUrl.host.equals(request.url.host, ignoreCase = true) ||
                resolvedUrl.port != request.url.port
            response.close()

            val nextBuilder = request.newBuilder().url(resolvedUrl)
            if (crossOrigin) {
                nextBuilder.removeHeader("Authorization")
                nextBuilder.removeHeader("Cookie")
            }
            if (response.code == 303 || (response.code in 301..302 && request.method == "POST")) {
                nextBuilder.method("GET", null)
            }
            request = nextBuilder.build()
            response = chain.proceed(request)
        }
        return response
    }

    companion object {
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}

object SafeHttpClientFactory {
    fun create(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor(SafeRedirectInterceptor())
        .build()
}
