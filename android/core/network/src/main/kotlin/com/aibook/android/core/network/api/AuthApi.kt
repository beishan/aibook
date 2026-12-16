package com.aibook.android.core.network.api

import kotlinx.serialization.SerializationException
import com.aibook.android.core.network.api.dto.AuthResponse
import com.aibook.android.core.network.api.dto.LoginRequest
import com.aibook.android.core.network.api.dto.RegisterRequest
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("api/auth/login")
    fun loginCall(@Body request: LoginRequest): Call<AuthResponse>

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse
}


class InvalidLoginResponseException(cause: Throwable? = null) : Exception(cause)

suspend fun AuthApi.loginWithValidatedResponse(request: LoginRequest): AuthResponse {
    val response = try {
        login(request)
    } catch (error: SerializationException) {
        throw InvalidLoginResponseException(error)
    }
    if (response.token.isBlank()) throw InvalidLoginResponseException()
    return response
}
