package com.pkwalker.shared.transfer

import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon

data class TransferPullResult(
    val sourceLabel: String,
    val pokemon: List<WalkerPokemon>,
    val notes: String = ""
)

data class TransferPushResult(
    val success: Boolean,
    val destinationLabel: String,
    val backupLocation: String? = null,
    val message: String
)

interface TransferBackend {
    val id: String
    val displayName: String

    suspend fun pullPokemon(): TransferPullResult

    suspend fun pushPokemon(
        pokemon: List<WalkerPokemon>,
        items: List<WalkerItem> = emptyList()
    ): TransferPushResult
}
