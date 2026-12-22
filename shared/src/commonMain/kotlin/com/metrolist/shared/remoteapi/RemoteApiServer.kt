/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.remoteapi

expect val remoteApiSupported: Boolean

expect class RemoteApiServer() {
    fun start(
        port: Int,
        allowNetwork: Boolean,
        onFailure: (Throwable) -> Unit,
        handler: suspend (ApiRequest) -> ApiResponse,
    ): Int

    fun stop()
}

expect fun remoteApiNetworkAddresses(): List<String>
