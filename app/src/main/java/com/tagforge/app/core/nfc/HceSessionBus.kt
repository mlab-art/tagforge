package com.tagforge.app.core.nfc

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class HcePayloadKind {
    WIFI,
    VCARD,
    URL,
    TEXT,
    AAR,
    SMS,
    PHONE,
    GEO
}

data class HceShareSession(
    val label: String,
    val subtitle: String,
    val kind: HcePayloadKind,
    val ndefBytes: ByteArray,
    val wifiHasPassword: Boolean = false,
    val wifiMissingPassword: Boolean = false,
    val isPeerConnected: Boolean = false,
    val transferCount: Int = 0,
    val lastTransferredAtMs: Long? = null
) {
    val payloadByteCount: Int get() = ndefBytes.size
}

sealed interface HceTransferEvent {
    data class PeerConnected(val label: String, val kind: HcePayloadKind) : HceTransferEvent
    data class Transferred(
        val label: String,
        val subtitle: String,
        val kind: HcePayloadKind,
        val transferCount: Int,
        val timestampMs: Long = System.currentTimeMillis()
    ) : HceTransferEvent
}

/**
 * Process-wide reactive bridge between Compose UI / MainActivity and Android's HostApduService.
 * When [activeSession] is non-null, MainActivity suspends Reader Mode and promotes
 * [TagForgeHceService] as preferred HCE service so another phone can read the NDEF payload on touch.
 */
object HceSessionBus {

    private val _activeSession = MutableStateFlow<HceShareSession?>(null)
    val activeSession: StateFlow<HceShareSession?> = _activeSession.asStateFlow()

    private val _events = MutableSharedFlow<HceTransferEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HceTransferEvent> = _events.asSharedFlow()

    fun startSession(
        label: String,
        subtitle: String,
        kind: HcePayloadKind,
        ndefBytes: ByteArray,
        wifiHasPassword: Boolean = false,
        wifiMissingPassword: Boolean = false
    ) {
        _activeSession.value = HceShareSession(
            label = label,
            subtitle = subtitle,
            kind = kind,
            ndefBytes = ndefBytes.copyOf(),
            wifiHasPassword = wifiHasPassword,
            wifiMissingPassword = wifiMissingPassword
        )
    }

    fun stopSession() {
        _activeSession.value = null
    }

    fun currentNdefBytes(): ByteArray? = _activeSession.value?.ndefBytes

    fun onPeerConnected() {
        val current = _activeSession.value ?: return
        _activeSession.update { it?.copy(isPeerConnected = true) }
        _events.tryEmit(HceTransferEvent.PeerConnected(current.label, current.kind))
    }

    fun onTransferComplete() {
        val now = System.currentTimeMillis()
        var updated: HceShareSession? = null
        _activeSession.update { current ->
            if (current == null) null
            else current.copy(
                isPeerConnected = false,
                transferCount = current.transferCount + 1,
                lastTransferredAtMs = now
            ).also { updated = it }
        }
        updated?.let { session ->
            _events.tryEmit(
                HceTransferEvent.Transferred(
                    label = session.label,
                    subtitle = session.subtitle,
                    kind = session.kind,
                    transferCount = session.transferCount,
                    timestampMs = now
                )
            )
        }
    }

    fun onPeerDisconnected() {
        _activeSession.update { it?.copy(isPeerConnected = false) }
    }
}
