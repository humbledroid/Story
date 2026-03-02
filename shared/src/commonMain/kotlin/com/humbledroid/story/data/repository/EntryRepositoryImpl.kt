package com.humbledroid.story.data.repository

import com.humbledroid.story.crypto.CryptoOperations
import com.humbledroid.story.data.remote.StoryApiService
import com.humbledroid.story.data.remote.dto.AppendEntryRequest
import com.humbledroid.story.database.StoryDatabase
import com.humbledroid.story.domain.model.Board
import com.humbledroid.story.domain.model.DailyLog
import com.humbledroid.story.domain.model.Entry
import com.humbledroid.story.domain.repository.BoardRepository
import com.humbledroid.story.domain.repository.EntryRepository
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class EntryRepositoryImpl(
    private val db: StoryDatabase,
    private val api: StoryApiService,
    private val crypto: CryptoOperations,
    private val boardRepository: BoardRepository
) : EntryRepository {

    private val queries get() = db.storyQueries

    override suspend fun appendEntry(boardId: String, plaintext: String): Result<Entry> {
        return runCatching {
            val identity = boardRepository.getIdentity()
                ?: error("No identity found. Create or join a board first.")
            val board = boardRepository.getBoard(boardId)
                ?: error("Board not found: $boardId")
            val signingPrivateKey = boardRepository.getSigningPrivateKey()
                ?: error("No signing private key found.")
            val exchangePrivateKey = boardRepository.getExchangePrivateKey()
                ?: error("No exchange private key found.")

            val now = Clock.System.now()
            val today = now.toLocalDateTime(TimeZone.UTC).date

            // Check if today is locked
            val isLocked = isDateLocked(boardId, today)
            if (isLocked) error("Today's board is locked and cannot accept new entries.")

            // Derive shared symmetric key for encryption
            val peerExchangePublicKey = getPeerExchangePublicKey(board, identity.signingPublicKey)
                ?: error("Peer has not joined yet.")
            val symmetricKey = crypto.deriveSharedSymmetricKey(exchangePrivateKey, peerExchangePublicKey)

            // Encrypt content
            val encryptedContent = crypto.encrypt(symmetricKey, plaintext)

            // Build entry ID
            val entryId = generateEntryId()
            val createdAtStr = now.toString()

            // Build canonical signature payload
            val signaturePayload = buildSignaturePayload(entryId, boardId, encryptedContent, createdAtStr)
            val signature = crypto.sign(signingPrivateKey, signaturePayload)

            val entry = Entry(
                id = entryId,
                boardId = boardId,
                authorPublicKey = identity.signingPublicKey,
                encryptedContent = encryptedContent,
                createdAt = now,
                signature = signature,
                localDate = today,
                isPending = true
            )

            // Save locally first (offline-first)
            queries.insertEntry(
                id = entry.id,
                boardId = entry.boardId,
                authorPublicKey = entry.authorPublicKey,
                encryptedContent = entry.encryptedContent,
                createdAt = createdAtStr,
                signature = entry.signature,
                localDate = today.toString(),
                isPending = 1L
            )

            // Attempt immediate sync
            trySyncEntry(entry, createdAtStr)

            entry.copy(isPending = false)
        }
    }

    private suspend fun trySyncEntry(entry: Entry, createdAtStr: String) {
        val request = AppendEntryRequest(
            id = entry.id,
            boardId = entry.boardId,
            authorPublicKey = entry.authorPublicKey,
            encryptedContent = entry.encryptedContent,
            createdAt = createdAtStr,
            signature = entry.signature
        )
        api.appendEntry(request).fold(
            onSuccess = { queries.markEntryAsSynced(entry.id) },
            onFailure = { /* stays in pending queue; SyncEngine handles it */ }
        )
    }

    override fun observeDailyLog(boardId: String, date: LocalDate): Flow<DailyLog> =
        queries.getEntriesByDate(boardId, date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows ->
                val isLocked = isDateLocked(boardId, date)
                val entries = rows.map { row ->
                    Entry(
                        id = row.id,
                        boardId = row.boardId,
                        authorPublicKey = row.authorPublicKey,
                        encryptedContent = row.encryptedContent,
                        createdAt = Instant.parse(row.createdAt),
                        signature = row.signature,
                        localDate = LocalDate.parse(row.localDate),
                        isPending = row.isPending == 1L
                    )
                }
                DailyLog(boardId = boardId, date = date, entries = entries, locked = isLocked)
            }

    override suspend fun syncEntries(boardId: String, date: LocalDate): Result<Unit> = runCatching {
        val remoteEntries = api.getEntries(boardId, date.toString()).getOrThrow()
        for (remoteEntry in remoteEntries) {
            val existing = queries.getEntryById(remoteEntry.id).executeAsOneOrNull()
            if (existing == null) {
                queries.insertEntry(
                    id = remoteEntry.id,
                    boardId = remoteEntry.boardId,
                    authorPublicKey = remoteEntry.authorPublicKey,
                    encryptedContent = remoteEntry.encryptedContent,
                    createdAt = remoteEntry.createdAt,
                    signature = remoteEntry.signature,
                    localDate = date.toString(),
                    isPending = 0L
                )
            }
        }
    }

    override suspend fun processPendingQueue(): Result<Unit> = runCatching {
        val pending = queries.getPendingEntries().executeAsList()
        for (row in pending) {
            val request = AppendEntryRequest(
                id = row.id,
                boardId = row.boardId,
                authorPublicKey = row.authorPublicKey,
                encryptedContent = row.encryptedContent,
                createdAt = row.createdAt,
                signature = row.signature
            )
            api.appendEntry(request).fold(
                onSuccess = { queries.markEntryAsSynced(row.id) },
                onFailure = { queries.markEntrySyncFailed(row.id) }
            )
        }
    }

    override suspend fun isDateLocked(boardId: String, date: LocalDate): Boolean {
        return queries.getDailyLock(boardId, date.toString()).executeAsOneOrNull() == 1L
    }

    suspend fun decryptEntry(entry: Entry): String? {
        return runCatching {
            val identity = boardRepository.getIdentity() ?: return null
            val board = boardRepository.getBoard(entry.boardId) ?: return null
            val exchangePrivateKey = boardRepository.getExchangePrivateKey() ?: return null
            val peerExchangePublicKey = getPeerExchangePublicKey(board, identity.signingPublicKey)
                ?: return null
            val symmetricKey = crypto.deriveSharedSymmetricKey(exchangePrivateKey, peerExchangePublicKey)
            crypto.decrypt(symmetricKey, entry.encryptedContent)
        }.getOrNull()
    }

    private fun getPeerExchangePublicKey(board: Board, mySigningPublicKey: String): String? {
        return if (board.participant1PublicKey == mySigningPublicKey) {
            board.participant2ExchangePublicKey
        } else {
            board.participant1ExchangePublicKey
        }
    }

    private fun buildSignaturePayload(
        id: String,
        boardId: String,
        encryptedContent: String,
        createdAt: String
    ): ByteArray = "$id|$boardId|$encryptedContent|$createdAt".encodeToByteArray()

    private fun generateEntryId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..32).map { chars.random() }.joinToString("")
    }
}
