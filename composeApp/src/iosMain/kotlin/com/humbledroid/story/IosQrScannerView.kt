package com.humbledroid.story

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.Foundation.NSOperationQueue
import platform.QuartzCore.CALayer
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue

@OptIn(ExperimentalForeignApi::class)
@Composable
fun IosQrScannerView(onResult: (String) -> Unit, scanKey: Int = 0) {
    key(scanKey) {
        val session = remember { AVCaptureSession() }
        val previewLayer = remember { AVCaptureVideoPreviewLayer(session = session) }
        var scanned = false

        DisposableEffect(Unit) {
            val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
                ?: return@DisposableEffect onDispose { }

            val input = runCatching { AVCaptureDeviceInput.deviceInputWithDevice(device, null) }
                .getOrNull() ?: return@DisposableEffect onDispose { }

            if (session.canAddInput(input)) session.addInput(input)

            val output = AVCaptureMetadataOutput()
            if (session.canAddOutput(output)) {
                session.addOutput(output)
                output.setMetadataObjectsDelegate(
                    object : NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {
                        override fun captureOutput(
                            output: platform.AVFoundation.AVCaptureOutput,
                            didOutputMetadataObjects: List<*>,
                            fromConnection: platform.AVFoundation.AVCaptureConnection
                        ) {
                            didOutputMetadataObjects.firstOrNull()?.let { obj ->
                                val readable =
                                    obj as? platform.AVFoundation.AVMetadataMachineReadableCodeObject
                                readable?.stringValue?.let { value ->
                                    if (!scanned) {
                                        scanned = true
                                        onResult(value)
                                    }
                                }
                            }
                        }
                    },
                    queue = NSOperationQueue.mainQueue
                )
                output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
            }

            // startRunning() blocks until the hardware is ready — keep off the main thread.
            dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
                session.startRunning()
            }

            onDispose {
                dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
                    session.stopRunning()
                }
            }
        }

        // Plain UIView — no Kotlin subclass, no ObjC override that could trap.
        // Compose calls `update` after the view has been placed at its final size,
        // so view.bounds is already correct when we set the preview layer frame.
        UIKitView(
            factory = {
                UIView().also { uiView ->
                    uiView.layer.addSublayer(previewLayer as CALayer)
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { uiView ->
                previewLayer.frame = uiView.bounds
            }
        )
    }
}
