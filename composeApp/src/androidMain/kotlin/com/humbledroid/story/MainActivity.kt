package com.humbledroid.story

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.humbledroid.story.domain.repository.BoardRepository
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val boardRepository: BoardRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            // null = splash (still checking), true/false = resolved
            var hasIdentity by remember { mutableStateOf<Boolean?>(null) }

            LaunchedEffect(Unit) {
                hasIdentity = boardRepository.getIdentity() != null
            }

            App(
                hasIdentity = hasIdentity,
                qrScannerContent = { onResult, scanKey ->
                    AndroidQrScanner(onResult = onResult, scanKey = scanKey)
                }
            )
        }
    }
}
