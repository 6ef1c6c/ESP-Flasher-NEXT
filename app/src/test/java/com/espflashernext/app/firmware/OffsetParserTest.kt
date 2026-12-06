package com.espflashernext.app.firmware

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OffsetParserTest {
    @Test
    fun readsOffsetFromCommonFirmwareNames() {
        assertEquals(0x1000L, OffsetParser.fromFilename("bootloader-0x1000.bin"))
        assertEquals(0x8000L, OffsetParser.fromFilename("partition-0x8000.bin"))
        assertEquals(0x10000L, OffsetParser.fromFilename("app_0X10000.bin"))
        assertEquals(0L, OffsetParser.fromFilename("firmware.bin"))
    }

    @Test
    fun parsesHexInput() {
        assertEquals(0x10000L, OffsetParser.parse("0x10000"))
        assertEquals(0x10000L, OffsetParser.parse("10000"))
        assertEquals(0xABCDL, OffsetParser.parse("0xabcd"))
        assertNull(OffsetParser.parse("0xZZ"))
        assertNull(OffsetParser.parse(""))
    }

    @Test
    fun formatsUppercaseHex() {
        assertEquals("0x10000", OffsetParser.format(0x10000L))
    }
}
