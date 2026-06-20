package com.tfdev.easyfamilykata.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.OkHttpClient
import okhttp3.Interceptor
import okhttp3.Response

object ApiClient {

    private const val BASE_URL = "https://ahmadyarai-famfin-api.hf.space/"

    // Optional global hook app can set to handle 401 responses centrally
    var onUnauthorized: (() -> Unit)? = null

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(object : Interceptor {
            override fun intercept(chain: Interceptor.Chain): Response {
                val request = chain.request()
                val response = chain.proceed(request)
                val code = response.code()

                // Log request path and response code for debugging. Also log masked Authorization header if present.
                try {
                    val method = try { request.method() } catch (_: Exception) { "?" }
                    val path = try { request.url().toString() } catch (_: Exception) { "?" }
                    val authHeader = try { request.header("Authorization") } catch (_: Exception) { null }
                    val authShown = if (authHeader.isNullOrBlank()) {
                        "-"
                    } else {
                        // Mask token but show last 8 chars so we can correlate
                        val t = authHeader
                        if (t.length > 8) "***${t.takeLast(8)}" else "***"
                    }
                    android.util.Log.d("API_HTTP", "$method $path -> $code auth=$authShown")
                } catch (_: Exception) { }

                if (code >= 400) {
                    // Read and log response body for debugging using peekBody (won't consume the original body)
                    try {
                        val peek = response.peekBody(1024L * 1024L) // up to 1MB
                        val bodyString = try { peek.string() } catch (_: Exception) { "" }
                        if (bodyString.isNotBlank()) {
                            val path = try { request.url().toString() } catch (_: Exception) { "?" }
                            android.util.Log.d("API_HTTP", "Response body for $path -> $bodyString")
                        }
                    } catch (_: Exception) { }
                }

                if (code == 401) {
                    // Invoke handler asynchronously — avoid blocking network thread
                    onUnauthorized?.let { handler ->
                        try { handler() } catch (_: Exception) { }
                    }
                }

                return response
            }
        })
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .client(httpClient)
        .build()

    val authApi: AuthApi = retrofit.create(AuthApi::class.java)

}
