package com.devminton.club.data.cloud

import java.security.SecureRandom
import java.util.Random

/** Capitals and digits without the ones people mix up when reading a code aloud (0/O, 1/I/L). */
private const val CODE_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
private const val CODE_LENGTH = 6

/** Longest name, nickname, style, racket or club name; firestore.rules refuses more. */
const val MAX_TEXT = 60

fun newClubCode(random: Random = SecureRandom()): String =
    String(CharArray(CODE_LENGTH) { CODE_CHARS[random.nextInt(CODE_CHARS.length)] })

/** The code as stored, or null when [input] can't be one. */
fun normalizeCode(input: String): String? =
    input.filterNot { it.isWhitespace() || it == '-' }.uppercase()
        .takeIf { code -> code.length == CODE_LENGTH && code.all { it in CODE_CHARS } }

fun cleanText(input: String): String = input.trim().take(MAX_TEXT).trimEnd()
