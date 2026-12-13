package com.tagforge.app.core.automation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Pure non-root Wake-on-LAN UDP Magic Packet builder and sender.
 * Packet format: 6 bytes of 0xFF followed by 16 repetitions of the 6-byte target MAC address (102 bytes).
 */
object WakeOnLanExecutor {

    fun parseMacBytes(macAddress: String): ByteArray? {
        val hexOnly = macAddress.uppercase().replace(Regex("[^0-9A-F]"), "")
        if (hexOnly.length != 12) return null
        return ByteArray(6) { idx ->
            hexOnly.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }

    fun buildMagicPacket(macAddress: String): ByteArray? {
        val macBytes = parseMacBytes(macAddress) ?: return null
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        for (rep in 0 until 16) {
            macBytes.copyInto(packet, destinationOffset = 6 + rep * 6)
        }
        return packet
    }

    suspend fun send(step: ActionStep.WakeOnLan): StepExecutionResult = withContext(Dispatchers.IO) {
        val magicPacket = buildMagicPacket(step.macAddress)
            ?: return@withContext StepExecutionResult(
                stepTitle = step.displayTitle,
                success = false,
                detail = "Некорректный MAC-адрес: ${step.macAddress}"
            )

        runCatching {
            val targetHost = step.broadcastIp.trim().ifBlank { "255.255.255.255" }
            val address = InetAddress.getByName(targetHost)
            val port = step.port.coerceIn(1, 65535)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val datagram = DatagramPacket(magicPacket, magicPacket.size, address, port)
                socket.send(datagram)
            }
            StepExecutionResult(
                stepTitle = step.displayTitle,
                success = true,
                detail = "Magic Packet (102 Б) отправлен на ${step.macAddress} ($targetHost:$port)"
            )
        }.getOrElse { error ->
            StepExecutionResult(
                stepTitle = step.displayTitle,
                success = false,
                detail = "Ошибка UDP: ${error.localizedMessage ?: "нет доступа к локальной сети"}"
            )
        }
    }
}
