package com.example.starup.domain

import java.security.MessageDigest

object Fairness {
    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(16)
    }

    fun roundHash(seed: Long, result: String): String = sha256("$seed|$result")
}
