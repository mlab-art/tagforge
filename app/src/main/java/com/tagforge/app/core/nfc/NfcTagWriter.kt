package com.tagforge.app.core.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

internal sealed interface Type2ErasePlan {
    data class Wipe(val pageRange: IntRange) : Type2ErasePlan
    data object ReadOnly : Type2ErasePlan
    data object Unsupported : Type2ErasePlan
}

/**
 * Writes or erases NFC tags (existing NDEF tags, blank NdefFormatable tags, and Type 2 NTAG/Ultralight).
 *
 * Reliability design:
 * - Never sends risky `NfcA GET_VERSION (0x60)` or switches tech stacks BEFORE performing the write/erase,
 *   preventing HALT-state / `TagLostException` on first tap (especially on Samsung One UI / clone NTAG chips).
 * - Uses cached NDEF discovery metadata (`isWritable`, `maxSize`) without opening a redundant `Ndef.connect()`.
 * - Type 2 zero-fill reads 4 pages at a time and only writes pages that are not already `00 00 00 00`,
 *   cutting RF time 5-10x while still guaranteeing every user memory byte is physically zeroed.
 */
object NfcTagWriter {

    private const val FIRST_TYPE2_USER_PAGE = 4
    private const val MAX_TYPE2_USER_PAGES = 222 // NTAG216 max user pages (888 B), strictly below lock/config
    private const val ULTRALIGHT_TIMEOUT_MS = 2000

    fun write(tag: Tag, request: TagWriteRequest): TagWriteOutcome {
        val uidHex = UidAnalyzer.formatUidHex(tag.id ?: ByteArray(0))
        val payloadBytes = request.ndefMessage.toByteArray()
        val requiredBytes = payloadBytes.size

        // 1. Existing NDEF tag — connect ONCE directly without pre-write NfcA/GET_VERSION tech switching
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            val chipName = inferChipNameWithoutRf(tag, ndef.maxSize)
            if (!ndef.isWritable) {
                return TagWriteOutcome.TagReadOnly(chipName)
            }
            if (requiredBytes > ndef.maxSize) {
                return TagWriteOutcome.TagTooSmall(
                    requiredBytes = requiredBytes,
                    availableBytes = ndef.maxSize,
                    chipName = chipName
                )
            }

            val ndefOutcome = try {
                ndef.connect()
                ndef.writeNdefMessage(request.ndefMessage)

                val verified = if (request.verifyAfterWrite) {
                    val readBack = runCatching { ndef.ndefMessage?.toByteArray() }.getOrNull()
                    readBack != null && readBack.contentEquals(payloadBytes)
                } else {
                    false
                }

                val locked = if (request.lockReadOnly && ndef.canMakeReadOnly()) {
                    runCatching { ndef.makeReadOnly() }.getOrDefault(false)
                } else {
                    false
                }

                TagWriteOutcome.Success(
                    uidHex = uidHex,
                    chipName = chipName,
                    writtenBytes = requiredBytes,
                    verified = verified,
                    lockedReadOnly = locked
                )
            } catch (e: Exception) {
                TagWriteOutcome.Error(
                    e.localizedMessage ?: "Метка была убрана слишком рано, защищена паролем или возникла ошибка I/O"
                )
            } finally {
                runCatching { ndef.close() }
            }

            // Apply optional reversible NTAG213/215/216 write-protection password AFTER Ndef.close()
            if (ndefOutcome is TagWriteOutcome.Success &&
                !ndefOutcome.lockedReadOnly &&
                !request.protectPassword.isNullOrBlank()
            ) {
                return applyPostWritePassword(tag, ndefOutcome, request.protectPassword)
            }
            return ndefOutcome
        }

