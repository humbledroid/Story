package com.humbledroid.story

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun AndroidQrScanner(onResult: (String) -> Unit, scanKey: Int = 0) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    if (!hasPermission) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Camera permission is required to scan QR codes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    key(scanKey) {
    AndroidView(
        factory = { ctx ->
            val scanned = AtomicBoolean(false)
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                Log.d("QrScanner", "Camera provider ready")
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val barcodeScanner = BarcodeScanning.getClient()
                val imageAnalysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(executor) { imageProxy ->
                    Log.v("QrScanner", "Analyzer frame: ${imageProxy.width}x${imageProxy.height} rot=${imageProxy.imageInfo.rotationDegrees}")
                    if (scanned.get()) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    @OptIn(ExperimentalGetImage::class)
                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        Log.w("QrScanner", "mediaImage is null — skipping frame")
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val image = InputImage.fromMediaImage(
                        mediaImage, imageProxy.imageInfo.rotationDegrees
                    )
                    Log.d("QrScanner", "Calling ML Kit process...")
                    try {
                        barcodeScanner.process(image)
                            .addOnSuccessListener(ContextCompat.getMainExecutor(ctx)) { barcodes ->
                                Log.d("QrScanner", "ML Kit success — barcodes found: ${barcodes.size}")
                                val value = barcodes.firstOrNull()?.rawValue
                                if (value != null && scanned.compareAndSet(false, true)) {
                                    Log.d("QrScanner", "QR scanned: $value")
                                    onResult(value)
                                }
                            }
                            .addOnFailureListener(ContextCompat.getMainExecutor(ctx)) { e ->
                                Log.e("QrScanner", "ML Kit failed: ${e.message}", e)
                            }
                            .addOnCompleteListener(executor) { task ->
                                Log.d("QrScanner", "ML Kit complete — success=${task.isSuccessful} cancelled=${task.isCanceled}")
                                imageProxy.close()
                            }
                    } catch (e: Exception) {
                        Log.e("QrScanner", "Exception calling ML Kit", e)
                        imageProxy.close()
                    }
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                    Log.d("QrScanner", "Camera bound to lifecycle successfully")
                } catch (e: Exception) {
                    Log.e("QrScanner", "Failed to bind camera", e)
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
    } // end key(scanKey)
}
