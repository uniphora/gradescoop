package com.uniphora.gradescoop.data.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrParserTest {
    @Test
    fun parsesCourseCodesCreditsAndGrades() {
        val text = """
            COMP1117 Computer Programming 6.0 A
            MATH1013 University Mathematics 6 A-
            STAT 1600 Ideas 6.00 B+
            garbage line without a code
        """.trimIndent()
        val hits = TesseractTranscriptScanner.parseStatic(text)
        assertEquals(3, hits.size)
        assertEquals("COMP1117", hits[0].code)
        assertEquals("A", hits[0].letterGrade)
        assertEquals("MATH1013", hits[1].code)
        assertEquals("A-", hits[1].letterGrade)
        assertEquals("STAT1600", hits[2].code)
        assertTrue(hits[2].credits != null)
    }
}
