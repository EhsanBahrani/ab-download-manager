package com.abdownloadmanager.shared.pages.home

import java.io.Closeable
import java.net.InetAddress
import java.net.Inet4Address

const val LAN_DISCOVERY_TYPE = "_abdm-sync._tcp."
const val LAN_DISCOVERY_VERSION = "2"

data class LanDiscoveredPeer(
    val name: String,
    val address: InetAddress,
    val port: Int,
) {
    init {
        require(address is Inet4Address)
        require(address.isSiteLocalAddress)
        require(port in 1..65535)
    }
}

interface LanDiscovery {
    suspend fun advertise(
        address: InetAddress,
        port: Int,
    ): Closeable

    suspend fun discover(): List<LanDiscoveredPeer>
}
