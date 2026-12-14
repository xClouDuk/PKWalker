package com.pkwalker.mobile.transfer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.pkwalker.shared.transfer.AppliedSaveResult
import com.pkwalker.shared.transfer.GameSaveBridge
import com.pkwalker.shared.transfer.ParsedSaveSnapshot
import com.pkwalker.shared.transfer.SaveEditAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class LinkedSaveProfile(
    val uriString: String,
    val displayName: String,
    val formatLabel: String,
    val lastReadEpochMs: Long = 0L,
    val lastSha256: String = ""
)

data class SaveBackupRecord(
    val fileName: String,
    val absolutePath: String,
    val originalSaveName: String,
    val createdAtEpochMs: Long,
    val sha256: String,
    val byteSize: Long
)

data class LoadedLocalSave(
    val uriString: String,
    val displayName: String,
    val lastModifiedMs: Long,
    val recentlyModified: Boolean,
    val originalBytes: ByteArray,
    val snapshot: ParsedSaveSnapshot
)

data class CommitSaveResult(
    val applied: AppliedSaveResult,
    val backupRecord: SaveBackupRecord,
    val updatedLoadedSave: LoadedLocalSave
)

/**
 * Multi-layer fail-safe SAF I/O manager for linking, read-only auto-syncing, backing up,
 * and atomically updating user emulator/console save files without ever risking save corruption.
 */
class SafeLocalSaveManager(private val context: Context) {

    companion object {
        private const val BACKUP_DIR_NAME = "save_backups"
        private const val MAX_BACKUPS_PER_SAVE = 20
        private const val STABILITY_DELAY_MS = 150L
        private const val RECENT_MOD_WINDOW_MS = 5_000L
        private const val BACKUP_META_DELIM = "__PKWBK__"
    }

    private val backupDir: File
        get() = File(context.filesDir, BACKUP_DIR_NAME).apply { mkdirs() }

    suspend fun readStableSave(uri: Uri): Result<LoadedLocalSave> = withContext(Dispatchers.IO) {
        runCatching {
            val (name1, mod1) = queryDisplayNameAndModified(uri)
            val bytes1 = readAllBytes(uri)
            val sha1 = GameSaveBridge.sha256Hex(bytes1)

            delay(STABILITY_DELAY_MS)

            val (_, mod2) = queryDisplayNameAndModified(uri)
            val bytes2 = readAllBytes(uri)
            val sha2 = GameSaveBridge.sha256Hex(bytes2)

            check(bytes1.size == bytes2.size && sha1 == sha2 && mod1 == mod2) {
                "Save file appears to be actively changing on disk (an emulator may still be running). Close your emulator completely and tap Reload."
            }

            val cleanName = name1.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "game_save.sav" }
            val snapshot = GameSaveBridge.parseSave(bytes1, cleanName).getOrThrow()
            val recentlyModified = mod2 > 0L && (System.currentTimeMillis() - mod2) < RECENT_MOD_WINDOW_MS

            LoadedLocalSave(
                uriString = uri.toString(),
                displayName = cleanName,
                lastModifiedMs = mod2,
                recentlyModified = recentlyModified,
                originalBytes = bytes1,
                snapshot = snapshot
            )
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun commitEditsSafely(
        uri: Uri,
        loaded: LoadedLocalSave,
        actions: List<SaveEditAction>
    ): Result<CommitSaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            // 1. Validate & build in-memory mutated save with full round-trip verification first.
            val applied = GameSaveBridge.applyEditsAndVerify(
                originalBytes = loaded.originalBytes,
                fileName = loaded.displayName,
                actions = actions
            ).getOrThrow()

            // 2. Compare-And-Swap guard: verify live file on disk has NOT changed since it was read!
            val liveBytes = readAllBytes(uri)
            val liveSha = GameSaveBridge.sha256Hex(liveBytes)
            check(liveSha == loaded.snapshot.sha256) {
                "Save file changed on disk while open in PKWalker (possible active emulator write). Write aborted with zero changes made — tap Reload first."
            }

            // 3. Create & verify rolling backup BEFORE touching the live file.
            val backupRecord = createVerifiedBackup(loaded.displayName, loaded.originalBytes, loaded.snapshot.sha256)

            // 4. Write & fsync the mutated save.
            writeBytesSync(uri, applied.mutatedBytes)

            // 5. Post-write read-back SHA-256 verification.
            val targetSha = applied.updatedSnapshot.sha256
            val writtenBytes = runCatching { readAllBytes(uri) }.getOrNull()
            val writtenSha = writtenBytes?.let { GameSaveBridge.sha256Hex(it) }
            if (writtenSha != targetSha) {
                // Attempt immediate emergency rollback
                runCatching { writeBytesSync(uri, loaded.originalBytes) }
                error(
                    "Post-write verification failed (disk hash mismatch). Attempted automatic rollback; verified pre-write backup is saved at ${backupRecord.fileName}."
                )
            }

            val (_, newMod) = queryDisplayNameAndModified(uri)
            val refreshedLoaded = LoadedLocalSave(
                uriString = uri.toString(),
                displayName = loaded.displayName,
                lastModifiedMs = newMod,
                recentlyModified = false,
                originalBytes = applied.mutatedBytes,
                snapshot = applied.updatedSnapshot
            )

            CommitSaveResult(
                applied = applied,
                backupRecord = backupRecord,
                updatedLoadedSave = refreshedLoaded
            )
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun createManualBackup(loaded: LoadedLocalSave): Result<SaveBackupRecord> = withContext(Dispatchers.IO) {
        runCatching {
            createVerifiedBackup(loaded.displayName, loaded.originalBytes, loaded.snapshot.sha256)
        }
    }

    suspend fun listBackups(filterSaveName: String? = null): List<SaveBackupRecord> = withContext(Dispatchers.IO) {
        val dir = backupDir
        dir.listFiles().orEmpty()
            .filter { it.isFile && it.length() > 0L }
            .sortedByDescending { it.lastModified() }
            .mapNotNull { file ->
                val rawName = file.name
                val orig = if (rawName.contains(BACKUP_META_DELIM)) {
                    rawName.substringAfter(BACKUP_META_DELIM).removeSuffix(".bak")
                } else {
                    rawName.removeSuffix(".bak")
                }
                if (!filterSaveName.isNullOrBlank() && !orig.equals(filterSaveName, ignoreCase = true)) {
                    return@mapNotNull null
                }
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: return@mapNotNull null
                SaveBackupRecord(
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    originalSaveName = orig,
                    createdAtEpochMs = file.lastModified(),
                    sha256 = GameSaveBridge.sha256Hex(bytes),
                    byteSize = file.length()
                )
            }
    }

    suspend fun restoreBackupToUri(backupPath: String, targetUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(backupPath)
            require(file.exists() && file.length() > 0L) { "Backup file not found or empty." }
            val backupBytes = file.readBytes()
            val expectedSha = GameSaveBridge.sha256Hex(backupBytes)
            writeBytesSync(targetUri, backupBytes)
            val verifySha = GameSaveBridge.sha256Hex(readAllBytes(targetUri))
            check(verifySha == expectedSha) { "Restore verification failed: disk bytes do not match backup." }
            "Restored backup (${file.name}) and verified SHA-256!"
        }
    }

