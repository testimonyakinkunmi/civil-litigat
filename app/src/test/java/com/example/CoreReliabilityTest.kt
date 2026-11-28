package com.example

import com.example.data.LawsCatalog
import com.example.data.PasswordHasher
import com.example.data.QuestionShuffler
import com.example.data.TopicBundle
import com.example.data.VerbatimQuiz
import com.example.multiplayer.AsyncChallengeCodec
import com.example.multiplayer.AsyncChallengePayload
import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class CoreReliabilityTest {

    @Test
    fun shuffleOptions_eliminatesOptionBBiasAndPreservesCorrectAnswer() {
        val original = VerbatimQuiz(
            scenario = "Which court has exclusive jurisdiction over admiralty matters?",
            options = listOf("High Court", "Federal High Court", "Customary Court", "Magistrate Court"),
            correctIndex = 1,
            verbatimCorrection = "Section 251(1)(g) CFRN 1999 vests exclusive admiralty jurisdiction in the Federal High Court."
        )
        val counts = IntArray(4)
        val rng = Random(42L)
        repeat(1000) {
            val shuffled = QuestionShuffler.shuffleOptions(original, rng)
            assertEquals("Federal High Court", shuffled.options[shuffled.correctIndex])
            counts[shuffled.correctIndex]++
        }
        // Every slot A, B, C, D should receive roughly 25% (~250 +/- 60)
        counts.forEach { c ->
            assertTrue("Expected balanced distribution across A-D, got ${counts.toList()}", c in 180..320)
        }
    }

    @Test
    fun seededMatchBuilder_isDeterministicAcrossDevices() {
        val quizzes = (1..20).map { i ->
            VerbatimQuiz(
                scenario = "Scenario $i",
                options = listOf("OptA $i", "Correct $i", "OptC $i", "OptD $i"),
                correctIndex = 1,
                verbatimCorrection = "Rule $i",
                weekName = "WEEK $i",
                courseCategory = "corporate"
            )
        }
        val topics = listOf(TopicBundle("WEEK 1", quizzes, "corporate"))
        val deviceA = QuestionShuffler.buildSeededMatchQuestions(topics, "corporate", 10, 987654L)
        val deviceB = QuestionShuffler.buildSeededMatchQuestions(topics, "corporate", 10, 987654L)
        assertEquals(deviceA, deviceB)
    }

    @Test
    fun asyncChallengeCodec_roundTripsAndDetectsTampering() {
        val payload = AsyncChallengePayload(
            courseCode = "corporate",
            seed = 123456L,
            questionCount = 15,
            challengerScore = 13,
            challengerSeconds = 195,
            challengerName = "Ada"
        )
        val code = AsyncChallengeCodec.encode(payload)
        val shareText = AsyncChallengeCodec.buildShareText(payload, code)

        val decoded = AsyncChallengeCodec.decode(shareText).getOrThrow()
        assertEquals("corporate", decoded.courseCode)
        assertEquals(123456L, decoded.seed)
        assertEquals(15, decoded.questionCount)
        assertEquals(13, decoded.challengerScore)
        assertEquals(195, decoded.challengerSeconds)
        assertEquals("ADA", decoded.challengerName)

        // Tamper score -> must fail checksum
        val tampered = code.replace("-13-", "-15-")
        assertTrue(AsyncChallengeCodec.decode(tampered).isFailure)
    }

    @Test
    fun passwordHasher_usesUniqueSaltsAndVerifiesCorrectly() {
        val salt1 = PasswordHasher.generateSaltBase64()
        val salt2 = PasswordHasher.generateSaltBase64()
        val hash1 = PasswordHasher.hashPassword("BarExam2026!", salt1)
        val hash2 = PasswordHasher.hashPassword("BarExam2026!", salt2)

        assertNotEquals("Salts must be unique per hash", salt1, salt2)
        assertNotEquals("Hashes with distinct salts must differ", hash1, hash2)
        assertTrue(PasswordHasher.verifyPassword("BarExam2026!", salt1, hash1))
        assertTrue(PasswordHasher.verifyPassword("BarExam2026!", salt2, hash2))
        assertFalse(PasswordHasher.verifyPassword("WrongPass123", salt1, hash1))
        assertFalse(PasswordHasher.verifyPassword("", salt1, hash1))
    }

    @Test
    fun lawsCatalog_hasTenEssentialLawsWithValidHttpsPortals() {
        assertEquals(10, LawsCatalog.essentialLaws.size)
        LawsCatalog.essentialLaws.forEach { law ->
            assertTrue("Expected valid HTTPS URL for ${law.id}: ${law.portalUrl}", LawsCatalog.isSafeHttpsUrl(law.portalUrl))
            assertTrue(law.title.isNotBlank())
            assertTrue(law.citation.isNotBlank())
        }
        assertFalse(LawsCatalog.isSafeHttpsUrl("http://insecure.example.com"))
        assertFalse(LawsCatalog.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(LawsCatalog.isSafeHttpsUrl("file:///etc/passwd"))
        assertFalse(LawsCatalog.isSafeHttpsUrl(""))
    }
}
