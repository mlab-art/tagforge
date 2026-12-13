package com.tagforge.app.core.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle

/**
 * Android Host Card Emulation (HCE) service emulating a Read-Only NFC Forum Type 4 NDEF Tag.
 *
 * Only responds positively when the user explicitly opens "Touch Share" in TagForge
 * ([HceSessionBus.currentNdefBytes] != null). Otherwise returns 6A 82 (File Not Found)
 * so it never interferes with Samsung Pay / Google Wallet / transit cards.
 */
class TagForgeHceService : HostApduService() {

    private val engine = NdefType4EmulationEngine()

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val ndefBytes = HceSessionBus.currentNdefBytes()
        val result = engine.processCommand(commandApdu, ndefBytes)
        when (result.signal) {
            NdefType4EmulationEngine.Signal.PEER_CONNECTED -> HceSessionBus.onPeerConnected()
            NdefType4EmulationEngine.Signal.TRANSFER_COMPLETE -> HceSessionBus.onTransferComplete()
            NdefType4EmulationEngine.Signal.NONE -> Unit
        }
        return result.responseApdu
    }

    override fun onDeactivated(reason: Int) {
        engine.resetSession()
        HceSessionBus.onPeerDisconnected()
    }
}
