package pro.felixo.protobuf.serialization.encoding

import kotlinx.serialization.SerializationException
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.wire.WireValue
import pro.felixo.protobuf.wire.decodeMessage

internal fun <TField : FieldEncoding.Scalar<TDecoded>, TDecoded: Any> decodeLast(
    wireValues: List<WireValue>?,
    type: TField
): TDecoded? = readingWireData {
    var ret: TDecoded? = null
    wireValues?.forEach { v -> type.decode(v) { ret = it } }
    ret
}

/**
 * Signals that the input cannot be decoded, e.g. because it is malformed or does not match the schema.
 */
internal fun decodingError(message: String, cause: Throwable? = null): Nothing =
    throw SerializationException(message, cause)

/**
 * Runs [block], which reads wire data, and turns the [IllegalArgumentException]s thrown by the wire module for
 * malformed data into [SerializationException]s.
 */
@Suppress("RethrowCaughtException")
internal inline fun <T> readingWireData(block: () -> T): T = try {
    block()
} catch (e: SerializationException) {
    throw e
} catch (e: IllegalArgumentException) {
    decodingError("Malformed protobuf data: ${e.message}", e)
}

/**
 * Decodes this value, which must be length-delimited, as an embedded message.
 */
internal fun WireValue.decodeEmbeddedMessage(onValue: (FieldNumber, WireValue) -> Unit): Unit = readingWireData {
    val len = this as? WireValue.Len ?: decodingError("Cannot decode embedded message from $wireTypeName")
    len.value.decodeMessage(onValue)
}

internal val WireValue.wireTypeName: String get() = when (this) {
    is WireValue.VarInt -> "varint"
    is WireValue.Fixed32 -> "fixed32"
    is WireValue.Fixed64 -> "fixed64"
    is WireValue.Len -> "length-delimited value"
}

/*
 * Conversions of decoded 32-bit integers to narrower Kotlin types. Values are accepted if they fit into the type's bit
 * width, interpreted as either signed or unsigned, as the decoder cannot tell whether a signed (e.g. Byte) or unsigned
 * (e.g. UByte) Kotlin type is being decoded. Other values cannot have been encoded from the type, so they are rejected
 * instead of being silently truncated.
 */

internal fun Int.toByteOrFail(): Byte =
    if (this in Byte.MIN_VALUE..UByte.MAX_VALUE.toInt()) toByte()
    else decodingError("Value out of range for Byte: $this")

internal fun Int.toShortOrFail(): Short =
    if (this in Short.MIN_VALUE..UShort.MAX_VALUE.toInt()) toShort()
    else decodingError("Value out of range for Short: $this")

internal fun Int.toCharOrFail(): Char =
    if (this in Char.MIN_VALUE.code..Char.MAX_VALUE.code) toChar()
    else decodingError("Value out of range for Char: $this")
