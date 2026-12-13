package com.tagforge.app.core.contacts

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.tagforge.app.core.wifi.WifiQrData
import java.io.BufferedReader
import java.io.InputStreamReader

sealed interface IncomingSharePayload {
    val id: Long

    data class TextOrVCard(
        override val id: Long = System.nanoTime(),
        val rawText: String,
        val mimeType: String?,
        val subjectHint: String? = null,
        val isVCardSource: Boolean = false,
        val extraContactsSkipped: Int = 0
    ) : IncomingSharePayload

    data class WifiQr(
        override val id: Long = System.nanoTime(),
        val wifiData: WifiQrData
    ) : IncomingSharePayload

    data class ContactQr(
        override val id: Long = System.nanoTime(),
        val parsed: ParsedContactQr
    ) : IncomingSharePayload

    data class UrlQr(
        override val id: Long = System.nanoTime(),
        val url: String
    ) : IncomingSharePayload

    data class RawTextQr(
        override val id: Long = System.nanoTime(),
        val text: String
    ) : IncomingSharePayload
}

/**
 * Extracts shared payloads (`.vcf` streams, plain-text contacts, or QR image URIs) from incoming Android
 * `ACTION_SEND` / `ACTION_SEND_MULTIPLE` intents while safely skipping bulky binary vCard
 * properties (`PHOTO`, `LOGO`, `SOUND`, `KEY`).
 */
object SharedContactImporter {

    private val BINARY_VCARD_PROPS = setOf("PHOTO", "LOGO", "SOUND", "KEY")
    private const val MAX_KEPT_CHARS = 256_000
    private const val MAX_READ_LINES = 60_000

    fun isShareIntent(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        return action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE
    }

    fun isImageShareIntent(intent: Intent?): Boolean {
        if (!isShareIntent(intent)) return false
        return intent?.type?.startsWith("image/", ignoreCase = true) == true
    }

    fun extractFirstStreamUri(intent: Intent): Uri? = extractStreamUris(intent).firstOrNull()

    fun extractFromIntent(contentResolver: ContentResolver, intent: Intent): IncomingSharePayload.TextOrVCard? {
        if (!isShareIntent(intent)) return null

        val mimeType = intent.type
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
        val streamUris = extractStreamUris(intent)

        if (streamUris.isNotEmpty()) {
            val textFromUri = readTextSkippingBinaryVCardProps(contentResolver, streamUris.first())
            if (!textFromUri.isNullOrBlank()) {
                val extraUris = (streamUris.size - 1).coerceAtLeast(0)
                val vcardsInFirst = VCardQrParser.countVCards(textFromUri)
                val extraInFile = (vcardsInFirst - 1).coerceAtLeast(0)
                return IncomingSharePayload.TextOrVCard(
                    rawText = textFromUri,
                    mimeType = mimeType,
                    subjectHint = subject,
                    isVCardSource = true,
                    extraContactsSkipped = extraUris + extraInFile
                )
            }
        }

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()

        if (!sharedText.isNullOrBlank()) {
            val cleaned = sharedText.trimStart('\uFEFF').trim()
            val vcardCount = VCardQrParser.countVCards(cleaned)
            val isVCard = vcardCount > 0 || mimeType?.contains("vcard", ignoreCase = true) == true
            return IncomingSharePayload.TextOrVCard(
                rawText = cleaned,
                mimeType = mimeType,
                subjectHint = subject,
                isVCardSource = isVCard,
                extraContactsSkipped = (vcardCount - 1).coerceAtLeast(0)
            )
        }

        return null
    }

    private fun extractStreamUris(intent: Intent): List<Uri> {
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (single != null) uris += single
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!list.isNullOrEmpty()) uris += list
            }
        }

        if (uris.isEmpty()) {
            val clip = intent.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { uris += it }
                }
            }
        }
        return uris
    }

    private fun readTextSkippingBinaryVCardProps(contentResolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    var skippingBinary = false
                    var linesRead = 0
                    while (linesRead < MAX_READ_LINES && sb.length < MAX_KEPT_CHARS) {
                        val rawLine = reader.readLine() ?: break
                        linesRead++
                        val line = if (linesRead == 1) rawLine.trimStart('\uFEFF') else rawLine

                        if (skippingBinary) {
                            if (line.isBlank()) {
                                skippingBinary = false
                                continue
                            }
                            if (line.startsWith(" ") || line.startsWith("\t") || !line.contains(':')) {
                                continue
                            }
                            skippingBinary = false
                        }

                        val propName = line.substringBefore(':')
                            .substringBefore(';')
                            .substringAfter('.')
                            .trim()
                            .uppercase()

                        if (propName in BINARY_VCARD_PROPS) {
                            skippingBinary = true
                            continue
                        }

                        sb.append(line).append('\n')
                    }
                    sb.toString().trim()
                }
            }
        }.getOrNull()
    }
}
