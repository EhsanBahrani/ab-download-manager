package com.abdownloadmanager.desktop.pages.home

import com.abdownloadmanager.shared.pages.home.*
import ir.amirab.downloader.history.LanPairingCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.net.InetAddress
import java.util.UUID
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo

class DesktopLanDiscovery : LanDiscovery {

    private val serviceType =
        LAN_DISCOVERY_TYPE + "local."

    override suspend fun advertise(
        address: InetAddress,
        port: Int,
    ): Closeable = withContext(Dispatchers.IO) {
        val dns = JmDNS.create(address)

        try {
            val info = ServiceInfo.create(
                serviceType,
                "ABDM-" + UUID.randomUUID().toString().take(8),
                port,
                0,
                0,
                mapOf("version" to LAN_DISCOVERY_VERSION),
            )

            dns.registerService(info)

            Closeable {
                try {
                    dns.unregisterService(info)
                } finally {
                    dns.close()
                }
            }
        } catch (e: Exception) {
            dns.close()
            throw e
        }
    }

    override suspend fun discover():
        List<LanDiscoveredPeer> =
        withContext(Dispatchers.IO) {
            val peers = mutableListOf<LanDiscoveredPeer>()

            for (address in LanPairingCode.localAddresses().take(4)) {
                JmDNS.create(address).use { dns ->
                    for (info in dns.list(serviceType, 2500L)) {
                        if (
                            info.getPropertyString("version") !=
                            LAN_DISCOVERY_VERSION
                        ) continue

                        for (ip in info.inet4Addresses) {
                            if (!ip.isSiteLocalAddress) continue
                            if (info.port !in 1..65535) continue

                            peers.add(
                                LanDiscoveredPeer(
                                    info.name,
                                    ip,
                                    info.port,
                                )
                            )
                        }
                    }
                }
            }

            peers.distinctBy {
                it.address.hostAddress to it.port
            }.take(50)
        }
}
