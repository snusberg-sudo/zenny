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

// - ???? ----------------------------------------------------------------------------------------