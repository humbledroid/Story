package com.humbledroid.story.data.remote

import com.humbledroid.story.data.remote.dto.AppendEntryRequest
import com.humbledroid.story.data.remote.dto.BoardResponse
import com.humbledroid.story.data.remote.dto.CreateBoardRequest
import com.humbledroid.story.data.remote.dto.EntryResponse
import com.humbledroid.story.data.remote.dto.JoinBoardRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

class StoryApiService(
    private val client: HttpClient,
    private val baseUrl: String
) {

    suspend fun createBoard(request: CreateBoardRequest): Result<BoardResponse> = runCatching {
        val response: HttpResponse = client.post("$baseUrl/board/create") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (!response.status.isSuccess()) {
            error("Create board failed: ${response.status}")
        }
        response.body<BoardResponse>()
    }

    suspend fun joinBoard(request: JoinBoardRequest): Result<BoardResponse> = runCatching {
        val response: HttpResponse = client.post("$baseUrl/board/join") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (!response.status.isSuccess()) {
            error("Join board failed: ${response.status}")
        }
        response.body<BoardResponse>()
    }

    suspend fun appendEntry(request: AppendEntryRequest): Result<EntryResponse> = runCatching {
        val response: HttpResponse = client.post("$baseUrl/entry/append") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (!response.status.isSuccess()) {
            error("Append entry failed: ${response.status}")
        }
        response.body<EntryResponse>()
    }

    suspend fun getEntries(boardId: String, date: String): Result<List<EntryResponse>> = runCatching {
        val response: HttpResponse = client.get("$baseUrl/board/$boardId/entries?date=$date")
        if (!response.status.isSuccess()) {
            error("Get entries failed: ${response.status}")
        }
        response.body<List<EntryResponse>>()
    }

    suspend fun getBoard(boardId: String): Result<BoardResponse> = runCatching {
        val response: HttpResponse = client.get("$baseUrl/board/$boardId")
        if (!response.status.isSuccess()) {
            error("Get board failed: ${response.status}")
        }
        response.body<BoardResponse>()
    }
}