        // 2. Unformatted blank tag supporting NdefFormatable
        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            val chipName = inferChipNameWithoutRf(tag, null)
            val formatOutcome = try {
                formatable.connect()
                if (request.lockReadOnly) {
                    formatable.formatReadOnly(request.ndefMessage)
                } else {
                    formatable.format(request.ndefMessage)
                }
                TagWriteOutcome.Success(
                    uidHex = uidHex,
                    chipName = chipName,
                    writtenBytes = requiredBytes,
                    verified = false,
                    lockedReadOnly = request.lockReadOnly
                )
            } catch (e: Exception) {
                TagWriteOutcome.Error(
                    e.localizedMessage ?: "Не удалось отформатировать и записать метку"
                )
            } finally {
                runCatching { formatable.close() }
            }
            if (formatOutcome is TagWriteOutcome.Success &&
                !formatOutcome.lockedReadOnly &&
                !request.protectPassword.isNullOrBlank()
            ) {
                return applyPostWritePassword(tag, formatOutcome, request.protectPassword)
            }
            return formatOutcome
        }

        return TagWriteOutcome.UnsupportedTag(
            "Этот чип не поддерживает NDEF-запись (например, несовместимый MIFARE Classic или защищённая карта)."
        )
    }

    private fun applyPostWritePassword(
        tag: Tag,
        success: TagWriteOutcome.Success,
        password: String
    ): TagWriteOutcome.Success {
        val pwdOutcome = NtagPasswordManager.execute(
            tag = tag,
            request = TagPasswordRequest(
                action = TagPasswordAction.SET_PASSWORD,
                password = password
            )
        )
        return when (pwdOutcome) {
            is TagPasswordOutcome.Success -> success.copy(passwordProtected = true)
            is TagPasswordOutcome.AlreadyProtected -> success.copy(
                passwordProtected = true,
                passwordNote = "На метке уже стоял пароль — сначала снимите его в Сканере, если нужно сменить."
            )
            is TagPasswordOutcome.UnsupportedTag -> success.copy(
                passwordProtected = false,
                passwordNote = "Данные записаны, но пароль не установлен: поддерживается только NTAG213/215/216."
            )
            is TagPasswordOutcome.TagReadOnly -> success.copy(
                passwordProtected = false,
                passwordNote = "Данные записаны, но метка Read-Only."
            )
            is TagPasswordOutcome.WrongPassword,
            is TagPasswordOutcome.NotProtected,
            is TagPasswordOutcome.Error -> success.copy(
                passwordProtected = false,
                passwordNote = "Данные записаны, но пароль установить не удалось — поставьте его через кнопку «Пароль» в Сканере."
            )
        }
    }

    /**
     * Erases an NFC tag in a single RF connection without pre-erase tech switching:
     * - [TagEraseMode.FAST_NDEF]: writes a minimal empty NDEF message immediately on the first connect.
     * - [TagEraseMode.ZERO_FILL]: reads 4-page blocks on Type 2 NTAG / Ultralight, zeroes every non-zero
     *   user page (never touching UID, CC, lock, or config pages), and writes empty NDEF TLV `03 00 FE 00` on page 4.
     *   Falls back gracefully to [TagEraseMode.FAST_NDEF] for non-Type-2 writable NDEF chips.
     */
    fun erase(tag: Tag, request: TagEraseRequest): TagEraseOutcome {
        val uidHex = UidAnalyzer.formatUidHex(tag.id ?: ByteArray(0))

        // Read cached discovery properties WITHOUT opening an Ndef RF connection!
        val ndef = Ndef.get(tag)
        val ndefMaxSize = ndef?.maxSize?.takeIf { it > 0 }
        val chipName = inferChipNameWithoutRf(tag, ndefMaxSize)

        if (ndef != null && !ndef.isWritable) {
            return TagEraseOutcome.TagReadOnly(chipName)
        }

        // Fast path: Full Type 2 smart zero-fill in ONE single MifareUltralight connection
        if (request.mode == TagEraseMode.ZERO_FILL) {
            val ultralight = MifareUltralight.get(tag)
            if (ultralight != null) {
                val zeroResult = trySmartZeroFillType2(ultralight, uidHex, chipName, ndefMaxSize)
                if (zeroResult != null) {
                    return zeroResult
                }
            }
            // Non-Type-2 chip or unsupported CC -> fall back safely to fast NDEF empty erase
            return eraseFastNdef(tag, uidHex, chipName, fellBackFromZeroFill = true)
        }

        // Fast NDEF clear in ONE single Ndef/NdefFormatable connection
        return eraseFastNdef(tag, uidHex, chipName, fellBackFromZeroFill = false)
    }

    private fun trySmartZeroFillType2(
        ultralight: MifareUltralight,
        uidHex: String,
        chipName: String,
        ndefMaxSize: Int?
    ): TagEraseOutcome? {
        return try {
            ultralight.connect()
            runCatching { ultralight.timeout = ULTRALIGHT_TIMEOUT_MS }

            // Read pages 3..6 in one command (16 bytes): page 3 = CC, page 4 = first NDEF TLV, pages 5..6 = user data
            val firstBlock = ultralight.readPages(3)
            val ccPage = if (firstBlock.size >= 4) firstBlock.copyOfRange(0, 4) else null

            val chipHint = ChipInfo(
                displayName = chipName,
                family = "NFC Forum Type 2",
                technologies = emptyList(),
                detectedUserMemoryBytes = inferUserBytesCap(ndefMaxSize)
            )

            when (val plan = computeSafeType2UserPageRange(chipHint, ccPage, ndefMaxSize)) {
                is Type2ErasePlan.ReadOnly -> TagEraseOutcome.TagReadOnly(chipName)
                is Type2ErasePlan.Unsupported -> null // Fall back cleanly to fast NDEF
                is Type2ErasePlan.Wipe -> {
                    val zeroPage = byteArrayOf(0x00, 0x00, 0x00, 0x00)
                    val emptyNdefPage4 = byteArrayOf(0x03, 0x00, 0xFE.toByte(), 0x00)
                    val lastPage = plan.pageRange.last
                    var pagesWritten = 0

                    // Check pages 5 and 6 already read inside firstBlock (offsets 8..11 and 12..15)
                    if (firstBlock.size >= 16) {
                        for (offset in 2..3) {
                            val pageNum = 3 + offset // 5 and 6
                            if (pageNum <= lastPage && !isPageAllZero(firstBlock, offset * 4)) {
                                ultralight.writePage(pageNum, zeroPage)
                                pagesWritten++
                            }
                        }
                    }

                    // Scan remaining pages 7..lastPage in 4-page blocks and ONLY write non-zero pages!
                    var page = 7
                    while (page <= lastPage) {
                        val block = ultralight.readPages(page)
                        for (offset in 0..3) {
                            val pageNum = page + offset
                            if (pageNum > lastPage) break
                            val byteStart = offset * 4
                            if (byteStart + 4 <= block.size && !isPageAllZero(block, byteStart)) {
                                ultralight.writePage(pageNum, zeroPage)
                                pagesWritten++
                            }
                        }
                        page += 4
                    }

                    // Finally write clean empty NDEF TLV (`03 00 FE 00`) on page 4 if not already matching
                    val page4AlreadyClean = firstBlock.size >= 8 &&
                        firstBlock[4] == emptyNdefPage4[0] &&
                        firstBlock[5] == emptyNdefPage4[1] &&
                        firstBlock[6] == emptyNdefPage4[2] &&
                        firstBlock[7] == emptyNdefPage4[3]
                    if (!page4AlreadyClean) {
                        ultralight.writePage(FIRST_TYPE2_USER_PAGE, emptyNdefPage4)
                        pagesWritten++
                    }

                    val totalUserPages = plan.pageRange.last - plan.pageRange.first + 1
                    TagEraseOutcome.Success(
                        uidHex = uidHex,
                        chipName = inferChipNameFromUserPages(chipName, totalUserPages),
                        modeUsed = TagEraseMode.ZERO_FILL,
                        wipedPages = totalUserPages,
                        wipedBytes = totalUserPages * 4,
                        fellBackToFastNdef = false
                    )
                }
            }
        } catch (e: Exception) {
            TagEraseOutcome.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() }?.let {
                    "Сбой связи с меткой ($it) — приложите плотнее к центру задней панели и удерживайте ~1 сек"
                } ?: "Метка сдвинулась во время стирания — приложите плотнее и удерживайте ~1 сек"
            )
        } finally {
            runCatching { ultralight.close() }
        }
    }

    private fun eraseFastNdef(
        tag: Tag,
        uidHex: String,
        chipName: String,
        fellBackFromZeroFill: Boolean
    ): TagEraseOutcome {
        val emptyMessage = NdefMessage(
            arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, ByteArray(0), ByteArray(0), ByteArray(0)))
        )

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            if (!ndef.isWritable) {
                return TagEraseOutcome.TagReadOnly(chipName)
            }
            // Use cachedNdefMessage size for reporting — avoids extra live read BEFORE the write!
            val previousBytes = runCatching {
                val cached = ndef.cachedNdefMessage
                if (NdefParser.isEffectivelyEmpty(cached)) 0 else cached?.toByteArray()?.size ?: 0
            }.getOrDefault(0)

            return try {
                ndef.connect()
                ndef.writeNdefMessage(emptyMessage)
                TagEraseOutcome.Success(
                    uidHex = uidHex,
                    chipName = chipName,
                    modeUsed = TagEraseMode.FAST_NDEF,
                    wipedPages = 0,
                    wipedBytes = previousBytes,
                    fellBackToFastNdef = fellBackFromZeroFill
                )
            } catch (e: Exception) {
                TagEraseOutcome.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }?.let {
                        "Сбой связи с меткой ($it) — приложите плотнее к центру задней панели"
                    } ?: "Метка была убрана слишком рано — приложите снова и удерживайте ~1 сек"
                )
            } finally {
                runCatching { ndef.close() }
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            return try {
                formatable.connect()
                formatable.format(emptyMessage)
                TagEraseOutcome.Success(
                    uidHex = uidHex,
                    chipName = chipName,
                    modeUsed = TagEraseMode.FAST_NDEF,
                    wipedPages = 0,
                    wipedBytes = 0,
                    fellBackToFastNdef = fellBackFromZeroFill
                )
            } catch (e: Exception) {
                TagEraseOutcome.Error(
                    e.localizedMessage ?: "Не удалось отформатировать и очистить метку"
                )
            } finally {
                runCatching { formatable.close() }
            }
        }

        return TagEraseOutcome.UnsupportedTag(
            "Этот чип ($chipName) не поддерживает очистку NDEF (защищённая или нестандартная карта)."
        )
    }

    internal fun isPageAllZero(block: ByteArray, startOffset: Int): Boolean {
        if (startOffset + 4 > block.size) return false
        return block[startOffset] == 0.toByte() &&
            block[startOffset + 1] == 0.toByte() &&
            block[startOffset + 2] == 0.toByte() &&
            block[startOffset + 3] == 0.toByte()
    }

    /**
     * Pure, hardware-safe calculation of writable NFC Forum Type 2 user memory page range.
     * Strictly guarantees we NEVER touch UID/lock pages (0..2), CC (page 3), or trailing dynamic lock/config pages.
     */
    internal fun computeSafeType2UserPageRange(
        chip: ChipInfo,
        ccPage: ByteArray?,
        ndefMaxSize: Int? = null
    ): Type2ErasePlan {
        if (ccPage == null || ccPage.size < 4) return Type2ErasePlan.Unsupported
        if (chip.displayName.contains("I2C", ignoreCase = true)) return Type2ErasePlan.Unsupported

        // NFC Forum Type 2 Capability Container magic byte must be 0xE1
        val magic = ccPage[0].toInt() and 0xFF
        if (magic != 0xE1) return Type2ErasePlan.Unsupported

        // Lower nibble of CC[3] specifies write access: 0x0 = free write access, 0xF = read-only
        val writeAccess = ccPage[3].toInt() and 0x0F
        if (writeAccess != 0x00) return Type2ErasePlan.ReadOnly

        val ccAreaBytes = (ccPage[2].toInt() and 0xFF) * 8
        if (ccAreaBytes < 16) return Type2ErasePlan.Unsupported

        var safeBytes = ccAreaBytes
        if (chip.detectedUserMemoryBytes > 0) {
            safeBytes = minOf(safeBytes, chip.detectedUserMemoryBytes)
        }
        if (ndefMaxSize != null && ndefMaxSize > 0) {
            // Round up NDEF maxSize + TLV overhead (up to 7 B) to page boundary as upper sanity guard
            val ndefBoundedBytes = ((ndefMaxSize + 7) / 4) * 4
            safeBytes = minOf(safeBytes, ndefBoundedBytes)
        }

        val pageCount = (safeBytes / 4).coerceAtMost(MAX_TYPE2_USER_PAGES)
        if (pageCount < 4) return Type2ErasePlan.Unsupported

        return Type2ErasePlan.Wipe(FIRST_TYPE2_USER_PAGE until (FIRST_TYPE2_USER_PAGE + pageCount))
    }

    private fun inferUserBytesCap(ndefMaxSize: Int?): Int = when {
        ndefMaxSize == null || ndefMaxSize <= 0 -> 0
        ndefMaxSize in 130..150 -> 144
        ndefMaxSize in 480..512 -> 504
        ndefMaxSize in 850..900 -> 888
        ndefMaxSize in 40..64 -> 48
        else -> 0
    }

    private fun inferChipNameWithoutRf(tag: Tag, ndefMaxSize: Int?): String {
        val ultralight = MifareUltralight.get(tag)
        if (ultralight != null) {
            if (ndefMaxSize != null && ndefMaxSize > 0) {
                return when {
                    ndefMaxSize in 130..150 -> "NTAG213"
                    ndefMaxSize in 480..512 -> "NTAG215"
                    ndefMaxSize in 850..900 -> "NTAG216"
                    ndefMaxSize in 40..64 -> "MIFARE Ultralight"
                    ultralight.type == MifareUltralight.TYPE_ULTRALIGHT_C -> "MIFARE Ultralight C"
                    else -> "NTAG / Ultralight"
                }
            }
            return if (ultralight.type == MifareUltralight.TYPE_ULTRALIGHT_C) {
                "MIFARE Ultralight C"
            } else {
                "NTAG / Ultralight"
            }
        }
        return tag.techList.firstOrNull()?.substringAfterLast('.') ?: "NFC-метка"
    }

    private fun inferChipNameFromUserPages(fallback: String, totalUserPages: Int): String = when {
        fallback.startsWith("NTAG21") -> fallback
        totalUserPages == 36 -> "NTAG213 / Ultralight C"
        totalUserPages in 124..126 -> "NTAG215"
        totalUserPages in 218..222 -> "NTAG216"
        totalUserPages == 12 -> "MIFARE Ultralight"
        else -> fallback
    }
}
