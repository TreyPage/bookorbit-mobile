package com.treypage.tomeward.provider.tomeward

/** Authenticated JSON transport supplied by the TomeWard compatibility repository. */
internal interface TomeWardAuthenticatedJsonRequestExecutor {
    suspend fun executeAuthenticatedJsonRequest(path: String, method: String, jsonBody: String?): String
}
