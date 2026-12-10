@file:Suppress("MagicNumber")

package pro.felixo.protobuf.wire

import pro.felixo.protobuf.FieldNumber

public fun Int.encodeSInt32(): Int = (this shl 1) xor (this shr 31)
public fun Int.decodeSInt32(): Int = (this ushr 1) xor -(this and 1)

public fun Long.encodeSInt64(): Long = (this shl 1) xor (this shr 63)
public fun Long.decodeSInt64(): Long = (this ushr 1) xor -(this and 1)

/**
 * Reads the remaining bytes of this buffer as the fields of a message, calling [onValue] for each field in the order
 * in which they appear.
 *
 * Groups (a deprecated proto2 feature) are not supported: they are skipped, including all their contents.
 *
 * @throws IllegalArgumentException if the data is malformed.
 */
public fun WireBuffer.decodeMessage(onValue: (FieldNumber, WireValue) -> Unit) {
    while (remaining > 0) {
        val tag = Tag(readVarIntAsInt())
        when (tag.wireType) {
            WireType.VarInt -> onValue(tag.fieldNumber, WireValue.VarInt(readVarIntAsLong()))
            WireType.Fixed64 -> onValue(tag.fieldNumber, WireValue.Fixed64(readFixed64()))
            WireType.Len -> onValue(tag.fieldNumber, WireValue.Len(readLengthDelimited()))
            WireType.Fixed32 -> onValue(tag.fieldNumber, WireValue.Fixed32(readFixed32()))
            WireType.SGroup -> skipGroup(tag.fieldNumber)
            WireType.EGroup -> throw IllegalArgumentException("Unexpected end of group ${tag.fieldNumber}")
        }
    }
}

/**
 * Skips the contents of a group that was started with field number [fieldNumber], up to and including its end tag.
 * Nested groups are tracked with an explicit stack, so that deeply nested input cannot overflow the call stack.
 */
private fun WireBuffer.skipGroup(fieldNumber: FieldNumber) {
    val openGroups = ArrayDeque(listOf(fieldNumber))
    while (openGroups.isNotEmpty()) {
        require(remaining > 0) { "Unterminated group ${openGroups.last()}" }
        val tag = Tag(readVarIntAsInt())
        when (tag.wireType) {
            WireType.VarInt -> readVarIntAsLong()
            WireType.Fixed64 -> readFixed64()
            WireType.Len -> readLengthDelimited()
            WireType.Fixed32 -> readFixed32()
            WireType.SGroup -> openGroups.addLast(tag.fieldNumber)
            WireType.EGroup -> require(openGroups.removeLast() == tag.fieldNumber) {
                "Group end ${tag.fieldNumber} does not match group start"
            }
        }
    }
}

/**
 * Reads a single value of the given [wireType], or returns `null` if there are no remaining bytes (e.g. at the end of
 * a packed repeated field).
 *
 * @throws IllegalArgumentException if the data is malformed or [wireType] is a group wire type.
 */
public fun WireBuffer.decodeValue(wireType: WireType): WireValue? = if (remaining == 0)
    null
else when (wireType) {
    WireType.VarInt -> WireValue.VarInt(readVarIntAsLong())
    WireType.Fixed64 -> WireValue.Fixed64(readFixed64())
    WireType.Len -> WireValue.Len(readLengthDelimited())
    WireType.Fixed32 -> WireValue.Fixed32(readFixed32())
    WireType.SGroup, WireType.EGroup -> throw IllegalArgumentException("Cannot decode SGroup or EGroup as a value")
}

public fun WireBuffer.encodeField(tag: Tag, value: WireValue) {
    writeTag(tag)
    encodeValue(value)
}

public fun WireBuffer.encodeValue(value: WireValue) {
    when (value) {
        is WireValue.VarInt -> writeVarInt(value.value)
        is WireValue.Fixed64 -> writeFixed64(value.value)
        is WireValue.Len -> {
            writeVarInt(value.value.remaining)
            writeAndConsume(value.value)
        }
        is WireValue.Fixed32 -> writeFixed32(value.value)
    }
}
