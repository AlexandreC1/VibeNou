package com.vibenou.core.chat

import kotlin.random.Random

fun newId(): String {
    val bytes = Random.nextBytes(16)
    bytes[6] = ((bytes[6].toInt() and 0x0f) or 0x40).toByte()
    bytes[8] = ((bytes[8].toInt() and 0x3f) or 0x80).toByte()
    val hex = bytes.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    return listOf(0 to 8, 8 to 12, 12 to 16, 16 to 20, 20 to 32).joinToString("-") { (from, to) -> hex.substring(from, to) }
}
