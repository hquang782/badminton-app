package com.devminton.club.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClubCodeTest {
    @Test fun typedCodesAreCleanedUp() {
        assertEquals("AB2CD3", normalizeCode(" ab2-c d3 "))
        assertEquals("AB2CD3", normalizeCode("AB2CD3"))
    }

    @Test fun impossibleCodesAreRefused() {
        listOf("", "AB2CD", "AB2CD34", "AB0CD3", "ABOCD3", "AB1CD3", "ABICD3", "ABLCD3").forEach { assertNull(it, normalizeCode(it)) }
    }

    @Test fun generatedCodesAreValidAndVary() {
        val codes = List(200) { newClubCode() }
        codes.forEach { assertEquals(it, normalizeCode(it)) }
        assertEquals(200, codes.toSet().size)
    }

    @Test fun textIsTrimmedAndCapped() {
        assertEquals("", cleanText("   "))
        assertEquals("An", cleanText(" An "))
        assertEquals(60, cleanText("x".repeat(80)).length)
    }
}
