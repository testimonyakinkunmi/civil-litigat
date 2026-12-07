package com.example.multiplayer

import java.util.Locale

data class AsyncChallengePayload(
    val courseCode: String,      // all, civil, corporate, property, ethics, criminal
    val seed: Long,
    val questionCount: Int,
    val challengerScore: Int,
    val challengerSeconds: Int,
    val challengerName: String
)

object AsyncChallengeCodec {

    private val courseToShort = mapOf(
        "all" to "ALL",
        "mixed" to "ALL",
        "civil" to "CIV",
        "corporate" to "CORP",
        "property" to "PROP",
        "ethics" to "ETH",
        "criminal" to "CRIM"
    )

    private val shortToCourse = mapOf(
        "ALL" to "all",
        "CIV" to "civil",
        "CORP" to "corporate",
        "PROP" to "property",
        "ETH" to "ethics",
        "CRIM" to "criminal"
    )

    fun encode(payload: AsyncChallengePayload): String {
        val shortCourse = courseToShort[payload.courseCode.lowercase(Locale.ROOT)] ?: "ALL"
        val cleanName = payload.challengerName
            .uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9]"), "")
            .take(10)
            .ifBlank { "COUNSEL" }
        val seed36 = (payload.seed and 0x7FFFFFFFL).toString(36).uppercase(Locale.ROOT)
        val count = payload.questionCount.coerceIn(5, 30)
        val score = payload.challengerScore.coerceIn(0, count)
        val secs = payload.challengerSeconds.coerceIn(1, 7200)

        val body = "LEX1-$shortCourse-$seed36-$count-$score-$secs-$cleanName"
        val crc = crc16Hex(body)
        return "$body-$crc"
    }

    fun decode(rawInput: String): Result<AsyncChallengePayload> {
        val normalized = rawInput.trim()
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.uppercase(Locale.ROOT).contains("LEX1-") }
            ?: rawInput.trim()

        val match = Regex("LEX1-[A-Z]+-[A-Z0-9]+-\\d+-\\d+-\\d+-[A-Z0-9]+-[A-F0-9]{4}", RegexOption.IGNORE_CASE)
            .find(normalized)
            ?: return Result.failure(IllegalArgumentException("Invalid challenge code format. Paste a code starting with LEX1-."))

        val code = match.value.uppercase(Locale.ROOT)
        val parts = code.split("-")
        if (parts.size != 8) {
            return Result.failure(IllegalArgumentException("Challenge code is incomplete."))
        }

        val body = parts.take(7).joinToString("-")
        val providedCrc = parts[7]
        val expectedCrc = crc16Hex(body)
        if (providedCrc != expectedCrc) {
            return Result.failure(IllegalArgumentException("Challenge code checksum mismatch. Please copy the full code again."))
        }

        val course = shortToCourse[parts[1]]
            ?: return Result.failure(IllegalArgumentException("Unknown course in challenge code."))
        val seed = parts[2].toLongOrNull(36)
            ?: return Result.failure(IllegalArgumentException("Invalid match seed."))
        val count = parts[3].toIntOrNull()?.coerceIn(5, 30)
            ?: return Result.failure(IllegalArgumentException("Invalid question count."))
        val score = parts[4].toIntOrNull()?.coerceIn(0, count)
            ?: return Result.failure(IllegalArgumentException("Invalid challenger score."))
        val secs = parts[5].toIntOrNull()?.coerceIn(1, 7200)
            ?: return Result.failure(IllegalArgumentException("Invalid duration."))
        val name = parts[6].ifBlank { "COUNSEL" }

        return Result.success(
            AsyncChallengePayload(
                courseCode = course,
                seed = seed,
                questionCount = count,
                challengerScore = score,
                challengerSeconds = secs,
                challengerName = name
            )
        )
    }

    fun buildShareText(payload: AsyncChallengePayload, code: String): String {
        val courseLabel = courseDisplayName(payload.courseCode)
        val accuracy = if (payload.questionCount > 0) (payload.challengerScore * 100) / payload.questionCount else 0
        return buildString {
            appendLine("Law School Primus Bar Challenge!")
            appendLine("${payload.challengerName} scored ${payload.challengerScore}/${payload.questionCount} ($accuracy%) in ${payload.challengerSeconds}s on $courseLabel.")
            appendLine("Think you know the law better? Open Law School Primus -> Arena -> Async Challenge and paste this code (100% offline, zero data needed):")
            appendLine()
            append(code)
        }
    }

    fun courseDisplayName(code: String): String = when (code.lowercase(Locale.ROOT)) {
        "civil" -> "Civil Litigation"
        "corporate" -> "Corporate Law"
        "property" -> "Property Law"
        "ethics" -> "Professional Ethics"
        "criminal" -> "Criminal Litigation"
        else -> "Mixed Bar (All 5)"
    }

    private fun crc16Hex(input: String): String {
        var crc = 0xFFFF
        for (b in input.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return String.format(Locale.US, "%04X", crc)
    }
}
