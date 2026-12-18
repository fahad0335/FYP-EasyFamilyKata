package com.tfdev.easyfamilykata.network

// Release builds contain only the production service.
internal object DemoMode {
    const val available = false
    val api: AuthApi? = null
    fun start(role: String): UserDto = error("Demo unavailable in release builds")
    fun stop() = Unit
}
