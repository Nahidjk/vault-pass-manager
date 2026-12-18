package com.vault.passmanager.data.remote

import com.vault.passmanager.data.model.ActivityDto
import com.vault.passmanager.data.model.ChangePasswordRequest
import com.vault.passmanager.data.model.EntryCreateRequest
import com.vault.passmanager.data.model.EntryDto
import com.vault.passmanager.data.model.EntryUpdateRequest
import com.vault.passmanager.data.model.LoginRequest
import com.vault.passmanager.data.model.RegisterRequest
import com.vault.passmanager.data.model.SaltResponse
import com.vault.passmanager.data.model.TokenResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface VaultApi {
    @GET("auth/salt")
    suspend fun getSalt(@Query("email") email: String): SaltResponse

    @POST("register")
    suspend fun register(@Body request: RegisterRequest): TokenResponse

    @POST("login")
    suspend fun login(@Body request: LoginRequest): TokenResponse

    @POST("auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<Unit>

    @GET("entries")
    suspend fun getEntries(@Query("since") since: String? = null): List<EntryDto>

    @POST("entries")
    suspend fun createEntry(@Body request: EntryCreateRequest): EntryDto

    @PUT("entries/{id}")
    suspend fun updateEntry(@Path("id") id: String, @Body request: EntryUpdateRequest): EntryDto

    @DELETE("entries/{id}")
    suspend fun deleteEntry(@Path("id") id: String): EntryDto

    @POST("entries/{id}/restore")
    suspend fun restoreEntry(@Path("id") id: String): EntryDto

    @GET("activity")
    suspend fun getActivity(): List<ActivityDto>
}
