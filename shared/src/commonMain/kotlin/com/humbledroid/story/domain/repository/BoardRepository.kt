package com.humbledroid.story.domain.repository

import com.humbledroid.story.domain.model.Board
import com.humbledroid.story.domain.model.Identity
import kotlinx.coroutines.flow.Flow

interface BoardRepository {
    suspend fun createBoard(board: Board): Result<Board>
    suspend fun joinBoard(boardId: String, qrData: String): Result<Board>
    suspend fun syncBoard(boardId: String): Result<Board>
    fun observeBoard(boardId: String): Flow<Board?>
    suspend fun getBoard(boardId: String): Board?
    suspend fun saveIdentity(identity: Identity, signingPrivateKeyBase64: String, exchangePrivateKeyBase64: String)
    suspend fun getIdentity(): Identity?
    suspend fun getSigningPrivateKey(): String?
    suspend fun getExchangePrivateKey(): String?
}
