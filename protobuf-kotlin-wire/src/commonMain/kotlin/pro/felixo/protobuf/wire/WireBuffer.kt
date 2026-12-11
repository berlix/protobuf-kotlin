package pro.felixo.protobuf.wire

/**
 * A buffer that can be used for both reading and writing the protobuf wire format. Writes always append to the end of
 * the buffer, while reads always consume from the current read position, which initially is at the beginning of the
 * buffer.
 */
@Suppress("MagicNumber")
public class WireBuffer(
    initialBytes: ByteArray? = null,
    offset: Int = 0,
    initialLength: Int = initialBytes?.let { it.size - offset } ?: 0
) {
    private var bytes: ByteArray = initialBytes ?: ByteArray(DEFAULT_INITIAL_BUFFER_SIZE)

    /**
     * Whether [bytes] may be referenced from elsewhere (i.e. it was passed in by the caller or is shared with a
     * parent buffer, see [readLengthDelimited]). If so, it is copied before the first write, so that writes never
     * modify memory that this buffer does not own.
     */
    private var isShared: Boolean = initialBytes != null

    /** Index in [bytes] of the first byte of this buffer. */
    private var start: Int = offset

    /** Index in [bytes] of the next byte to be read. */
    private var position: Int = offset

    /** Index in [bytes] after the last byte of this buffer. */
    private var end: Int = offset + initialLength

    init {
        require(offset >= 0) { "Offset must be non-negative, but was $offset" }
        require(initialLength >= 0) { "Length must be non-negative, but was $initialLength" }
        require(offset + initialLength <= bytes.size) {
            "Offset ($offset) plus length ($initialLength) exceeds array size (${bytes.size})"
        }
    }

    public val remaining: Int get() = end - position

    public val length: Int get() = end - start

    /**
     * Returns the raw varint: does not perform zigzag decoding. If the varint is longer than 32 bits (which is the
     * case for negative int32 values, which protobuf sign-extends to 64 bits), only the lower 32 bits are returned.
     */
    public fun readVarIntAsInt(): Int = readVarIntAsLong().toInt()

    /**
     * Returns the raw varint: does not perform zigzag decoding.
     */
    public fun readVarIntAsLong(): Long {
        var result = 0L
        var shift = 0
        while (shift < 64) {
            val byte = readByte()
            result = result or ((byte.toLong() and 0x7F) shl shift)
            if (byte >= 0)
                return result
            shift += 7
        }
        throw IllegalArgumentException("Malformed varint: longer than $MAX_VARINT_BYTES bytes")
    }

    public fun readFixed32(): Int =
        readByteAsInt() or (readByteAsInt() shl 8) or (readByteAsInt() shl 16) or (readByteAsInt() shl 24)

    public fun readFixed64(): Long =
        readByteAsLong() or (readByteAsLong() shl 8) or (readByteAsLong() shl 16) or
                (readByteAsLong() shl 24) or (readByteAsLong() shl 32) or (readByteAsLong() shl 40) or
                (readByteAsLong() shl 48) or (readByteAsLong() shl 56)

    /**
     * Reads a varint length followed by that many bytes, which are returned as a new [WireBuffer]. The returned buffer
     * shares memory with this buffer; writing to it causes it to copy its contents first.
     */
    public fun readLengthDelimited(): WireBuffer {
        val length = readVarIntAsLong()
        require(length >= 0) { "Length must be non-negative, but was $length" }
        require(length <= remaining) { "Length ($length) exceeds remaining bytes in buffer ($remaining)" }
        val ret = WireBuffer(bytes, position, length.toInt())
        isShared = true
        position += length.toInt()
        return ret
    }

    public fun readBytes(): ByteArray {
        val ret = bytes.copyOfRange(position, end)
        position = end
        return ret
    }

    private fun readByte(): Byte {
        require(position < end) { "Unexpected end of buffer" }
        return bytes[position++]
    }

    private fun readByteAsInt(): Int = readByte().toInt() and 0xFF
    private fun readByteAsLong(): Long = readByte().toLong() and 0xFF

    private fun ensureCapacity(numBytes: Int) {
        if (!isShared && end + numBytes <= bytes.size)
            return
        val required = length + numBytes
        check(required >= 0) { "Buffer size overflow" }
        val newSize = maxOf(DEFAULT_INITIAL_BUFFER_SIZE, required, required.takeHighestOneBit() shl 1)
        val newBuffer = ByteArray(newSize)
        bytes.copyInto(newBuffer, 0, start, end)
        bytes = newBuffer
        isShared = false
        position -= start
        end -= start
        start = 0
    }

    public fun getBytes(): ByteArray = bytes.copyOfRange(start, end)

    public fun writeFixed32(value: Int) {
        ensureCapacity(4)
        for (i in 0..3)
            bytes[end++] = (value shr i * 8).toByte()
    }

    public fun writeFixed64(value: Long) {
        ensureCapacity(8)
        for (i in 0..7)
            bytes[end++] = (value shr i * 8).toByte()
    }

    /**
     * Writes [value] as a varint the way protobuf writes int32 values: negative values are sign-extended to 64 bits and
     * therefore take up 10 bytes. To write an unsigned 32-bit value, use `writeVarInt(value.toUInt().toLong())`.
     *
     * [extraBytes] pads the varint with that many additional bytes (non-minimal encoding).
     */
    public fun writeVarInt(value: Int, extraBytes: Int = 0): Unit = writeVarInt(value.toLong(), extraBytes)

    /**
     * Writes [tag] as an unsigned 32-bit varint, as tags are always non-negative on the wire, even if [Tag.value] is
     * negative (which is the case for field numbers >= 2^28).
     *
     * [extraBytes] pads the varint with that many additional bytes (non-minimal encoding).
     */
    public fun writeTag(tag: Tag, extraBytes: Int = 0): Unit = writeVarInt(tag.value.toUInt().toLong(), extraBytes)

    public fun writeVarInt(value: Long, extraBytes: Int = 0) {
        val varIntLength = (63 - value.countLeadingZeroBits()) / 7 + extraBytes
        ensureCapacity(varIntLength + 1)
        var current: Long = value
        for (i in 0 until varIntLength) {
            bytes[end + i] = ((current and 0x7F) or 0x80).toByte()
            current = current ushr 7
        }
        bytes[end + varIntLength] = current.toByte()
        end += varIntLength + 1
    }

    public fun writeByte(value: Byte) {
        ensureCapacity(1)
        bytes[end++] = value
    }

    public fun write(value: ByteArray) {
        ensureCapacity(value.size)
        value.copyInto(bytes, end)
        end += value.size
    }

    /**
     * Appends the remaining (unread) bytes of [value] to this buffer and marks them as read in [value].
     */
    public fun writeAndConsume(value: WireBuffer) {
        val inputSize = value.remaining
        ensureCapacity(inputSize)
        value.bytes.copyInto(bytes, end, value.position, value.end)
        value.position = value.end
        end += inputSize
    }

    private companion object {
        private const val DEFAULT_INITIAL_BUFFER_SIZE = 32
        private const val MAX_VARINT_BYTES = 10
    }
}
