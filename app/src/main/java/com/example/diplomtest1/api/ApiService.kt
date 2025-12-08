package com.example.diplomtest1.api

import com.example.diplomtest1.model.User
import retrofit2.Response
import retrofit2.http.*

data class LoginRequest(val login: String, val password: String)
data class LoginResponse(val user: User, val token: String)

interface ApiService {
    @POST("/api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>
}