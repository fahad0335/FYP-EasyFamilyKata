package com.tfdev.easyfamilykata.ui.screens

import android.content.Context
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.DemoMode
import com.tfdev.easyfamilykata.network.UserDto

object UserSession {
    private const val PREFS = "easyfamily_local"
    var role: String = ""
        private set
    var userId: String? = null
        private set
    var fullName: String? = null
        private set
    var email: String? = null
        private set
    var familyCode: String? = null
        private set
    var token: String? = null
        private set

    fun start(user: UserDto?, accessToken: String?): Boolean {
        val normalizedRole = user?.role?.lowercase()
        if (user == null || user.id <= 0 || accessToken.isNullOrBlank() ||
            (normalizedRole != "head" && normalizedRole != "member")) return false
        role = normalizedRole
        userId = user.id.toString()
        fullName = user.full_name
        email = user.email
        familyCode = user.family_code
        token = accessToken
        return true
    }

    fun persist(context: Context) {
        if (DemoMode.api != null || token.isNullOrBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("session", token).apply()
    }

    suspend fun restore(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString("session", null) ?: return
        val response = ApiClient.authApi.getCurrentUser("Bearer $saved")
        if (response.isSuccessful) start(response.body()?.user, saved)
        else if (response.code() == 401) prefs.edit().clear().apply()
    }

    fun signOut(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        if (DemoMode.api == null) token?.let(ApiClient::invalidate)
        DemoMode.stop()
        clear()
    }

    fun clear() {
        role = ""
        userId = null
        fullName = null
        email = null
        familyCode = null
        token = null
    }
}
