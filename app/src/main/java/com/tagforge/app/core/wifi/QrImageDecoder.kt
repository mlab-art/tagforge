package com.tagforge.app.core.wifi

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.tagforge.app.core.contacts.ContactFieldType
import com.tagforge.app.core.contacts.ParsedContactQr
import com.tagforge.app.core.contacts.VCardQrParser
import com.tagforge.app.core.ndef.PaymentLinkCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

sealed interface DecodedSharedQr {
    data class Wifi(val data: WifiQrData) : DecodedSharedQr
    data class Contact(val parsed: ParsedContactQr) : DecodedSharedQr
    data class Url(val url: String) : DecodedSharedQr
    data class RawText(val text: String) : DecodedSharedQr
}

/**
 * Decodes QR codes from a gallery image, screenshot, or shared image Uri using ML Kit:
 * - Android / Samsung "Поделиться Wi-Fi" QR codes (`WIFI:...`)
 * - Contact / vCard / MECARD / Social Profile QR codes (`BEGIN:VCARD`, `MECARD:`, `https://t.me/...`, etc.)
 * - Generic URLs and plain text QR codes
 */
object QrImageDecoder {

    suspend fun decodeWifiQrFromUri(context: Context, imageUri: Uri): Result<WifiQrData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val barcodes = scanQrBarcodes(context, imageUri)
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    val parsed = WifiQrParser.parse(raw)
                    if (parsed != null) return@runCatching parsed
                }
                error("На выбранном изображении не найден Wi-Fi QR-код формата WIFI:...")
            }
        }

    suspend fun decodeContactQrFromUri(context: Context, imageUri: Uri): Result<ParsedContactQr> =
        withContext(Dispatchers.IO) {
            runCatching {
                val barcodes = scanQrBarcodes(context, imageUri)
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    val parsed = VCardQrParser.parse(raw)
                    if (parsed != null) return@runCatching parsed
                }
                error("На выбранном изображении не найден QR-код визитки (vCard / MECARD) или ссылки контакта")
            }
        }

    suspend fun decodeUrlQrFromUri(context: Context, imageUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val barcodes = scanQrBarcodes(context, imageUri)
                if (barcodes.isEmpty()) {
                    error("На выбранном изображении не найден QR-код")
                }
                var sawGostRequisites = false
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    if (PaymentLinkCatalog.isGostRequisitesQr(raw)) {
                        sawGostRequisites = true
                        continue
                    }
                    val parsedUrl = PaymentLinkCatalog.parseQrUrl(raw)
                    if (parsedUrl != null) return@runCatching parsedUrl
                }
                if (sawGostRequisites) {
                    error("Это QR банковских реквизитов (ST00012), а не платёжная ссылка. Для NFC-метки используйте QR СБП (qr.nspk.ru) или ссылку перевода из банка.")
                }
                error("На выбранном изображении не найден QR-код платёжной ссылки или URL")
            }
        }

    /**
     * Universal QR decoder for images shared to TagForge via Android Share (`ACTION_SEND`, image MIME types).
     * Automatically routes Samsung Wi-Fi QR -> Wi-Fi Writer, Payment/URL QR -> URL Writer,
     * Contact QR -> vCard Writer, or plain text QR -> Text Writer.
     */
    suspend fun decodeAnyQrFromUri(context: Context, imageUri: Uri): Result<DecodedSharedQr> =
        withContext(Dispatchers.IO) {
            runCatching {
                val barcodes = scanQrBarcodes(context, imageUri)
                if (barcodes.isEmpty()) {
                    error("На отправленном изображении не найден QR-код")
                }

                // 1. Prioritize Wi-Fi QR (Samsung "Поделиться Wi-Fi" -> QR-код -> Поделиться)
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    WifiQrParser.parse(raw)?.let { return@runCatching DecodedSharedQr.Wifi(it) }
                }

                // 2. Payment / SBP / Tips / Crypto URI QR (always route to URL Writer)
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    PaymentLinkCatalog.detect(raw)?.let { return@runCatching DecodedSharedQr.Url(it.url) }
                }

                // 3. Contact / vCard / MECARD / Social / Tel / Mailto QR
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    val contact = VCardQrParser.parse(raw)
                    if (contact != null) {
                        if (contact is ParsedContactQr.SingleField && contact.field.type == ContactFieldType.WEBSITE) {
                            return@runCatching DecodedSharedQr.Url(contact.field.value)
                        }
                        return@runCatching DecodedSharedQr.Contact(contact)
                    }
                }

                // 4. Fallback to plain text / URL QR
                val firstRaw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf(String::isNotEmpty) }
                    ?: error("QR-код пустой или не поддерживается")
                val parsedUrl = PaymentLinkCatalog.parseQrUrl(firstRaw)
                if (parsedUrl != null) {
                    DecodedSharedQr.Url(parsedUrl)
                } else {
                    DecodedSharedQr.RawText(firstRaw)
                }
            }
        }

    private suspend fun scanQrBarcodes(context: Context, imageUri: Uri): List<Barcode> {
        val inputImage = runCatching {
            InputImage.fromFilePath(context, imageUri)
        }.getOrElse { firstError ->
            val bitmap = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: throw firstError
            InputImage.fromBitmap(bitmap, 0)
        }

        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        return try {
            suspendCancellableCoroutine { cont ->
                scanner.process(inputImage)
                    .addOnSuccessListener { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(emptyList())
                    }
            }
        } finally {
            scanner.close()
        }
    }
}
