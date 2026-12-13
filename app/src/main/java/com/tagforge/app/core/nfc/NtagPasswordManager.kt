package com.tagforge.app.core.nfc

import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NfcA

/**
 * Memory page layout for NXP NTAG213 / 215 / 216 configuration and password protection registers
 * (NXP NTAG213/215/216 Datasheet, Table 6 / Section 8.5–8.8).
 */
enum class NtagChipLayout(
    val chipName: String,
    val cfg0Page: Int,
    val cfg1Page: Int,
    val pwdPage: Int,
    val packPage: Int
) {
    NTAG213("NTAG213", cfg0Page = 41, cfg1Page = 42, pwdPage = 43, packPage = 44),
    NTAG215("NTAG215", cfg0Page = 131, cfg1Page = 132, pwdPage = 133, packPage = 134),
    NTAG216("NTAG216", cfg0Page = 227, cfg1Page = 228, pwdPage = 229, packPage = 230)
}

/**
 * Reversible hardware write-protection manager for NTAG213 / NTAG215 / NTAG216 chips using
 * standard NXP `PWD_AUTH (0x1B)` and `CFG0 / CFG1 / PWD / PACK` registers.
 *
 * Safety invariants:
 * - Always keeps `PROT = 0` (write-only protection: iOS & Android can still read the tag freely).
 * - Always keeps `CFGLCK = 0` (configuration is NEVER permanently locked — 100% reversible).
 * - Always keeps `AUTHLIM = 0` (unlimited password retries — wrong guesses can NEVER brick the tag).
 * - Uses 4-byte ASCII password (100% interoperable with NXP TagWriter / NFC Tools).
 */
object NtagPasswordManager {

    private const val CMD_READ = 0x30.toByte()
    private const val CMD_WRITE = 0xA2.toByte()
    private const val CMD_PWD_AUTH = 0x1B.toByte()
    private const val CMD_GET_VERSION = 0x60.toByte()

    private const val CC_PAGE = 3
    private const val PROTECT_FROM_PAGE = 0x04.toByte()
    private const val UNLOCK_AUTH0 = 0xFF.toByte()
    private const val NFCA_TIMEOUT_MS = 2000

    private val DEFAULT_PACK = byteArrayOf(0x54, 0x46, 0x00, 0x00) // "TF"
    private val FACTORY_PWD = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
    private val FACTORY_PACK = byteArrayOf(0x00, 0x00, 0x00, 0x00)

    const val PASSWORD_LENGTH = 4

    /**
     * Validates and converts a 4-character printable ASCII password into the 4-byte NTAG PWD register.
     */
    fun encodePasswordBytes(password: String): ByteArray? {
        if (password.length != PASSWORD_LENGTH) return null
        if (!password.all { it.code in 0x21..0x7E }) return null
        return password.toByteArray(Charsets.US_ASCII)
    }

    fun isValidPassword(password: String): Boolean = encodePasswordBytes(password) != null

    /**
     * Resolves exact NTAG213 / 215 / 216 register map from CC page byte 2, cached NDEF maxSize,
     * or NXP GET_VERSION storage byte. Returns null for unsupported / ambiguous chips.
     */
    fun resolveLayout(
        ccByte2: Int? = null,
        ndefMaxSize: Int? = null,
        versionStorageByte: Int? = null
    ): NtagChipLayout? = when {
        versionStorageByte == 0x0F -> NtagChipLayout.NTAG213
        versionStorageByte == 0x11 -> NtagChipLayout.NTAG215
        versionStorageByte == 0x13 -> NtagChipLayout.NTAG216
        ccByte2 == 0x12 -> NtagChipLayout.NTAG213
        ccByte2 == 0x3E -> NtagChipLayout.NTAG215
        ccByte2 == 0x6D -> NtagChipLayout.NTAG216
        ndefMaxSize != null && ndefMaxSize in 130..150 -> NtagChipLayout.NTAG213
        ndefMaxSize != null && ndefMaxSize in 480..512 -> NtagChipLayout.NTAG215
        ndefMaxSize != null && ndefMaxSize in 850..900 -> NtagChipLayout.NTAG216
        else -> null
    }

