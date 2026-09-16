package com.faceentry.zenny.data.remote.dto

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
    val email: String
)

@Serializable
data class SignInResponseDto(
    val user: UserDto
)

// - ???? ----------------------------------------------------------------------------------------