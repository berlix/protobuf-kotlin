package pro.felixo.protobuf.serialization.encoding

import pro.felixo.protobuf.wire.WireValue

internal fun <TField : FieldEncoding.Scalar<TDecoded>, TDecoded: Any> decodeLast(
    wireValues: List<WireValue>?,
    type: TField
): TDecoded? {
    var ret: TDecoded? = null
    wireValues?.forEach { v -> type.decode(v) { ret = it } }
    return ret
}
