package ir.amirab.downloader.history

import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object LanSyncProtocol {

    const val VERSION = 1
    const val CHALLENGE_BYTES = 32
    const val TIMEOUT_MS = 15_000

    private val random = SecureRandom()

    fun challenge(): ByteArray =
        ByteArray(CHALLENGE_BYTES).also {
            random.nextBytes(it)
        }

    fun sessionKey(
        pairingKey: ByteArray,
        serverChallenge: ByteArray,
        clientChallenge: ByteArray,
        direction: String,
    ): ByteArray {
        require(pairingKey.size == 32)
        require(serverChallenge.size == CHALLENGE_BYTES)
        require(clientChallenge.size == CHALLENGE_BYTES)

        require(
            direction == "client-to-server" ||
                direction == "server-to-client"
        )

        val mac = Mac.getInstance("HmacSHA256")

        mac.init(
            SecretKeySpec(pairingKey, "HmacSHA256")
        )

        mac.update("ABDM-LAN-v1".encodeToByteArray())
        mac.update(serverChallenge)
        mac.update(clientChallenge)
        mac.update(direction.encodeToByteArray())

        return mac.doFinal()
    }

    fun readChallenge(
        input: DataInputStream
    ): ByteArray =
        ByteArray(CHALLENGE_BYTES).also {
            input.readFully(it)
        }

    fun writePacket(
        output: DataOutputStream,
        packet: ByteArray,
    ) {
        require(
            packet.size in
                33..SyncCrypto.MAX_ENCRYPTED_BYTES
        )

        output.writeInt(packet.size)
        output.write(packet)
        output.flush()
    }

    fun readPacket(
        input: DataInputStream
    ): ByteArray {
        val size = input.readInt()

        require(
            size in 33..SyncCrypto.MAX_ENCRYPTED_BYTES
        ) {
            "Invalid LAN packet length"
        }

        return ByteArray(size).also {
            input.readFully(it)
        }
    }
}