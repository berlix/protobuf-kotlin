package pro.felixo.protobuf.wire

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import io.kotest.core.spec.style.StringSpec
import pro.felixo.protobuf.FieldNumber

class WireBufferTest : StringSpec({
    fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    fun WireBuffer.hex() = getBytes().joinToString(" ") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    "creates zero-length buffer by default" {
        val buffer = WireBuffer()
        assertThat(buffer.length).isEqualTo(0)
        assertThat(buffer.remaining).isEqualTo(0)
        assertThat(buffer.getBytes().size).isEqualTo(0)
    }

    "wraps given bytes" {
        val buffer = WireBuffer(bytes(1, 2, 3))
        assertThat(buffer.length).isEqualTo(3)
        assertThat(buffer.remaining).isEqualTo(3)
        assertThat(buffer.getBytes()).isEqualTo(bytes(1, 2, 3))
    }

    "wraps given bytes with offset and length" {
        val buffer = WireBuffer(bytes(1, 2, 3, 4, 5), 1, 3)
        assertThat(buffer.length).isEqualTo(3)
        assertThat(buffer.getBytes()).isEqualTo(bytes(2, 3, 4))
        assertThat(buffer.readBytes()).isEqualTo(bytes(2, 3, 4))
        assertThat(buffer.remaining).isEqualTo(0)
    }

    "rejects invalid offset or length" {
        assertFailure { WireBuffer(bytes(1, 2, 3), 4) }
        assertFailure { WireBuffer(bytes(1, 2, 3), -1) }
        assertFailure { WireBuffer(bytes(1, 2, 3), 1, 3) }
        assertFailure { WireBuffer(bytes(1, 2, 3), 0, -1) }
    }

    "writes fixed32 in little-endian order, including negative numbers" {
        fun encode(value: Int) = WireBuffer().apply { writeFixed32(value) }.hex()
        assertThat(encode(0)).isEqualTo("00 00 00 00")
        assertThat(encode(1)).isEqualTo("01 00 00 00")
        assertThat(encode(0x12345678)).isEqualTo("78 56 34 12")
        assertThat(encode(-1)).isEqualTo("ff ff ff ff")
        assertThat(encode(-2)).isEqualTo("fe ff ff ff")
        assertThat(encode(Int.MIN_VALUE)).isEqualTo("00 00 00 80")
        assertThat(encode(Int.MAX_VALUE)).isEqualTo("ff ff ff 7f")
    }

    "writes fixed64 in little-endian order, including negative numbers" {
        fun encode(value: Long) = WireBuffer().apply { writeFixed64(value) }.hex()
        assertThat(encode(0)).isEqualTo("00 00 00 00 00 00 00 00")
        assertThat(encode(0x0123456789ABCDEFL)).isEqualTo("ef cd ab 89 67 45 23 01")
        assertThat(encode(-1)).isEqualTo("ff ff ff ff ff ff ff ff")
        assertThat(encode(-2)).isEqualTo("fe ff ff ff ff ff ff ff")
        assertThat(encode(Long.MIN_VALUE)).isEqualTo("00 00 00 00 00 00 00 80")
        assertThat(encode(Long.MAX_VALUE)).isEqualTo("ff ff ff ff ff ff ff 7f")
    }

    "round-trips fixed32 and fixed64" {
        val ints = listOf(0, 1, -1, 255, -256, 0x7F, 0x80, Int.MIN_VALUE, Int.MAX_VALUE, 0x12345678)
        val longs = listOf(0L, 1L, -1L, -256L, Long.MIN_VALUE, Long.MAX_VALUE, 0x0123456789ABCDEFL)
        val buffer = WireBuffer()
        ints.forEach { buffer.writeFixed32(it) }
        longs.forEach { buffer.writeFixed64(it) }
        ints.forEach { assertThat(buffer.readFixed32()).isEqualTo(it) }
        longs.forEach { assertThat(buffer.readFixed64()).isEqualTo(it) }
        assertThat(buffer.remaining).isEqualTo(0)
    }

    "writes varints" {
        fun encode(value: Long) = WireBuffer().apply { writeVarInt(value) }.hex()
        fun encode(value: Int) = WireBuffer().apply { writeVarInt(value) }.hex()
        assertThat(encode(0)).isEqualTo("00")
        assertThat(encode(1)).isEqualTo("01")
        assertThat(encode(127)).isEqualTo("7f")
        assertThat(encode(128)).isEqualTo("80 01")
        assertThat(encode(150)).isEqualTo("96 01")
        assertThat(encode(Int.MAX_VALUE)).isEqualTo("ff ff ff ff 07")
        assertThat(encode(0L)).isEqualTo("00")
        assertThat(encode(150L)).isEqualTo("96 01")
        assertThat(encode(-1L)).isEqualTo("ff ff ff ff ff ff ff ff ff 01")
        assertThat(encode(Long.MIN_VALUE)).isEqualTo("80 80 80 80 80 80 80 80 80 01")
    }

    "writes negative int varints sign-extended to 10 bytes" {
        fun encode(value: Int) = WireBuffer().apply { writeVarInt(value) }.hex()
        assertThat(encode(-1)).isEqualTo("ff ff ff ff ff ff ff ff ff 01")
        assertThat(encode(Int.MIN_VALUE)).isEqualTo("80 80 80 80 f8 ff ff ff ff 01")
    }

    "writes tags as unsigned varints" {
        fun encode(tag: Tag) = WireBuffer().apply { writeTag(tag) }.hex()
        assertThat(encode(Tag.of(1, WireType.VarInt.value))).isEqualTo("08")
        assertThat(encode(Tag.of(16, WireType.Len.value))).isEqualTo("82 01")
        // field numbers >= 2^28 result in negative tag values, which must still be written as 5 bytes
        assertThat(encode(Tag.of(FieldNumber.MAX, WireType.VarInt.value))).isEqualTo("f8 ff ff ff 0f")
        assertThat(encode(Tag.of(FieldNumber.MAX, WireType.Fixed32.value))).isEqualTo("fd ff ff ff 0f")
    }

    "encodes and decodes field with maximum field number" {
        val buffer = WireBuffer()
        buffer.encodeField(Tag.of(FieldNumber.MAX, WireType.VarInt.value), WireValue.VarInt(7))
        assertThat(buffer.length).isEqualTo(6)
        var decoded: Pair<Int, Long>? = null
        buffer.decodeMessage { number, value -> decoded = number.value to (value as WireValue.VarInt).value }
        assertThat(decoded).isEqualTo(FieldNumber.MAX to 7L)
    }

    "round-trips varints" {
        val ints = listOf(0, 1, -1, 127, 128, -128, -256, 300, Int.MIN_VALUE, Int.MAX_VALUE, -123456789)
        val longs = listOf(0L, 1L, -1L, -256L, 1L shl 35, Long.MIN_VALUE, Long.MAX_VALUE, -1234567890123L)
        val buffer = WireBuffer()
        ints.forEach { buffer.writeVarInt(it) }
        longs.forEach { buffer.writeVarInt(it) }
        ints.forEach { assertThat(buffer.readVarIntAsInt()).isEqualTo(it) }
        longs.forEach { assertThat(buffer.readVarIntAsLong()).isEqualTo(it) }
        assertThat(buffer.remaining).isEqualTo(0)
    }

    "reads 10-byte sign-extended varint as int" {
        // Negative int32 values are encoded as 10-byte varints by protobuf (sign-extended to 64 bits).
        val values = listOf(-1, -2, -128, -256, -123456789, Int.MIN_VALUE)
        val buffer = WireBuffer()
        values.forEach { buffer.writeVarInt(it.toLong()) }
        values.forEach { assertThat(buffer.readVarIntAsInt()).isEqualTo(it) }
        assertThat(buffer.remaining).isEqualTo(0)
    }

    "reads varint as int by truncating to lower 32 bits" {
        val buffer = WireBuffer()
        buffer.writeVarInt(0x1_0000_0005L)
        assertThat(buffer.readVarIntAsInt()).isEqualTo(5)
    }

    "rejects varint longer than 10 bytes" {
        val malformed = bytes(0x80, 0x80, 0x80, 0x80, 0x80, 0x80, 0x80, 0x80, 0x80, 0x80, 0x01)
        assertFailure { WireBuffer(malformed).readVarIntAsLong() }
        assertFailure { WireBuffer(malformed).readVarIntAsInt() }
    }

    "rejects reading past the end of the buffer" {
        assertFailure { WireBuffer().readFixed32() }
        assertFailure { WireBuffer(bytes(1, 2, 3)).readFixed32() }
        assertFailure { WireBuffer(bytes(0x80)).readVarIntAsInt() }
    }

    "rejects reading past the end of a sub-buffer" {
        val buffer = WireBuffer(bytes(0x01, 0x80, 0x01))
        val sub = buffer.readLengthDelimited()
        assertThat(sub.remaining).isEqualTo(1)
        // the varint continues into the parent's bytes, which must not be read
        assertFailure { sub.readVarIntAsInt() }
    }

    "reads length-delimited sub-buffer" {
        val buffer = WireBuffer(bytes(0x02, 0x0A, 0x0B, 0x0C))
        val sub = buffer.readLengthDelimited()
        assertThat(sub.length).isEqualTo(2)
        assertThat(sub.getBytes()).isEqualTo(bytes(0x0A, 0x0B))
        assertThat(buffer.remaining).isEqualTo(1)
        assertThat(sub.readBytes()).isEqualTo(bytes(0x0A, 0x0B))
        assertThat(buffer.readBytes()).isEqualTo(bytes(0x0C))
    }

    "rejects length-delimited value with length exceeding remaining bytes" {
        assertFailure { WireBuffer(bytes(0x05, 0x01, 0x02)).readLengthDelimited() }
    }

    "rejects length-delimited value with negative length" {
        val buffer = WireBuffer()
        buffer.writeVarInt(-1L)
        assertFailure { buffer.readLengthDelimited() }
    }

    "writeAndConsume copies remaining bytes of sub-buffer" {
        val parent = WireBuffer(bytes(0x00, 0x02, 0x0A, 0x0B, 0x01, 0x0C))
        parent.readVarIntAsInt()
        val lenValue = parent.readLengthDelimited()

        val output = WireBuffer()
        output.writeAndConsume(lenValue)
        assertThat(output.getBytes()).isEqualTo(bytes(0x0A, 0x0B))
        assertThat(lenValue.remaining).isEqualTo(0)
    }

    "writeAndConsume copies only unread bytes" {
        val partial = WireBuffer(bytes(0x01, 0x02, 0x03, 0x04))
        partial.readVarIntAsInt()
        partial.readVarIntAsInt()

        val output = WireBuffer()
        output.writeAndConsume(partial)
        assertThat(output.getBytes()).isEqualTo(bytes(0x03, 0x04))
        assertThat(partial.remaining).isEqualTo(0)
    }

    "concatenates multiple sub-buffers" {
        val input = WireBuffer(bytes(0x02, 0x0A, 0x0B, 0x01, 0x0C))
        val first = input.readLengthDelimited()
        val second = input.readLengthDelimited()
        val output = WireBuffer()
        output.writeAndConsume(first)
        output.writeAndConsume(second)
        assertThat(output.getBytes()).isEqualTo(bytes(0x0A, 0x0B, 0x0C))
    }

    "writing to sub-buffer does not modify parent" {
        val parentBytes = bytes(0x01, 0x0A, 0x0B, 0x0C)
        val parent = WireBuffer(parentBytes)
        val sub = parent.readLengthDelimited()
        sub.writeByte(0x7F)
        assertThat(sub.getBytes()).isEqualTo(bytes(0x0A, 0x7F))
        assertThat(sub.readBytes()).isEqualTo(bytes(0x0A, 0x7F))
        assertThat(parent.readBytes()).isEqualTo(bytes(0x0B, 0x0C))
        assertThat(parentBytes).isEqualTo(bytes(0x01, 0x0A, 0x0B, 0x0C))
    }

    "writing to buffer does not modify wrapped array" {
        val array = bytes(0x01, 0x02, 0x03, 0x04)
        val buffer = WireBuffer(array, 0, 2)
        buffer.writeByte(0x7F)
        assertThat(buffer.getBytes()).isEqualTo(bytes(0x01, 0x02, 0x7F))
        assertThat(array).isEqualTo(bytes(0x01, 0x02, 0x03, 0x04))
    }

    "grows when writing beyond initial capacity" {
        val buffer = WireBuffer()
        val data = ByteArray(1000) { it.toByte() }
        data.forEach { buffer.writeByte(it) }
        buffer.write(data)
        assertThat(buffer.length).isEqualTo(2000)
        assertThat(buffer.getBytes()).isEqualTo(data + data)
    }

    "keeps read position when growing" {
        val buffer = WireBuffer()
        buffer.writeFixed32(42)
        assertThat(buffer.readFixed32()).isEqualTo(42)
        repeat(100) { buffer.writeFixed32(it) }
        repeat(100) { assertThat(buffer.readFixed32()).isEqualTo(it) }
        assertThat(buffer.remaining).isEqualTo(0)
    }

    "encodes and decodes message fields" {
        val buffer = WireBuffer()
        buffer.encodeField(Tag.of(1, WireType.VarInt.value), WireValue.VarInt(-5))
        buffer.encodeField(Tag.of(2, WireType.Fixed64.value), WireValue.Fixed64(-6))
        buffer.encodeField(Tag.of(3, WireType.Len.value), WireValue.Len(WireBuffer(bytes(1, 2, 3))))
        buffer.encodeField(Tag.of(4, WireType.Fixed32.value), WireValue.Fixed32(-7))

        val decoded = mutableListOf<Pair<Int, Any>>()
        buffer.decodeMessage { number, value ->
            decoded += number.value to when (value) {
                is WireValue.VarInt -> value.value
                is WireValue.Fixed64 -> value.value
                is WireValue.Fixed32 -> value.value
                is WireValue.Len -> value.value.readBytes().toList()
            }
        }
        assertThat(decoded).isEqualTo(
            listOf(1 to -5L, 2 to -6L, 3 to listOf<Byte>(1, 2, 3), 4 to -7)
        )
    }

    "skips groups, including nested groups and their contents, when decoding messages" {
        val buffer = WireBuffer()
        buffer.encodeField(Tag.of(1, WireType.VarInt.value), WireValue.VarInt(1))
        buffer.writeTag(Tag.of(2, WireType.SGroup.value))
        buffer.encodeField(Tag.of(3, WireType.VarInt.value), WireValue.VarInt(3))
        buffer.writeTag(Tag.of(4, WireType.SGroup.value))
        buffer.encodeField(Tag.of(5, WireType.Len.value), WireValue.Len(WireBuffer(bytes(5))))
        buffer.writeTag(Tag.of(4, WireType.EGroup.value))
        buffer.encodeField(Tag.of(6, WireType.Fixed32.value), WireValue.Fixed32(6))
        buffer.writeTag(Tag.of(2, WireType.EGroup.value))
        buffer.encodeField(Tag.of(7, WireType.Fixed64.value), WireValue.Fixed64(7))

        val decoded = mutableListOf<Int>()
        buffer.decodeMessage { number, _ -> decoded += number.value }
        assertThat(decoded).isEqualTo(listOf(1, 7))
    }

    "fails to decode message with unterminated group" {
        val buffer = WireBuffer()
        buffer.writeTag(Tag.of(2, WireType.SGroup.value))
        buffer.encodeField(Tag.of(3, WireType.VarInt.value), WireValue.VarInt(3))
        assertFailure { buffer.decodeMessage { _, _ -> } }
    }

    "fails to decode message with group end tag that does not match start tag" {
        val buffer = WireBuffer()
        buffer.writeTag(Tag.of(2, WireType.SGroup.value))
        buffer.writeTag(Tag.of(3, WireType.EGroup.value))
        assertFailure { buffer.decodeMessage { _, _ -> } }
    }

    "fails to decode message with group end tag without start tag" {
        val buffer = WireBuffer()
        buffer.encodeField(Tag.of(1, WireType.VarInt.value), WireValue.VarInt(1))
        buffer.writeTag(Tag.of(2, WireType.EGroup.value))
        assertFailure { buffer.decodeMessage { _, _ -> } }
    }

    "decodes values of each wire type" {
        val buffer = WireBuffer()
        buffer.encodeValue(WireValue.VarInt(300))
        buffer.encodeValue(WireValue.Fixed32(1))
        buffer.encodeValue(WireValue.Fixed64(2))
        buffer.encodeValue(WireValue.Len(WireBuffer(bytes(9))))
        assertThat((buffer.decodeValue(WireType.VarInt) as WireValue.VarInt).value).isEqualTo(300L)
        assertThat((buffer.decodeValue(WireType.Fixed32) as WireValue.Fixed32).value).isEqualTo(1)
        assertThat((buffer.decodeValue(WireType.Fixed64) as WireValue.Fixed64).value).isEqualTo(2L)
        assertThat((buffer.decodeValue(WireType.Len) as WireValue.Len).value.readBytes()).isEqualTo(bytes(9))
        assertThat(buffer.decodeValue(WireType.VarInt) == null).isTrue()
        assertFailure { WireBuffer(bytes(0)).decodeValue(WireType.SGroup) }
    }

    "zig-zag encodes and decodes sint32" {
        assertThat(0.encodeSInt32()).isEqualTo(0)
        assertThat((-1).encodeSInt32()).isEqualTo(1)
        assertThat(1.encodeSInt32()).isEqualTo(2)
        assertThat((-2).encodeSInt32()).isEqualTo(3)
        assertThat(Int.MAX_VALUE.encodeSInt32()).isEqualTo(-2)
        assertThat(Int.MIN_VALUE.encodeSInt32()).isEqualTo(-1)
        listOf(0, 1, -1, 1234, -1234, Int.MAX_VALUE, Int.MIN_VALUE).forEach {
            assertThat(it.encodeSInt32().decodeSInt32()).isEqualTo(it)
        }
    }

    "zig-zag encodes and decodes sint64" {
        assertThat(0L.encodeSInt64()).isEqualTo(0L)
        assertThat((-1L).encodeSInt64()).isEqualTo(1L)
        assertThat(1L.encodeSInt64()).isEqualTo(2L)
        assertThat(Long.MAX_VALUE.encodeSInt64()).isEqualTo(-2L)
        assertThat(Long.MIN_VALUE.encodeSInt64()).isEqualTo(-1L)
        listOf(0L, 1L, -1L, 1234L, -1234L, Long.MAX_VALUE, Long.MIN_VALUE).forEach {
            assertThat(it.encodeSInt64().decodeSInt64()).isEqualTo(it)
        }
    }
})
