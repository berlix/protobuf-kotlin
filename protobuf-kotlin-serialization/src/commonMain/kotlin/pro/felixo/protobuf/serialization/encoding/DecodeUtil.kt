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
