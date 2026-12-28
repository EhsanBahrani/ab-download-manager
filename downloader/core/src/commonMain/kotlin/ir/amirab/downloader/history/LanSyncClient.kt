package ir.amirab.downloader.history

import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LanSyncClient {

    suspend fun exchange(
        address: InetAddress,
        port: Int,
        pairingKey: ByteArray,
        localBundle: SyncBundle,
    ): SyncBundle = withContext(Dispatchers.IO) {

        require(port in 1..65535)
        require(pairingKey.size == 32)

        require(
            address.isSiteLocalAddress ||
                address.isLinkLocalAddress ||
                address.isLoopbackAddress
        ) {
            "Only local network addresses are allowed"
        }

        val key = pairingKey.copyOf()

        val timer =
            Executors.newSingleThreadScheduledExecutor { action ->
                Thread(action, "ABDM-Sync-Client-Timeout").apply {
                    isDaemon = true
                }
            }

        try {
            Socket().use { socket ->
                timer.schedule(
                    { runCatching { socket.close() } },
                    120,
                    TimeUnit.SECONDS,
                )

                socket.connect(
                    InetSocketAddress(address, port),
                    LanSyncProtocol.TIMEOUT_MS,
                )

                socket.soTimeout =
                    LanSyncProtocol.TIMEOUT_MS

                val input = DataInputStream(
                    socket.getInputStream().buffered()
                )

                val output = DataOutputStream(
                    socket.getOutputStream().buffered()
                )

                require(
                    input.readInt() ==
                        LanSyncProtocol.VERSION
                )

                val serverChallenge =
                    LanSyncProtocol.readChallenge(input)

                val clientChallenge =
                    LanSyncProtocol.challenge()

                val outgoingKey =
                    LanSyncProtocol.sessionKey(
                        key,
                        serverChallenge,
                        clientChallenge,
                        "client-to-server",
                    )

                val incomingKey =
                    LanSyncProtocol.sessionKey(
                        key,
                        serverChallenge,
                        clientChallenge,
                        "server-to-client",
                    )

                try {
                    output.writeInt(
                        LanSyncProtocol.VERSION
                    )

                    output.write(clientChallenge)
                    output.flush()

                    LanPeerAuthentication.receive(
                        input,
                        incomingKey,
                        "server",
                    )

                    LanPeerAuthentication.send(
                        output,
                        outgoingKey,
                        "client",
                    )

                    LanSyncProtocol.writePacket(
                        output,
                        SyncCrypto.encryptBundle(
                            localBundle,
                            outgoingKey,
                        ),
                    )

                    SyncCrypto.decryptBundle(
                        LanSyncProtocol.readPacket(input),
                        incomingKey,
                    )
                } finally {
                    outgoingKey.fill(0)
                    incomingKey.fill(0)
                }
            }
        } finally {
            timer.shutdownNow()
            key.fill(0)
        }
    }
}