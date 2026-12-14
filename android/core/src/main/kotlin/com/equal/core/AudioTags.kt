package com.equal.core

import java.nio.charset.Charset

/** Title/artist/album/track/year read from a local audio file. No MediaMetadataRetriever, no network. */
data class TrackTags(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val track: String? = null,
    val year: String? = null,
)

/**
 * A small ID3v1 and ID3v2 text-frame reader, adapted from FPlay for Android's `MetadataExtractor`
 * (BSD-2-Clause, Carlos Rafael Gimenes das Neves; see THIRD_PARTY_NOTICES.md). FPlay reads ID3 without
 * `MediaMetadataRetriever`; Equal uses it to label locally opened tracks without asking the platform to decode
 * the whole file. Only the common text frames are kept; binary frames and unsynchronisation padding are skipped.
 */
object AudioTags {
    private val LATIN1: Charset = Charset.forName("ISO-8859-1")

    fun read(bytes: ByteArray): TrackTags {
        val v2 = if (bytes.size >= 10 && bytes[0].toInt() == 0x49 && bytes[1].toInt() == 0x44 && bytes[2].toInt() == 0x33)
            readId3v2(bytes) else TrackTags()
        val v1 = if (bytes.size >= 128) readId3v1(bytes.copyOfRange(bytes.size - 128, bytes.size)) else TrackTags()
        return TrackTags(
            v2.title ?: v1.title,
            v2.artist ?: v1.artist,
            v2.album ?: v1.album,
            v2.track ?: v1.track,
            v2.year ?: v1.year,
        )
    }

    private fun readId3v2(bytes: ByteArray): TrackTags {
        val version = bytes[3].toInt() and 0xff
        val unsynchronised = bytes[5].toInt() and 0x80 != 0
        var size = syncSafe(bytes, 6).coerceAtMost(bytes.size - 10)
        val body = bytes.copyOfRange(10, 10 + size)
        val data = if (unsynchronised) unsynchronise(body) else body
        size = data.size
        var pos = 0
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var track: String? = null
        var year: String? = null
        while (pos + (if (version == 2) 6 else 10) <= size) {
            val id: String
            val frameSize: Int
            val header: Int
            if (version == 2) {
                id = String(data, pos, 3, LATIN1)
                frameSize = ((data[pos + 3].toInt() and 0xff) shl 16) or
                    ((data[pos + 4].toInt() and 0xff) shl 8) or (data[pos + 5].toInt() and 0xff)
                header = 6
            } else {
                id = String(data, pos, 4, LATIN1)
                frameSize = if (version == 4) syncSafe(data, pos + 4) else beInt(data, pos + 4)
                header = 10
            }
            pos += header
            if (frameSize <= 0 || pos + frameSize > size) break
            val frame = data.copyOfRange(pos, pos + frameSize)
            pos += frameSize
            if (id[0] != 'T') continue // only text frames
            val text = decodeText(frame) ?: continue
            when (id) {
                "TIT2", "TT2" -> title = text
                "TPE1", "TP1" -> artist = text
                "TALB", "TAL" -> album = text
                "TRCK", "TRK" -> track = text
                "TYER", "TYE", "TDRC" -> year = text.take(4)
            }
        }
        return TrackTags(title, artist, album, track, year)
    }

    private fun readId3v1(tag: ByteArray): TrackTags {
        if (tag[0].toInt() != 0x54 || tag[1].toInt() != 0x41 || tag[2].toInt() != 0x47) return TrackTags()
        fun field(from: Int, to: Int) = String(tag, from, to - from, LATIN1).trim('\u0000', ' ').takeIf { it.isNotBlank() }
        val hasTrack = tag[125].toInt() == 0 && tag[126].toInt() != 0
        return TrackTags(
            field(3, 33),
            field(33, 63),
            field(63, 93),
            if (hasTrack) tag[126].toInt().and(0xff).toString() else null,
            field(93, 97),
        )
    }

    /** ID3v2 text encoding byte followed by payload; 1 has a UTF-16 BOM which the decoder handles. */
    private fun decodeText(frame: ByteArray): String? {
        if (frame.isEmpty()) return null
        val encoding = frame[0].toInt() and 0xff
        val body = frame.copyOfRange(1, frame.size)
        val charset = when (encoding) {
            0 -> LATIN1
            3 -> Charset.forName("UTF-8")
            1, 2 -> Charset.forName("UTF-16")
            else -> return null
        }
        return String(body, charset).trim('\u0000').takeIf { it.isNotBlank() }
    }

    private fun syncSafe(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0x7f) shl 21) or ((b[at + 1].toInt() and 0x7f) shl 14) or
            ((b[at + 2].toInt() and 0x7f) shl 7) or (b[at + 3].toInt() and 0x7f)

    private fun beInt(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xff) shl 24) or ((b[at + 1].toInt() and 0xff) shl 16) or
            ((b[at + 2].toInt() and 0xff) shl 8) or (b[at + 3].toInt() and 0xff)

    /** Remove the 0x00 inserted after each 0xFF by ID3v2 unsynchronisation. */
    private fun unsynchronise(input: ByteArray): ByteArray {
        val out = ByteArray(input.size)
        var n = 0
        var i = 0
        while (i < input.size) {
            out[n++] = input[i]
            val ff = input[i].toInt() and 0xff == 0xff
            i++
            if (ff && i < input.size && input[i].toInt() == 0) i++
        }
        return out.copyOf(n)
    }
}
