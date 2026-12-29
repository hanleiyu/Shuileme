package com.shuileme.app.lan

data class DiscoveredPeer(
    val deviceId: String,
    val nickname: String,
    val ip: String,
    val tcpPort: Int = 47822,
    val lastSeenMs: Long = System.currentTimeMillis(),
)
