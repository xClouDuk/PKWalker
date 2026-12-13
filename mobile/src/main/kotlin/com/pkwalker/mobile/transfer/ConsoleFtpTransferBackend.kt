package com.pkwalker.mobile.transfer

import android.content.Context
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.transfer.PkFileParser
import com.pkwalker.shared.transfer.PksmBankParser
import com.pkwalker.shared.transfer.SaveFileInspector
import com.pkwalker.shared.transfer.TransferBackend
import com.pkwalker.shared.transfer.TransferPullResult
import com.pkwalker.shared.transfer.TransferPushResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@Serializable
enum class ConsolePreset(
    val label: String,
    val defaultPort: Int,
    val defaultRemoteDir: String,
    val helpNotes: String
) {
    NINTENDO_3DS(
        label = "Modded 3DS (Luma3DS + FTPD)",
        defaultPort = 5000,
        defaultRemoteDir = "/3ds/PKSM/banks",
        helpNotes = "Run FTPD on your 3DS. Supports PKSM .bnk (Gen 1-7) and Checkpoint/TWiLight .sav backups."
    ),
    NINTENDO_DSI(
        label = "Modded DSi (TWiLight Menu++ + FTPD)",
        defaultPort = 5000,
        defaultRemoteDir = "/roms/nds/saves",
        helpNotes = "Run FTPD on DSi to pull/push HGSS .sav files on SD card."
    ),
    NINTENDO_SWITCH(
        label = "Modded Switch (Atmosphere + FTPD)",
        defaultPort = 5000,
        defaultRemoteDir = "/JKSV",
        helpNotes = "Run FTPD on Atmosphere to pull/push JKSV save folders, or use sys-botbase on port 6000."
    )
}

@Serializable
data class ConsoleConnectionProfile(
    val preset: ConsolePreset = ConsolePreset.NINTENDO_3DS,
    val host: String = "192.168.1.100",
    val port: Int = 5000,
    val username: String = "anonymous",
    val password: String = "",
    val remoteDirectory: String = "/3ds/PKSM/banks"
)

data class RemoteEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

/**
 * Wi-Fi FTP client for modded Nintendo 3DS, DSi, and Switch consoles running FTPD.
 * Always creates a timestamped local `.bak` backup before pushing changes back.
 */