    fun isWriteProtected(cfg0: ByteArray): Boolean =
        cfg0.size >= 4 && (cfg0[3].toInt() and 0xFF) < 0xFF

    fun buildWriteProtectCfg0(existingCfg0: ByteArray): ByteArray {
        val out = existingCfg0.copyOf(4)
        out[3] = PROTECT_FROM_PAGE
        return out
    }

    fun buildUnlockCfg0(existingCfg0: ByteArray): ByteArray {
        val out = existingCfg0.copyOf(4)
        out[3] = UNLOCK_AUTH0
        return out
    }

    /**
     * Builds CFG1 preserving NFC counter bits (5..3) while strictly enforcing:
     * PROT = 0 (write-only), CFGLCK = 0 (reversible), AUTHLIM = 0 (unlimited attempts).
     */
    fun buildSafeAccessCfg1(existingCfg1: ByteArray): ByteArray {
        val out = existingCfg1.copyOf(4)
        out[0] = (out[0].toInt() and 0x38).toByte()
        return out
    }

    fun execute(tag: Tag, request: TagPasswordRequest): TagPasswordOutcome {
        val uidHex = UidAnalyzer.formatUidHex(tag.id ?: ByteArray(0))
        val pwdBytes = encodePasswordBytes(request.password)
            ?: return TagPasswordOutcome.Error("Пароль должен состоять ровно из 4 цифр или латинских символов.")

        // Read cached NDEF metadata before opening NfcA (no RF tech switch)
        val cachedNdef = Ndef.get(tag)
        val ndefMaxSize = cachedNdef?.maxSize?.takeIf { it > 0 }
        val ndefReadOnly = cachedNdef != null && !cachedNdef.isWritable

        val nfcA = NfcA.get(tag)
            ?: return TagPasswordOutcome.UnsupportedTag(
                "Обратимый пароль поддерживается только на чипах NTAG213 / NTAG215 / NTAG216."
            )

        return try {
            nfcA.connect()
            runCatching { nfcA.timeout = NFCA_TIMEOUT_MS }

            // Read CC (page 3) first — safe on both genuine NXP and clone NTAG21x chips
            val ccBlock = readFourPages(nfcA, CC_PAGE)
            val hasValidCc = ccBlock.size >= 4 && (ccBlock[0].toInt() and 0xFF) == 0xE1
            val ccByte2 = if (hasValidCc) {
                ccBlock[2].toInt() and 0xFF
            } else {
                null
            }
            val ccReadOnly = hasValidCc && (ccBlock[3].toInt() and 0x0F) == 0x0F

            var layout = resolveLayout(ccByte2 = ccByte2, ndefMaxSize = ndefMaxSize)
            if (layout == null) {
                // Fallback to NXP GET_VERSION only when CC & NDEF size didn't identify the chip
                val versionResp = runCatching { nfcA.transceive(byteArrayOf(CMD_GET_VERSION)) }.getOrNull()
                val storageByte = if (versionResp != null && versionResp.size >= 8 &&
                    (versionResp[1].toInt() and 0xFF) == 0x04 &&
                    (versionResp[2].toInt() and 0xFF) == 0x04
                ) {
                    versionResp[6].toInt() and 0xFF
                } else {
                    null
                }
                layout = resolveLayout(ccByte2 = ccByte2, ndefMaxSize = ndefMaxSize, versionStorageByte = storageByte)
            }

            if (layout == null) {
                return TagPasswordOutcome.UnsupportedTag(
                    "Этот чип не распознан как NTAG213 / NTAG215 / NTAG216 — обратимый пароль не поддерживается."
                )
            }

            val isPermanentlyReadOnly = if (hasValidCc) ccReadOnly else ndefReadOnly
            if (isPermanentlyReadOnly) {
                return TagPasswordOutcome.TagReadOnly(layout.chipName)
            }

            when (request.action) {
                TagPasswordAction.SET_PASSWORD -> applyPassword(nfcA, layout, uidHex, pwdBytes)
                TagPasswordAction.REMOVE_PASSWORD -> removePassword(nfcA, layout, uidHex, pwdBytes)
            }
        } catch (e: Exception) {
            TagPasswordOutcome.Error(
                e.localizedMessage ?: "Метка была убрана слишком рано или возникла ошибка NFC."
            )
        } finally {
            runCatching { nfcA.close() }
        }
    }

