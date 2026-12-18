package com.vault.passmanager.crypto

import java.security.SecureRandom

object PasswordGenerator {
    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"
    private const val SYMBOLS = "!@#$%^&*()-_=+[]{};:,.<>?"

    private val random = SecureRandom()

    fun generate(
        length: Int = 16,
        useUpper: Boolean = true,
        useLower: Boolean = true,
        useDigits: Boolean = true,
        useSymbols: Boolean = true,
    ): String {
        val pools = mutableListOf<String>()
        if (useUpper) pools.add(UPPER)
        if (useLower) pools.add(LOWER)
        if (useDigits) pools.add(DIGITS)
        if (useSymbols) pools.add(SYMBOLS)
        if (pools.isEmpty()) pools.add(LOWER)

        val combined = pools.joinToString("")
        val chars = CharArray(length.coerceIn(6, 64))

        // Ensure at least one character from each selected pool
        for (i in pools.indices) {
            if (i < chars.size) {
                val pool = pools[i]
                chars[i] = pool[random.nextInt(pool.length)]
            }
        }
        for (i in pools.size until chars.size) {
            chars[i] = combined[random.nextInt(combined.length)]
        }

        // Fisher-Yates shuffle
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun estimateStrength(password: String): Pair<Float, String> {
        if (password.isEmpty()) return 0f to "Empty"
        var score = 0
        if (password.length >= 8) score++
        if (password.length >= 12) score++
        if (password.length >= 16) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++

        return when {
            score <= 2 -> 0.25f to "Weak"
            score <= 3 -> 0.50f to "Fair"
            score <= 4 -> 0.75f to "Good"
            else -> 1.0f to "Strong"
        }
    }
}
