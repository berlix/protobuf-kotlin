@file:OptIn(ExperimentalSerializationApi::class)

package pro.felixo.protobuf.serialization.generation.internal

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.serialization.ProtoNumber
import pro.felixo.protobuf.serialization.encoding.FieldEncoding
import pro.felixo.protobuf.wire.WireBuffer
import pro.felixo.protobuf.wire.WireValue

internal fun SerialDescriptor.isCompatibleWith(other: SerialDescriptor): Boolean =
    other === this || (
        kind == other.kind &&
            elementsCount == other.elementsCount &&
            (0 until elementsCount).all {
                getElementName(it) == other.getElementName(it) &&
                getElementDescriptor(it) == other.getElementDescriptor(it) &&
                getElementAnnotations(it) == other.getElementAnnotations(it)
            }
        )

internal val SerialDescriptor.actual: SerialDescriptor
    get() = actual(false)

private fun SerialDescriptor.actual(parentNullable: Boolean): SerialDescriptor =
    if (isInline)
        elementDescriptors.single().actual(parentNullable || isNullable)
    else if (parentNullable && !isNullable)
        this.nullable
    else
        this

internal fun TypeContext.fieldEncoder(
    type: FieldEncoding,
    number: FieldNumber,
    encodeZeroValue: Boolean
): (WireBuffer) -> Encoder = {
    type.encoder(serializersModule, number, it, encodeZeroValue || encodeZeroValues)
}

internal fun TypeContext.fieldDecoder(type: FieldEncoding): (List<WireValue>) -> Decoder = {
    type.decoder(serializersModule, it)
}

/**
 * The number given by a [ProtoNumber] annotation among these annotations, if any.
 */
internal fun List<Annotation>.protoNumber(): Int? = filterIsInstance<ProtoNumber>().firstOrNull()?.number

/**
 * Returns the field number given by a [ProtoNumber] annotation among [annotations], which is required to be present
 * and valid. [element] describes the annotated element in error messages.
 */
internal fun requireFieldNumber(annotations: List<Annotation>, element: () -> String): Int {
    val number = requireNotNull(annotations.protoNumber()) {
        "${element()} has no @ProtoNumber annotation. Proto numbers must be specified explicitly."
    }
    require(
        number in FieldNumber.MIN until FieldNumber.RESERVED_RANGE_START ||
            number in FieldNumber.RESERVED_RANGE_END..FieldNumber.MAX
    ) {
        "${element()} has invalid field number $number. Field numbers must be in the ranges " +
            "[${FieldNumber.MIN}, ${FieldNumber.RESERVED_RANGE_START}) and " +
            "[${FieldNumber.RESERVED_RANGE_END}, ${FieldNumber.MAX}]."
    }
    return number
}
