package com.faceentry.zenny

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform