package com.osakaresearch.spark.net

import com.osakaresearch.spark.compile.McuTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class UsbFlasherProtocolTest {

    @Test
    fun esp32S3FlashBeginHasFiveWordsAndRequiresSpiAttach() {
        assertTrue(UsbFlasher.needsSpiAttach(McuTarget.ESP32_S3))
        assertEquals(8, UsbFlasher.buildSpiAttachPayload().size)
        assertTrue(UsbFlasher.buildSpiAttachPayload().all { it == 0.toByte() })

        val payload = UsbFlasher.buildFlashBeginPayload(
            target = McuTarget.ESP32_S3,
            eraseSize = 0x4000,
            numBlocks = 16,
            blockSize = 1024,
            offset = 0x10000,
        )
        assertEquals(20, payload.size)
        val buf = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x4000, buf.int)
        assertEquals(16, buf.int)
        assertEquals(1024, buf.int)
        assertEquals(0x10000, buf.int)
        assertEquals(0, buf.int)
    }

    @Test
    fun esp8266FlashBeginHasFourWordsAndSkipsSpiAttach() {
        assertFalse(UsbFlasher.needsSpiAttach(McuTarget.ESP8266_NODEMCU))
        val payload = UsbFlasher.buildFlashBeginPayload(
            target = McuTarget.ESP8266_NODEMCU,
            eraseSize = 0x2000,
            numBlocks = 8,
            blockSize = 1024,
            offset = 0x0,
        )
        assertEquals(16, payload.size)
    }

    @Test
    fun parseResponseStatusReadsFourByteEsp32S3RomStatus() {
        assertEquals(4, UsbFlasher.romStatusBytes(McuTarget.ESP32_S3))
        assertEquals(2, UsbFlasher.romStatusBytes(McuTarget.ESP8266_NODEMCU))

        // 8-byte header + 4-byte ESP32-S3 ROM status [status=1, err=0x05, 0, 0]
        val s3ErrorFrame = byteArrayOf(
            0x01, 0x02, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x01, 0x05, 0x00, 0x00,
        )
        assertEquals(1 to 0x05, UsbFlasher.parseResponseStatus(s3ErrorFrame, statusBytes = 4))

        // 8-byte header + 2-byte ESP8266 ROM status [status=1, err=0x07]
        val esp8266ErrorFrame = byteArrayOf(
            0x01, 0x02, 0x02, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x01, 0x07,
        )
        assertEquals(1 to 0x07, UsbFlasher.parseResponseStatus(esp8266ErrorFrame, statusBytes = 2))

        // SYNC auto-detect (statusBytes = 0) works for both 10-byte and 12-byte replies
        val s3SyncOk = byteArrayOf(
            0x01, 0x08, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
        )
        assertEquals(0 to 0, UsbFlasher.parseResponseStatus(s3SyncOk, statusBytes = 0))
    }
}
