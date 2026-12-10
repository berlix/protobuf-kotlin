@file:OptIn(ExperimentalSerializationApi::class)

package pro.felixo.protobuf.serialization.generation.internal

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.Identifier
import pro.felixo.protobuf.serialization.Message
import pro.felixo.protobuf.serialization.encoding.FieldEncoding
import pro.felixo.protobuf.serialization.encoding.MessageDecoder
import pro.felixo.protobuf.serialization.encoding.MessageEncoder
import pro.felixo.protobuf.serialization.util.requireNoDuplicates
import pro.felixo.protobuf.serialization.util.simpleTypeName

internal fun TypeContext.messageOfClass(descriptor: SerialDescriptor): FieldEncoding.MessageReference =
    putOrGetMessage(descriptor) {
        typeContext {
            val numbers = (0 until descriptor.elementsCount).map {
                requireFieldNumber(descriptor.getElementAnnotations(it)) {
                    "Property '${descriptor.getElementName(it)}' of ${descriptor.serialName}"
                }
            }.requireNoDuplicates { "Duplicate field number in ${descriptor.serialName}: $it" }

            val fields = (0 until descriptor.elementsCount).map {
                val fieldName = descriptor.getElementName(it)
                field(
                    Identifier(fieldName),
                    FieldNumber(numbers[it]),
                    descriptor.getElementAnnotations(it),
                    descriptor.getElementDescriptor(it)
                )
            }

            Message(
                Identifier(simpleTypeName(descriptor)),
                fields,
                localTypes,
                encoder =
                { output, fieldNumber, encodeZeroValue ->
                    MessageEncoder(
                        serializersModule,
                        fields,
                        fieldNumber,
                        output,
                        encodeZeroValue
                    )
                },
                decoder = { MessageDecoder(serializersModule, fields, it) }
            )
        }
    }

