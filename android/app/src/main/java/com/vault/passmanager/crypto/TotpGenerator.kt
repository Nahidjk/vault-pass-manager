package com.vault.passmanager.crypto

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpResult(
    val code: String,
    val remainingSeconds: Int,
    val periodSeconds: Int = 30,
)

object TotpGenerator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun generate(
        secretBase32: String,
        timestampSeconds: Long = System.currentTimeMillis() / 1000L,
        period: Int = 30,
        digits: Int = 6,
    ): TotpResult {
        val key = decodeBase32(secretBase32)
        if (key.isEmpty()) {
            return TotpResult(code = "------", remainingSeconds = period, periodSeconds = period)
        }

        val counter = timestampSeconds / period
        val remaining = (period - (timestampSeconds % period)).toInt()

        val msg = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(msg)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val modulo = 10.0.pow(digits).toInt()
        val otp = (binary % modulo).toString().padStart(digits, '0')
        return TotpResult(code = otp, remainingSeconds = remaining, periodSeconds = period)
    }

    internal fun decodeBase32(input: String): ByteArray {
        val cleaned = input.uppercase().replace(" ", "").replace("=", "")
        if (cleaned.isEmpty()) return ByteArray(0)

        val out = ArrayList<Byte>(cleaned.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0

        for (ch in cleaned) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
