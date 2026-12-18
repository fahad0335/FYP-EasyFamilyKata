package com.tfdev.easyfamilykata.network

import android.content.Context
import com.tfdev.easyfamilykata.storage.PhoneStore

/** All requests stay inside this process. The demo uses its own in-memory data. */
object ApiClient {
    private lateinit var phone: PhoneStore
    val authApi: AuthApi get() = DemoMode.api ?: phone
    @Volatile var onUnauthorized: ((String) -> Unit)? = null

    fun initialize(context: Context) {
        if (!::phone.isInitialized) {
            phone = PhoneStore(context.applicationContext) { header -> onUnauthorized?.invoke(header) }
        }
    }

    fun invalidate(token: String) = phone.signOut(token)
}

class StoreResult<T> private constructor(
    private val value: T?,
    private val statusCode: Int,
    private val description: String
) {
    val isSuccessful get() = statusCode in 200..299
    fun code() = statusCode
    fun message() = description
    fun body() = value

    companion object {
        fun <T> success(value: T) = StoreResult(value, 200, "")
        fun <T> failure(code: Int, message: String) = StoreResult<T>(null, code, message)
    }
}

fun serviceError(code: Int, fallback: String): String = when (code) {
    401 -> "Please log in again."
    503 -> "Unable to access the local database. Check your phone's storage."
    else -> fallback
}
