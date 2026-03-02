package com.humbledroid.story.presentation.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import io.github.alexzhirkevich.qrose.rememberQrCodePainter

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onPaired: () -> Unit,
    qrScannerContent: @Composable (onResult: (String) -> Unit, scanKey: Int) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var scanKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.step) {
        if (state.step == OnboardingStep.Paired) onPaired()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
    AnimatedContent(
        targetState = state.step,
        transitionSpec = { fadeIn() togetherWith fadeOut() }
    ) { step ->
        when (step) {
            OnboardingStep.Landing -> LandingStep(
                onCreateBoard = { viewModel.createBoard() },
                onJoinBoard = { viewModel.startJoinFlow() }
            )
            OnboardingStep.CreatingBoard, OnboardingStep.Paired -> {
                LoadingStep(message = "Setting up your board...")
            }
            OnboardingStep.ShowQr, OnboardingStep.WaitingForPair -> {
                ShowQrStep(
                    qrContent = state.qrContent,
                    isLoading = state.isLoading,
                    onConfirmPaired = { viewModel.confirmPaired() }
                )
            }
            OnboardingStep.ScanQr -> {
                ScanQrStep(
                    isLoading = state.isLoading,
                    error = state.error,
                    onRetry = {
                        viewModel.clearError()
                        scanKey++
                    },
                    qrScannerContent = { qrScannerContent(viewModel::onQrScanned, scanKey) }
                )
            }
        }
    }

    // Full-screen loader overlay
    if (state.isLoading && state.step != OnboardingStep.ScanQr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    }
    } // end statusBarsPadding Box
}

@Composable
private fun LandingStep(
    onCreateBoard: () -> Unit,
    onJoinBoard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Story",
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "A private, immutable shared journal\nfor two people.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Entries cannot be edited or deleted.\nEach day locks at midnight.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(64.dp))

        Button(
            onClick = onCreateBoard,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("Create a new board", modifier = Modifier.padding(vertical = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onJoinBoard,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Join with a QR code", modifier = Modifier.padding(vertical = 4.dp))
        }

        Spacer(Modifier.height(48.dp))
        Text(
            text = "No account. No email. No phone number.\nEnd-to-end encrypted.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ShowQrStep(
    qrContent: String,
    isLoading: Boolean,
    onConfirmPaired: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Share this QR",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Ask your partner to scan this code\nto join your board.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(40.dp))

        if (qrContent.isNotBlank()) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Image(
                    painter = rememberQrCodePainter(qrContent),
                    contentDescription = null,
                    modifier = Modifier.size(220.dp)
                )
            }
        }

        Spacer(Modifier.height(40.dp))
        Text(
            text = "Once your partner scans this QR, tap below.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onConfirmPaired,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            enabled = !isLoading
        ) {
            Text("We are connected", modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}

@Composable
private fun ScanQrStep(
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    qrScannerContent: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))
        Text(
            text = "Scan partner's QR",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Point your camera at the QR code shown on your partner's screen.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            qrScannerContent()
        }

        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.padding(horizontal = 32.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Try again")
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun LoadingStep(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(24.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
