package com.faceentry.zenny.data.remote

interface TokenStore {
    suspend fun accessToken(): String?
    suspend fun save(access: String)
    suspend fun clear()
}

class InMemoryTokenStore: TokenStore {
    private var access: String? = null

    override suspend fun accessToken(): String? = access

    override suspend fun save(access: String) {
        this.access = access
    }

    override suspend fun clear() {
        access = null
    }
}