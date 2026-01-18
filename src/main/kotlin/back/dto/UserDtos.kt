package back.dto

import kotlinx.serialization.Serializable

@Serializable
data class LoginResponse(val token: String)

@Serializable
data class UserCredentials(
    val username: String,
    val password: String
)