    private fun applyPassword(
        nfcA: NfcA,
        layout: NtagChipLayout,
        uidHex: String,
        pwdBytes: ByteArray
    ): TagPasswordOutcome {
        val cfgBlock = readFourPages(nfcA, layout.cfg0Page)
        if (cfgBlock.size < 8) {
            return TagPasswordOutcome.Error("Не удалось прочитать конфигурацию ${layout.chipName}.")
        }
        val cfg0 = cfgBlock.copyOfRange(0, 4)
        val cfg1 = cfgBlock.copyOfRange(4, 8)

        if (isWriteProtected(cfg0)) {
            return TagPasswordOutcome.AlreadyProtected(layout.chipName)
        }

        // Write in NXP-safe order: PWD -> PACK -> CFG1 (write-only, reversible) -> CFG0 (AUTH0 = 0x04 last!)
        writePage(nfcA, layout.pwdPage, pwdBytes)
        writePage(nfcA, layout.packPage, DEFAULT_PACK)
        writePage(nfcA, layout.cfg1Page, buildSafeAccessCfg1(cfg1))
        writePage(nfcA, layout.cfg0Page, buildWriteProtectCfg0(cfg0))

        return TagPasswordOutcome.Success(
            uidHex = uidHex,
            chipName = layout.chipName,
            action = TagPasswordAction.SET_PASSWORD
        )
    }

    private fun removePassword(
        nfcA: NfcA,
        layout: NtagChipLayout,
        uidHex: String,
        pwdBytes: ByteArray
    ): TagPasswordOutcome {
        val cfgBlock = readFourPages(nfcA, layout.cfg0Page)
        if (cfgBlock.size < 8) {
            return TagPasswordOutcome.Error("Не удалось прочитать конфигурацию ${layout.chipName}.")
        }
        val cfg0 = cfgBlock.copyOfRange(0, 4)
        val cfg1 = cfgBlock.copyOfRange(4, 8)

        if (!isWriteProtected(cfg0)) {
            return TagPasswordOutcome.NotProtected(layout.chipName)
        }

        // Authenticate with PWD_AUTH (0x1B)
        val authCmd = byteArrayOf(CMD_PWD_AUTH, pwdBytes[0], pwdBytes[1], pwdBytes[2], pwdBytes[3])
        val authResp = runCatching { nfcA.transceive(authCmd) }.getOrNull()
        if (authResp == null || authResp.size < 2) {
            return TagPasswordOutcome.WrongPassword(layout.chipName)
        }

        // Disable protection first (AUTH0 = 0xFF), then restore default registers
        writePage(nfcA, layout.cfg0Page, buildUnlockCfg0(cfg0))
        writePage(nfcA, layout.cfg1Page, buildSafeAccessCfg1(cfg1))
        writePage(nfcA, layout.pwdPage, FACTORY_PWD)
        writePage(nfcA, layout.packPage, FACTORY_PACK)

        return TagPasswordOutcome.Success(
            uidHex = uidHex,
            chipName = layout.chipName,
            action = TagPasswordAction.REMOVE_PASSWORD
        )
    }

    private fun readFourPages(nfcA: NfcA, startPage: Int): ByteArray =
        nfcA.transceive(byteArrayOf(CMD_READ, (startPage and 0xFF).toByte()))

    private fun writePage(nfcA: NfcA, page: Int, data4: ByteArray) {
        require(data4.size == 4) { "NTAG page write requires exactly 4 bytes" }
        val cmd = byteArrayOf(
            CMD_WRITE,
            (page and 0xFF).toByte(),
            data4[0],
            data4[1],
            data4[2],
            data4[3]
        )
        nfcA.transceive(cmd)
    }
}
