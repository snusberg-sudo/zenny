package com.faceentry.zenny.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// -- Auth ----------------------------------------------------------------------------------------

@Serializable
data class SignInRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    @SerialName("base_currency") val baseCurrency: String
)

@Serializable
data class SignInResponseDto(
    val user: UserDto,
    val token: String
)

// - Categories -----------------------------------------------------------------------------------

@Serializable
data class CategoryDto(
    val id: String,
    val name: String,
    val color: String,
    val icon: String? = null,
    @SerialName("is_default") val isDefault: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0
)

/** The backend wraps every payload as `{ "data": ... }`. */
@Serializable
data class DataEnvelope<T>(
    val data: T
)

@Serializable
data class CreateCategoryDto(
    val name: String,
    val color: String? = null,
    val icon: String? = null,
    @SerialName("sort_order") val sortOrder: Int? = null
)

@Serializable
data class UpdateCategoryDto(
    val name: String? = null,
    val color: String? = null,
    val icon: String? = null
)
