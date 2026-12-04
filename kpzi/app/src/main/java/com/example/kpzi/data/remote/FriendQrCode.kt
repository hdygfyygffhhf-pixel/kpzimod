package com.example.kpzi.data.remote

import java.net.URI

internal object FriendQrCode {
    private val friendCode = Regex("[A-Z0-9]{6,12}")

    fun create(code: String): String = "kpzi://friend?code=${requireNotNull(parse(code))}"

    fun parse(raw: String): String? {
        val input = raw.trim()
        if (input.length !in 6..256) return null
        val value = if (input.contains("://")) {
            val uri = runCatching { URI(input) }.getOrNull() ?: return null
            if (!uri.scheme.equals("kpzi", true) || !uri.rawAuthority.equals("friend", true) ||
                uri.rawPath.orEmpty().isNotEmpty() || uri.rawFragment != null) return null
            val codes = uri.rawQuery.orEmpty().split('&').filter { it.startsWith("code=") }
            codes.singleOrNull()?.substringAfter('=') ?: return null
        } else input
        if (!value.all { it.isDigit() || it in 'A'..'Z' || it in 'a'..'z' || it == '-' || it == ' ' }) return null
        return FirestoreFriendsRepository.normalizeFriendCodeInput(value).takeIf(friendCode::matches)
    }
}
