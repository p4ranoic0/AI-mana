package com.henrrygarcia.aimana.desktop.cli

import java.io.File
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Test

/// Same fixture as the Swift `PolicyParityFixtureTests`: the two RenewalPolicy copies cannot drift apart.
class RenewalPolicyParityTest {
    @Test fun matchesSharedFixture() {
        val root = Json.parseToJsonElement(File("../../AImana/Fixtures/parity/renewal-policy.json").readText()).jsonObject
        assertEquals(Duration.ofSeconds(root.getValue("expirySkewSeconds").jsonPrimitive.long), RenewalPolicy.expirySkew)
        assertEquals(Duration.ofSeconds(root.getValue("cooldownSeconds").jsonPrimitive.long), RenewalPolicy.cooldown)
        val now = Instant.ofEpochSecond(1_800_000_000)
        for (item in root.getValue("cases").jsonArray.map { it.jsonObject }) {
            val expiresIn = item.getValue("expiresIn").jsonPrimitive.doubleOrNull
            val lastAttemptAgo = item.getValue("lastAttemptAgo").jsonPrimitive.doubleOrNull
            val decision = RenewalPolicy.shouldAttempt(
                expiresAt = expiresIn?.let { now.plusSeconds(it.toLong()) },
                lastAttempt = lastAttemptAgo?.let { now.minusSeconds(it.toLong()) },
                now = now,
            )
            assertEquals(item.getValue("name").jsonPrimitive.content, item.getValue("attempt").jsonPrimitive.booleanOrNull, decision)
        }
    }
}
