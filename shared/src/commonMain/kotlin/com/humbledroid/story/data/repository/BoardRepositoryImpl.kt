package com.humbledroid.story.data.repository

import com.humbledroid.story.crypto.CryptoOperations
import com.humbledroid.story.crypto.SecureKeyStorage
import com.humbledroid.story.data.remote.StoryApiService
import com.humbledroid.story.data.remote.dto.CreateBoardRequest
import com.humbledroid.story.data.remote.dto.JoinBoardRequest
import com.humbledroid.story.database.StoryDatabase
import com.humbledroid.story.domain.model.Board
import com.humbledroid.story.domain.model.Identity
import com.humbledroid.story.domain.model.PairingQrData
import com.humbledroid.story.domain.repository.BoardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BoardRepositoryImpl(
    private val db: StoryDatabase,
    private val api: StoryApiService,
    private val crypto: CryptoOperations,
    private val secureStorage: SecureKeyStorage
) : BoardRepository {

    private val queries get() = db.storyQueries

    override suspend fun createBoard(board: Board): Result<Board> {
        return api.createBoard(
            CreateBoardRequest(
                boardId = board.id,
                participant1SigningPublicKey = board.participant1PublicKey,
                participant1ExchangePublicKey = board.participant1ExchangePublicKey
            )
        ).map { response ->
            val localBoard = board.copy(
                createdAt = Instant.parse(response.createdAt)
            )
            queries.insertBoard(
                id = localBoard.id,
                participant1PublicKey = localBoard.participant1PublicKey,
                participant1ExchangePublicKey = localBoard.participant1ExchangePublicKey,
                participant2PublicKey = null,
                participant2ExchangePublicKey = null,
                createdAt = localBoard.createdAt.toString(),
                isSynced = 1L
            )
            localBoard
        }
    }

    override suspend fun joinBoard(boardId: String, qrJsonString: String): Result<Board> {
        return runCatching {
            println("REPO joinBoard: step 1 — parsing QR JSON (len=${qrJsonString.length})")
            val qrData = Json.decodeFromString<PairingQrData>(qrJsonString)
            println("REPO joinBoard: step 2 — parsed OK, boardId=${qrData.boardId}")

            // Generate this user's keys
            println("REPO joinBoard: step 3 — generating keys")
            val myKeys = crypto.generateAllKeys()
            val privateSigningKey = myKeys.signingKeyPair.privateKeyBase64
            val privateExchangeKey = myKeys.exchangeKeyPair.privateKeyBase64
            println("REPO joinBoard: step 4 — keys generated")

            // Sign the boardId to prove ownership of the private key
            println("REPO joinBoard: step 5 — signing boardId")
            val signature = crypto.sign(privateSigningKey, qrData.boardId.encodeToByteArray())
            println("REPO joinBoard: step 6 — signed, making HTTP call")

            val response = api.joinBoard(
                JoinBoardRequest(
                    boardId = qrData.boardId,
                    participant2SigningPublicKey = myKeys.signingKeyPair.publicKeyBase64,
                    participant2ExchangePublicKey = myKeys.exchangeKeyPair.publicKeyBase64,
                    signature = signature
                )
            ).getOrThrow()

            // Persist the board locally
            queries.insertBoard(
                id = response.id,
                participant1PublicKey = response.participant1SigningPublicKey,
                participant1ExchangePublicKey = response.participant1ExchangePublicKey,
                participant2PublicKey = response.participant2SigningPublicKey,
                participant2ExchangePublicKey = response.participant2ExchangePublicKey,
                createdAt = response.createdAt,
                isSynced = 1L
            )

            // Save identity
            val identity = Identity(
                boardId = qrData.boardId,
                signingPublicKey = myKeys.signingKeyPair.publicKeyBase64,
                exchangePublicKey = myKeys.exchangeKeyPair.publicKeyBase64,
                deviceId = generateDeviceId()
            )
            saveIdentity(identity, privateSigningKey, privateExchangeKey)

            Board(
                id = response.id,
                participant1PublicKey = response.participant1SigningPublicKey,
                participant1ExchangePublicKey = response.participant1ExchangePublicKey,
                participant2PublicKey = response.participant2SigningPublicKey,
                participant2ExchangePublicKey = response.participant2ExchangePublicKey,
                createdAt = Instant.parse(response.createdAt)
            )
        }
    }

    override suspend fun syncBoard(boardId: String): Result<Board> = runCatching {
        println("REPO syncBoard: fetching board $boardId from server")
        val response = api.getBoard(boardId).getOrThrow()
        println("REPO syncBoard: p2SigningKey=${response.participant2SigningPublicKey?.take(10)}")
        if (response.participant2SigningPublicKey != null && response.participant2ExchangePublicKey != null) {
            queries.updateBoardParticipant2(
                participant2PublicKey = response.participant2SigningPublicKey,
                participant2ExchangePublicKey = response.participant2ExchangePublicKey,
                id = boardId
            )
            println("REPO syncBoard: participant2 keys saved locally")
        }
        Board(
            id = response.id,
            participant1PublicKey = response.participant1SigningPublicKey,
            participant1ExchangePublicKey = response.participant1ExchangePublicKey,
            participant2PublicKey = response.participant2SigningPublicKey,
            participant2ExchangePublicKey = response.participant2ExchangePublicKey,
            createdAt = Instant.parse(response.createdAt)
        )
    }

    override fun observeBoard(boardId: String): Flow<Board?> = flow {
        emit(getBoard(boardId))
    }

    override suspend fun getBoard(boardId: String): Board? {
        return queries.getBoardById(boardId).executeAsOneOrNull()?.let { row ->
            Board(
                id = row.id,
                participant1PublicKey = row.participant1PublicKey,
                participant1ExchangePublicKey = row.participant1ExchangePublicKey,
                participant2PublicKey = row.participant2PublicKey,
                participant2ExchangePublicKey = row.participant2ExchangePublicKey,
                createdAt = Instant.parse(row.createdAt)
            )
        }
    }

    override suspend fun saveIdentity(
        identity: Identity,
        signingPrivateKeyBase64: String,
        exchangePrivateKeyBase64: String
    ) {
        queries.upsertIdentity(
            boardId = identity.boardId,
            signingPublicKey = identity.signingPublicKey,
            exchangePublicKey = identity.exchangePublicKey,
            deviceId = identity.deviceId
        )
        secureStorage.storeSigningPrivateKey(signingPrivateKeyBase64)
        secureStorage.storeExchangePrivateKey(exchangePrivateKeyBase64)
    }

    override suspend fun getIdentity(): Identity? {
        return queries.getIdentity().executeAsOneOrNull()?.let { row ->
            Identity(
                boardId = row.boardId,
                signingPublicKey = row.signingPublicKey,
                exchangePublicKey = row.exchangePublicKey,
                deviceId = row.deviceId
            )
        }
    }

    override suspend fun getSigningPrivateKey(): String? = secureStorage.getSigningPrivateKey()

    override suspend fun getExchangePrivateKey(): String? = secureStorage.getExchangePrivateKey()

    private fun generateDeviceId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..32).map { chars.random() }.joinToString("")
    }
}
