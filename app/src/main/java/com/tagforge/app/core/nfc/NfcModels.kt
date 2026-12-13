package com.tagforge.app.core.nfc

import android.nfc.NdefMessage
import com.tagforge.app.core.settings.AppLanguage
import kotlinx.serialization.Serializable

enum class NfcHardwareState {
    AVAILABLE_ENABLED,
    AVAILABLE_DISABLED,
    NOT_SUPPORTED
}

@Serializable
data class UidAnalysis(
    val uidHex: String,
    val rawByteLength: Int,
    val isRandomUid: Boolean,
    val isStableForTriggers: Boolean,
    val manufacturer: String,
    val explanation: String
)

@Serializable
data class ChipInfo(
    val displayName: String,
    val family: String,
    val technologies: List<String>,
    val atqaHex: String? = null,
    val sakHex: String? = null,
    val detectedUserMemoryBytes: Int = 0
)

@Serializable
data class NfcMemoryInfo(
    val usedBytes: Int,
    val maxNdefBytes: Int,
    val totalUserBytes: Int,
    val isWritable: Boolean,
    val canMakeReadOnly: Boolean,
    val isNdefFormatted: Boolean,
    val ndefType: String? = null
)

@Serializable
data class ParsedNdefRecord(
    val index: Int,
    val kind: String,
    val title: String,
    val summary: String,
    val details: Map<String, String> = emptyMap(),
    val secretValue: String? = null,
    val sizeBytes: Int = 0
)

data class ScannedTagInfo(
    val historyId: Long? = null,
    val uid: UidAnalysis,
    val chip: ChipInfo,
    val memory: NfcMemoryInfo,
    val records: List<ParsedNdefRecord>,
    val scannedAtEpochMs: Long = System.currentTimeMillis(),
    val customLabel: String? = null
) {
    val ndefSummary: String
        get() = when {
            records.isEmpty() -> if (memory.isNdefFormatted) "Пустая NDEF-метка" else "Нет NDEF-данных"
            records.size == 1 -> "${records.first().title}: ${records.first().summary}"
            else -> "${records.size} NDEF-записей (${records.first().title})"
        }
}

enum class WriteOrigin {
    WRITER,
    SCENARIO
}

data class TagWriteRequest(
    val label: String,
    val ndefMessage: NdefMessage,
    val estimatedTotalBytes: Int,
    val lockReadOnly: Boolean = false,
    val protectPassword: String? = null,
    val verifyAfterWrite: Boolean = true,
    val origin: WriteOrigin = WriteOrigin.WRITER
)

enum class TagEraseMode(
    val title: String,
    val titleEn: String,
    val shortLabel: String,
    val subtitle: String,
    val subtitleEn: String
) {
    FAST_NDEF(
        title = "Быстрая очистка (NDEF)",
        titleEn = "Fast Clear (NDEF)",
        shortLabel = "Быстрая NDEF",
        subtitle = "Мгновенно очищает NDEF-записи на любой перезаписываемой метке",
        subtitleEn = "Instantly clears NDEF records on any writable NFC tag"
    ),
    ZERO_FILL(
        title = "Полное затирание нулями",
        titleEn = "Full Zero-Fill Wipe",
        shortLabel = "Затирание нулями",
        subtitle = "Перезаписывает нулями всю пользовательскую память NTAG / Ultralight (надёжно стирает старые пароли Wi-Fi и контакты)",
        subtitleEn = "Zeroes all NTAG / Ultralight user memory pages so old Wi-Fi passwords and contacts cannot be recovered"
    );

    fun localizedTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) titleEn else title

    fun localizedSubtitle(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) subtitleEn else subtitle
}

data class TagEraseRequest(
    val mode: TagEraseMode,
    val targetHint: String? = null
)

enum class TagPasswordAction {
    SET_PASSWORD,
    REMOVE_PASSWORD
}

data class TagPasswordRequest(
    val action: TagPasswordAction,
    val password: String,
    val targetHint: String? = null
)

sealed interface NfcSessionMode {
    data object Inspect : NfcSessionMode
    data class Write(val request: TagWriteRequest) : NfcSessionMode
    data class Erase(val request: TagEraseRequest) : NfcSessionMode
    data class Password(val request: TagPasswordRequest) : NfcSessionMode
}

sealed interface TagWriteOutcome {
    data class Success(
        val uidHex: String,
        val chipName: String,
        val writtenBytes: Int,
        val verified: Boolean,
        val lockedReadOnly: Boolean,
        val passwordProtected: Boolean = false,
        val passwordNote: String? = null
    ) : TagWriteOutcome

    data class TagTooSmall(
        val requiredBytes: Int,
        val availableBytes: Int,
        val chipName: String
    ) : TagWriteOutcome

    data class TagReadOnly(val chipName: String) : TagWriteOutcome
    data class UnsupportedTag(val reason: String) : TagWriteOutcome
    data class Error(val message: String) : TagWriteOutcome
}

sealed interface TagEraseOutcome {
    data class Success(
        val uidHex: String,
        val chipName: String,
        val modeUsed: TagEraseMode,
        val wipedPages: Int = 0,
        val wipedBytes: Int = 0,
        val fellBackToFastNdef: Boolean = false
    ) : TagEraseOutcome

    data class TagReadOnly(val chipName: String) : TagEraseOutcome
    data class UnsupportedTag(val reason: String) : TagEraseOutcome
    data class Error(val message: String) : TagEraseOutcome
}

sealed interface TagPasswordOutcome {
    data class Success(
        val uidHex: String,
        val chipName: String,
        val action: TagPasswordAction
    ) : TagPasswordOutcome

    data class WrongPassword(val chipName: String) : TagPasswordOutcome
    data class AlreadyProtected(val chipName: String) : TagPasswordOutcome
    data class NotProtected(val chipName: String) : TagPasswordOutcome
    data class TagReadOnly(val chipName: String) : TagPasswordOutcome
    data class UnsupportedTag(val reason: String) : TagPasswordOutcome
    data class Error(val message: String) : TagPasswordOutcome
}
