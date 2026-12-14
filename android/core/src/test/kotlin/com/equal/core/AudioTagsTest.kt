package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AudioTagsTest {
    private fun frame(id: String, text: String, v2: Boolean = false): ByteArray {
        val payload = byteArrayOf(0) + text.toByteArray(Charsets.ISO_8859_1)
        val header = if (v2) byteArrayOf(
            id[0].code.toByte(), id[1].code.toByte(), id[2].code.toByte(),
            ((payload.size shr 16) and 0xff).toByte(),
            ((payload.size shr 8) and 0xff).toByte(),
            (payload.size and 0xff).toByte(),
        ) else byteArrayOf(
            id[0].code.toByte(), id[1].code.toByte(), id[2].code.toByte(), id[3].code.toByte(),
            ((payload.size shr 24) and 0xff).toByte(),
            ((payload.size shr 16) and 0xff).toByte(),
            ((payload.size shr 8) and 0xff).toByte(),
            (payload.size and 0xff).toByte(), 0, 0,
        )
        return header + payload
    }

    private fun id3v2(frames: List<ByteArray>, version: Int = 3): ByteArray {
        val body = frames.fold(byteArrayOf()) { a, b -> a + b }
        val size = body.size
        val header = byteArrayOf(
            0x49, 0x44, 0x33, version.toByte(), 0, 0,
            ((size shr 21) and 0x7f).toByte(), ((size shr 14) and 0x7f).toByte(),
            ((size shr 7) and 0x7f).toByte(), (size and 0x7f).toByte(),
        )
        return header + body
    }

    private fun id3v1(title: String, artist: String): ByteArray {
        val tag = ByteArray(128)
        "TAG".toByteArray().copyInto(tag, 0)
        title.toByteArray().copyInto(tag, 3)
        artist.toByteArray().copyInto(tag, 33)
        return tag
    }

    @Test fun `reads the common ID3v2 text frames`() {
        val bytes = id3v2(listOf(
            frame("TIT2", "A Title"),
            frame("TPE1", "An Artist"),
            frame("TALB", "An Album"),
            frame("TRCK", "3/12"),
            frame("TYER", "2026"),
        ))
        val tags = AudioTags.read(bytes)
        assertEquals("A Title", tags.title)
        assertEquals("An Artist", tags.artist)
        assertEquals("An Album", tags.album)
        assertEquals("3/12", tags.track)
        assertEquals("2026", tags.year)
    }

    @Test fun `v1 fills fields v2 left out`() {
        val tags = AudioTags.read(id3v2(listOf(frame("TIT2", "V2 Title"))) + id3v1("V1 Title", "V1 Artist"))
        assertEquals("V2 Title", tags.title)
        assertEquals("V1 Artist", tags.artist)
    }

    @Test fun `reads a plain ID3v1 tag and ignores a file without tags`() {
        val tags = AudioTags.read(id3v1("Old Song", "Old Band"))
        assertEquals("Old Song", tags.title)
        assertEquals("Old Band", tags.artist)
        val none = AudioTags.read(ByteArray(200) { 0 })
        assertNull(none.title)
        assertNull(none.artist)
    }
}