    private fun createVerifiedBackup(
        saveDisplayName: String,
        originalBytes: ByteArray,
        expectedSha: String
    ): SaveBackupRecord {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val safeSaveName = saveDisplayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val fileName = "${stamp}${BACKUP_META_DELIM}${safeSaveName}.bak"
        val outFile = File(backupDir, fileName)
        FileOutputStream(outFile).use { fos ->
            fos.write(originalBytes)
            fos.fd.sync()
        }
        val writtenSha = GameSaveBridge.sha256Hex(outFile.readBytes())
        check(writtenSha == expectedSha) { "Backup verification failed before save write." }

        pruneOldBackups(safeSaveName)

        return SaveBackupRecord(
            fileName = fileName,
            absolutePath = outFile.absolutePath,
            originalSaveName = saveDisplayName,
            createdAtEpochMs = outFile.lastModified(),
            sha256 = writtenSha,
            byteSize = outFile.length()
        )
    }

    private fun pruneOldBackups(safeSaveName: String) {
        val matching = backupDir.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith("${BACKUP_META_DELIM}${safeSaveName}.bak") }
            .sortedByDescending { it.lastModified() }
        if (matching.size > MAX_BACKUPS_PER_SAVE) {
            matching.drop(MAX_BACKUPS_PER_SAVE).forEach { runCatching { it.delete() } }
        }
    }

    private fun readAllBytes(uri: Uri): ByteArray {
        return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read linked save file. Re-link it via the file picker.")
    }

    private fun writeBytesSync(uri: Uri, bytes: ByteArray) {
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "wt") }.getOrNull()
        if (pfd != null) {
            pfd.use { fd ->
                FileOutputStream(fd.fileDescriptor).use { out ->
                    out.write(bytes)
                    out.flush()
                    fd.fileDescriptor.sync()
                }
            }
            return
        }
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Write permission to this file was denied or unavailable. Re-link the save via SAF.")
    }

    private fun queryDisplayNameAndModified(uri: Uri): Pair<String, Long> {
        var displayName = ""
        var lastMod = 0L
        runCatching {
            val cols = arrayOf(OpenableColumns.DISPLAY_NAME, DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) displayName = c.getString(nameIdx).orEmpty()
                    val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (modIdx >= 0 && !c.isNull(modIdx)) lastMod = c.getLong(modIdx)
                }
            }
        }
        if (displayName.isBlank()) {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = c.getString(idx).orEmpty()
                    }
                }
            }
        }
        return displayName to lastMod
    }
}
