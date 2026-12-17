package com.pawbytes.tracker.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test
    fun plainFieldsAreLeftAlone() {
        assertEquals("abc", Csv.field("abc"))
        assertEquals("123", Csv.field(123L))
        assertEquals("", Csv.field(null))
    }

    @Test
    fun specialFieldsAreQuoted() {
        assertEquals("\"Home, sweet home\"", Csv.field("Home, sweet home"))
        assertEquals("\"Say \"\"hi\"\"\"", Csv.field("Say \"hi\""))
        assertEquals("\"two\nlines\"", Csv.field("two\nlines"))
        assertEquals("\" padded \"", Csv.field(" padded "))
    }

    @Test
    fun buildUsesCrlfRows() {
        val csv = Csv.build(listOf("a", "b"), listOf(listOf(1, "x,y"), listOf(2, "z")))
        assertEquals("a,b\r\n1,\"x,y\"\r\n2,z\r\n", csv)
    }
}
