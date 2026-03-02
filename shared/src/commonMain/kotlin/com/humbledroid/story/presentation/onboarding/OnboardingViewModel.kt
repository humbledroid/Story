package com.humbledroid.story.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.humbledroid.story.crypto.CryptoOperations
import com.humbledroid.story.domain.model.Board
import com.humbledroid.story.domain.model.Identity
import com.humbledroid.story.domain.model.PairingQrData
import com.humbledroid.story.domain.repository.BoardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.Landing,
    val qrContent: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val boardCreated: Boolean = false
)

sealed interface OnboardingStep {
    data object Landing : OnboardingStep
    data object CreatingBoard : OnboardingStep
    data object ShowQr : OnboardingStep
    data object WaitingForPair : OnboardingStep
    data object ScanQr : OnboardingStep
    data object Paired : OnboardingStep
}

class OnboardingViewModel(
    private val boardRepository: BoardRepository,
    private val crypto: CryptoOperations
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    fun createBoard() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching {
                // Generate keys for creator
                val myKeys = crypto.generateAllKeys()
                val boardId = generateBoardId()

                val board = Board(
                    id = boardId,
                    participant1PublicKey = myKeys.signingKeyPair.publicKeyBase64,
                    participant1ExchangePublicKey = myKeys.exchangeKeyPair.publicKeyBase64,
                    createdAt = Clock.System.now()
                )

                boardRepository.createBoard(board).getOrThrow()

                // Save identity with private keys
                val identity = Identity(
                    boardId = boardId,
                    signingPublicKey = myKeys.signingKeyPair.publicKeyBase64,
                    exchangePublicKey = myKeys.exchangeKeyPair.publicKeyBase64,
                    deviceId = generateDeviceId()
                )
                boardRepository.saveIdentity(
                    identity = identity,
                    signingPrivateKeyBase64 = myKeys.signingKeyPair.privateKeyBase64,
                    exchangePrivateKeyBase64 = myKeys.exchangeKeyPair.privateKeyBase64
                )

                // Build QR content
                val qrData = PairingQrData(
                    boardId = boardId,
                    creatorSigningPublicKey = myKeys.signingKeyPair.publicKeyBase64,
                    creatorExchangePublicKey = myKeys.exchangeKeyPair.publicKeyBase64
                )
                Json.encodeToString(qrData)
            }.fold(
                onSuccess = { qrContent ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            step = OnboardingStep.ShowQr,
                            qrContent = qrContent
                        )
                    }
                    pollForPair()
                },
                onFailure = { e ->
                    _state.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }

    fun startJoinFlow() {
        _state.update { it.copy(step = OnboardingStep.ScanQr) }
    }

    fun onQrScanned(qrContent: String) {
        viewModelScope.launch {
            println("OnboardingVM: onQrScanned called, content length=${qrContent.length}")
            _state.update { it.copy(isLoading = true, error = null) }
            boardRepository.joinBoard(boardId = "", qrData = qrContent)
                .fold(
                    onSuccess = { _ ->
                        println("OnboardingVM: joinBoard SUCCESS → Paired")
                        _state.update { it.copy(isLoading = false, step = OnboardingStep.Paired) }
                    },
                    onFailure = { e ->
                        println("OnboardingVM: joinBoard FAILED: ${e::class.simpleName}: ${e.message}")
                        _state.update {
                            it.copy(
                                isLoading = false,
                                step = OnboardingStep.ScanQr,
                                error = e.message ?: e::class.simpleName ?: "Unknown error"
                            )
                        }
                    }
                )
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun pollForPair() {
        viewModelScope.launch {
            val identity = boardRepository.getIdentity() ?: return@launch
            _state.update { it.copy(step = OnboardingStep.WaitingForPair) }
            // In production, use WebSocket or polling. For MVP: user presses "Continue" after pairing.
        }
    }

    fun confirmPaired() {
        _state.update { it.copy(step = OnboardingStep.Paired) }
    }

    private fun generateBoardId(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..32).map { chars.random() }.joinToString("")
    }

    private fun generateDeviceId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..16).map { chars.random() }.joinToString("")
    }
}
