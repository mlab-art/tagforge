package com.tagforge.app.feature.writer

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.tagforge.app.core.contacts.ParsedContactQr
import com.tagforge.app.core.contacts.VCardQrParser
import com.tagforge.app.core.ndef.PaymentLinkCatalog
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.core.wifi.WifiQrData
import com.tagforge.app.core.wifi.WifiQrParser
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-app CameraX + ML Kit QR scanner dialog for Android's "Поделиться Wi-Fi" QR codes.
 */
@Composable
fun QrCameraScannerDialog(
    onWifiQrDetected: (WifiQrData) -> Unit,
    onDismiss: () -> Unit
) {
    GenericQrCameraScannerDialog(
        title = tr("Сканировать Wi-Fi QR", "Scan Wi-Fi QR"),
        subtitle = tr(
            "Наведите на QR «Поделиться Wi-Fi» в настройках Android",
            "Point at the \"Share Wi-Fi\" QR code in Android Settings"
        ),
        parseQr = WifiQrParser::parse,
        onDetected = onWifiQrDetected,
        onDismiss = onDismiss
    )
}

/**
 * In-app CameraX + ML Kit QR scanner dialog for contact vCard / MECARD / Social Profile QR codes.
 */
@Composable
fun ContactQrCameraScannerDialog(
    onContactQrDetected: (ParsedContactQr) -> Unit,
    onDismiss: () -> Unit
) {
    GenericQrCameraScannerDialog(
        title = tr("Сканировать QR визитки", "Scan Contact QR"),
        subtitle = tr(
            "Поддерживаются vCard, MECARD, а также QR соцсетей (Telegram, Instagram, VK, WhatsApp и др.)",
            "Supports vCard, MECARD, and social profile QR codes (Telegram, Instagram, VK, WhatsApp, etc.)"
        ),
        parseQr = VCardQrParser::parse,
        onDetected = onContactQrDetected,
        onDismiss = onDismiss
    )
}

/**
 * In-app CameraX + ML Kit QR scanner dialog for payment links (SBP, bank transfers, tips) & URLs.
 */
@Composable
fun UrlQrCameraScannerDialog(
    onUrlDetected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    GenericQrCameraScannerDialog(
        title = tr("Сканировать QR оплаты / URL", "Scan Payment / URL QR"),
        subtitle = tr(
            "Поддерживаются QR СБП (qr.nspk.ru), Т-Банк, Сбер, Нетмонет, CloudTips, PayPal, TON и любые ссылки",
            "Supports SBP, bank transfer, tipping QR codes, crypto URIs, and any web links"
        ),
        parseQr = PaymentLinkCatalog::parseQrUrl,
        onDetected = onUrlDetected,
        onDismiss = onDismiss
    )
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun <T> GenericQrCameraScannerDialog(
    title: String,
    subtitle: String,
    parseQr: (String) -> T?,
    onDetected: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val detectedOnce = remember { AtomicBoolean(false) }

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { barcodeScanner.close() }
            runCatching { cameraExecutor.shutdown() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            cornerRadius = 28.dp,
            elevated = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = LiquidColors.TextMuted)
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .border(1.5.dp, LiquidColors.AccentCyan.copy(alpha = 0.65f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        val previewView = PreviewView(viewContext).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val providerFuture = ProcessCameraProvider.getInstance(viewContext)
                        providerFuture.addListener(
                            {
                                runCatching {
                                    val cameraProvider = providerFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }

                                    val resolutionSelector = ResolutionSelector.Builder()
                                        .setResolutionStrategy(
                                            ResolutionStrategy(
                                                Size(1280, 720),
                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                            )
                                        )
                                        .build()

                                    val analysis = ImageAnalysis.Builder()
                                        .setResolutionSelector(resolutionSelector)
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                        val mediaImage = imageProxy.image
                                        if (mediaImage != null && !detectedOnce.get()) {
                                            val input = InputImage.fromMediaImage(
                                                mediaImage,
                                                imageProxy.imageInfo.rotationDegrees
                                            )
                                            barcodeScanner.process(input)
                                                .addOnSuccessListener { barcodes ->
                                                    for (barcode in barcodes) {
                                                        val raw = barcode.rawValue ?: continue
                                                        val parsed = parseQr(raw)
                                                        if (parsed != null && detectedOnce.compareAndSet(false, true)) {
                                                            ContextCompat.getMainExecutor(context).execute {
                                                                onDetected(parsed)
                                                            }
                                                            break
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener {
                                                    imageProxy.close()
                                                }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }

                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                }
                            },
                            ContextCompat.getMainExecutor(viewContext)
                        )
                        previewView
                    }
                )

                // Viewfinder reticle
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .border(
                            width = 2.dp,
                            color = LiquidColors.AccentCyan.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(24.dp)
                        )
                )
            }
        }
    }
}
