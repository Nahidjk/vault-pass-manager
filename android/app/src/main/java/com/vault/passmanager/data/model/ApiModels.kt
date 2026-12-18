package com.vault.passmanager.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SaltResponse(
    @SerialName("kdf_salt") val kdfSalt: String,
)

@Serializable
data class RegisterRequest(
    val email: String,
    @SerialName("kdf_salt") val kdfSalt: String,
    @SerialName("auth_key") val authKey: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    @SerialName("auth_key") val authKey: String,
    val client: String = "app",
    val device: String = "Android",
)

@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String,
    val scope: String,
    @SerialName("expires_in") val expiresIn: Int,
)

@Serializable
data class ChangePasswordRequest(
    @SerialName("new_kdf_salt") val newKdfSalt: String,
    @SerialName("new_auth_key") val newAuthKey: String,
)

@Serializable
data class EntryCreateRequest(
    val id: String,
    val type: String,
    val ciphertext: String,
    val nonce: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class EntryUpdateRequest(
    val type: String,
    val ciphertext: String,
    val nonce: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class EntryDto(
    val id: String,
    val type: String,
    val ciphertext: String,
    val nonce: String,
    @SerialName("updated_at") val updatedAt: String,
    val deleted: Boolean,
    @SerialName("deleted_at") val deletedAt: String? = null,
)

@Serializable
data class ActivityDto(
    val id: String,
    val client: String,
    val device: String,
    val ip: String,
    val time: String,
)