class ConsoleFtpTransferBackend(
    private val context: Context,
    private val profile: ConsoleConnectionProfile
) : TransferBackend {

    override val id: String = "ftp_${profile.preset.name.lowercase()}"
    override val displayName: String = profile.preset.label

    suspend fun testConnection(): Result<List<RemoteEntryInfo>> = listRemoteDirectory(profile.remoteDirectory)

    suspend fun listRemoteDirectory(remoteDir: String = profile.remoteDirectory): Result<List<RemoteEntryInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withConnectedFtp { ftp ->
                    val target = remoteDir.ifBlank { "/" }
                    if (!ftp.changeWorkingDirectory(target)) {
                        // Fall back to root if preset directory does not exist yet on this SD card.
                        ftp.changeWorkingDirectory("/")
                    }
                    ftp.listFiles().map { file ->
                        RemoteEntryInfo(
                            name = file.name,
                            isDirectory = file.isDirectory,
                            sizeBytes = file.size
                        )
                    }.sortedWith(compareByDescending<RemoteEntryInfo> { it.isDirectory }.thenBy { it.name })
                }
            }
        }

    suspend fun pullFileFromRemote(remoteDir: String, fileName: String): Result<TransferPullResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = withConnectedFtp { ftp ->
                    val fullPath = joinPath(remoteDir, fileName)
                    val out = ByteArrayOutputStream()
                    val ok = ftp.retrieveFile(fullPath, out)
                    if (!ok) error("FTP download failed for $fullPath (${ftp.replyString.trim()})")
                    out.toByteArray()
                }
                saveLocalBackup(fileName, bytes)
                decodeRemoteBytes(fileName, bytes)
            }
        }

    suspend fun pushBankToRemote(
        remoteDir: String,
        fileName: String,
        pokemon: List<WalkerPokemon>
    ): TransferPushResult = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
            val bankBytes = PksmBankParser.createBank(pokemon, boxes = 1)
            val backupFile = File(backupDir, SaveFileInspector.buildBackupFileName(fileName))
            backupFile.writeBytes(bankBytes)

            withConnectedFtp { ftp ->
                val fullPath = joinPath(remoteDir, fileName)
                val ok = ByteArrayInputStream(bankBytes).use { input ->
                    ftp.storeFile(fullPath, input)
                }
                if (!ok) error("FTP upload failed (${ftp.replyString.trim()})")
            }

            TransferPushResult(
                success = true,
                destinationLabel = "${profile.host}:${profile.port}/$fileName",
                backupLocation = backupFile.absolutePath,
                message = "Uploaded ${pokemon.size} companions to $fileName (local backup saved)."
            )
        }.getOrElse { err ->
            TransferPushResult(
                success = false,
                destinationLabel = "${profile.host}:${profile.port}",
                message = "FTP upload error: ${err.message}"
            )
        }
    }

    override suspend fun pullPokemon(): TransferPullResult {
        val entries = listRemoteDirectory(profile.remoteDirectory).getOrThrow()
        val candidate = entries.firstOrNull {
            !it.isDirectory && (it.name.endsWith(".bnk", true) || it.name.matches(Regex(".*\\.p[kba][4-9]$", RegexOption.IGNORE_CASE)))
        } ?: error("No .bnk or .pk* file found in ${profile.remoteDirectory}")
        return pullFileFromRemote(profile.remoteDirectory, candidate.name).getOrThrow()
    }

    override suspend fun pushPokemon(
        pokemon: List<WalkerPokemon>,
        items: List<WalkerItem>
    ): TransferPushResult {
        val targetName = "pkwalker_return.bnk"
        return pushBankToRemote(profile.remoteDirectory, targetName, pokemon)
    }

    private fun decodeRemoteBytes(fileName: String, bytes: ByteArray): TransferPullResult {
        val kind = SaveFileInspector.classify(fileName, bytes)
        return when {
            PksmBankParser.isPksmBank(bytes) -> {
                val parsed = PksmBankParser.parse(bytes, sourceLabel = "${profile.preset.label}: $fileName")
                TransferPullResult(
                    sourceLabel = fileName,
                    pokemon = parsed.pokemon,
                    notes = "Loaded ${parsed.pokemon.size} companions from PKSM bank (${parsed.boxes} boxes)."
                )
            }
            fileName.matches(Regex(".*\\.p[kba][4-9]$", RegexOption.IGNORE_CASE)) -> {
                val mon = PkFileParser.parse(bytes, fileName, sourceLabel = "${profile.preset.label}: $fileName")
                TransferPullResult(
                    sourceLabel = fileName,
                    pokemon = listOf(mon),
                    notes = "Loaded ${mon.speciesName} (${mon.originFormat})."
                )
            }
            else -> TransferPullResult(
                sourceLabel = fileName,
                pokemon = emptyList(),
                notes = "Pulled ${kind.label} (${bytes.size} bytes) and archived backup locally. Open in PKForge to extract individual .pk* files."
            )
        }
    }

    private fun saveLocalBackup(fileName: String, bytes: ByteArray): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val backup = File(dir, SaveFileInspector.buildBackupFileName(fileName))
        backup.writeBytes(bytes)
        return backup
    }

    private fun <T> withConnectedFtp(block: (FTPClient) -> T): T {
        val ftp = FTPClient().apply {
            connectTimeout = 5_000
            defaultTimeout = 10_000
        }
        try {
            ftp.connect(profile.host.trim(), profile.port)
            val user = profile.username.ifBlank { "anonymous" }
            if (!ftp.login(user, profile.password)) {
                error("FTP login rejected (${ftp.replyString.trim()})")
            }
            ftp.enterLocalPassiveMode()
            ftp.setFileType(FTP.BINARY_FILE_TYPE)
            return block(ftp)
        } finally {
            runCatching {
                if (ftp.isConnected) {
                    ftp.logout()
                    ftp.disconnect()
                }
            }
        }
    }

    private fun joinPath(dir: String, file: String): String {
        val cleanDir = dir.trimEnd('/')
        return if (cleanDir.isEmpty()) "/$file" else "$cleanDir/$file"
    }
}
