@file:OptIn(ExperimentalSerializationApi::class)

package pro.felixo.protobuf.serialization.generation.internal

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.Identifier
import pro.felixo.protobuf.serialization.Enum
import pro.felixo.protobuf.serialization.ProtoDefaultEnumValue
import pro.felixo.protobuf.serialization.encoding.FieldEncoding
import pro.felixo.protobuf.serialization.util.requireNoDuplicates
import pro.felixo.protobuf.serialization.util.simpleTypeName

internal fun TypeContext.enum(descriptor: SerialDescriptor): FieldEncoding.EnumReference =
    putOrGetEnum(descriptor) {
        val values = (0 until descriptor.elementsCount).map { index ->
            val annotations = descriptor.getElementAnnotations(index)
            val name = descriptor.getElementName(index)
            val number =
                if (annotations.filterIsInstance<ProtoDefaultEnumValue>().any())
                    0
                else
                    requireNotNull(annotations.protoNumber()) {
                        "Enum value '$name' of ${descriptor.serialName} has no @ProtoNumber annotation. Proto " +
                            "numbers must be specified explicitly, except for the @ProtoDefaultEnumValue."
                    }.also {
                        require(it > 0) {
                            "Enum value '$name' of ${descriptor.serialName} has number $it, but numbers of " +
                                "non-default enum values must be > 0."
                        }
                    }
            EnumValue(Identifier(name), number)
        }

        values.filter { it.number != 0 }.map { it.number }
            .requireNoDuplicates { "Duplicate enum value number in ${descriptor.serialName}: $it" }

        val defaultValueCount = values.count { it.number == 0 }
        require(defaultValueCount == 1) {
            "Enum ${descriptor.serialName} must have exactly one value annotated with @ProtoDefaultEnumValue, " +
                "but has $defaultValueCount."
        }

        Enum(
            Identifier(simpleTypeName(descriptor)),
            values
        )
    }

