package com.example.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT

/**
 * Retrofit contract matching the shared Pourly PostgreSQL REST API (/api endpoints) in PRD §7.2.
 * Used when a user configures a live HTTPS backend URL.
 */
interface PourlyApiService {
    @POST("api/auth/signup")
    suspend fun signup(@Body body: Map<String, Any?>): Map<String, Any?>

    @POST("api/auth/login")
    suspend fun login(@Body body: Map<String, Any?>): Map<String, Any?>

    @POST("api/auth/logout")
    suspend fun logout(): Map<String, Any?>

    @GET("api/auth/me")
    suspend fun me(): Map<String, Any?>

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body body: Map<String, String>): Map<String, Any?>

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body body: Map<String, String>): Map<String, Any?>

    @PATCH("api/profile")
    suspend fun updateProfile(@Body body: Map<String, String>): Map<String, Any?>

    @GET("api/progress")
    suspend fun getProgress(): Map<String, Any?>

    @PUT("api/progress")
    suspend fun saveProgress(@Body body: Map<String, Any?>): Map<String, Any?>
}
