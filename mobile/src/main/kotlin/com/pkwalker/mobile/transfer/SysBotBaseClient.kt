package com.pkwalker.mobile.transfer

import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.transfer.PkFileParser
import com.pkwalker.shared.transfer.TransferBackend
import com.pkwalker.shared.transfer.TransferPullResult
import com.pkwalker.shared.transfer.TransferPushResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Lightweight TCP socket bridge for modded Nintendo Switch consoles running `sys-botbase`
 * (default port 6000). Enables live RAM peek/poke of Box 1 Slot 1 without rebooting to JKSV.
 */
class SysBotBaseClient(
    private val host: String,
    private val port: Int = 6000,
    private val boxSlotOffsetHex: Long = 0x45075880L // Configurable per Switch title/update
) : TransferBackend {

    override val id: String = "switch_sys_botbase"
    override val displayName: String = "Modded Switch (sys-botbase)"

    suspend fun ping(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host.trim(), port), 3_000)
                val writer = OutputStreamWriter(socket.getOutputStream())
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                writer.write("getVersion\r\n")
                writer.flush()
                val version = reader.readLine()?.trim().orEmpty()
                "Connected to sys-botbase ($version)"
            }
        }
    }

    override suspend fun pullPokemon(): TransferPullResult = withContext(Dispatchers.IO) {
        val hexBytes = Socket().use { socket ->
            socket.connect(InetSocketAddress(host.trim(), port), 4_000)
            val writer = OutputStreamWriter(socket.getOutputStream())
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            writer.write("peek 0x${boxSlotOffsetHex.toString(16)} 344\r\n")
            writer.flush()
            reader.readLine()?.trim().orEmpty()
        }
        val raw = hexToBytes(hexBytes)
        val parsed = PkFileParser.parse(raw, "switch_live.pk9", sourceLabel = "Switch sys-botbase")
        TransferPullResult(
            sourceLabel = "$host:$port (sys-botbase)",
            pokemon = listOf(parsed),
            notes = "Peeked ${parsed.speciesName} from live Switch RAM."
        )
    }

    override suspend fun pushPokemon(
        pokemon: List<WalkerPokemon>,
        items: List<WalkerItem>
    ): TransferPushResult = withContext(Dispatchers.IO) {
        val first = pokemon.firstOrNull()
            ?: return@withContext TransferPushResult(false, "$host:$port", message = "No Pokemon selected.")
        val raw = PkFileParser.export(first)
            ?: return@withContext TransferPushResult(false, "$host:$port", message = "Pokemon has no raw .pk* payload to poke.")

        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host.trim(), port), 4_000)
                val writer = OutputStreamWriter(socket.getOutputStream())
                val hex = raw.joinToString("") { "%02X".format(it) }
                writer.write("poke 0x${boxSlotOffsetHex.toString(16)} 0x$hex\r\n")
                writer.flush()
            }
            TransferPushResult(
                success = true,
                destinationLabel = "$host:$port (sys-botbase)",
                message = "Poked ${first.nickname} back to Switch slot."
            )
        }.getOrElse { err ->
            TransferPushResult(false, "$host:$port", message = "sys-botbase error: ${err.message}")
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.removePrefix("0x").replace(" ", "")
        require(clean.length >= 96 && clean.length % 2 == 0) { "Invalid hex payload from sys-botbase" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
