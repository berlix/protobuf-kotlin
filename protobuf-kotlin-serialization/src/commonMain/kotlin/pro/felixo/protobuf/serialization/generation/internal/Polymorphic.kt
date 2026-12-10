@file:OptIn(ExperimentalSerializationApi::class)

package pro.felixo.protobuf.serialization.generation.internal

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.getPolymorphicDescriptors
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.Identifier
import pro.felixo.protobuf.serialization.Field
import pro.felixo.protobuf.serialization.Message
import pro.felixo.protobuf.serialization.OneOf
import pro.felixo.protobuf.serialization.encoding.FieldEncoding
import pro.felixo.protobuf.serialization.encoding.PolymorphicDecoder
import pro.felixo.protobuf.serialization.encoding.PolymorphicEncoder
import pro.felixo.protobuf.serialization.util.requireNoDuplicates
import pro.felixo.protobuf.serialization.util.simpleTypeName

internal fun TypeContext.messageOfOpenPolymorphicClass(descriptor: SerialDescriptor) =
    messageOfPolymorphicClass(
        descriptor,
        serializersModule.getPolymorphicDescriptors(descriptor).sortedBy { it.serialName }
    )

internal fun TypeContext.messageOfSealedPolymorphicClass(descriptor: SerialDescriptor) =
    messageOfPolymorphicClass(descriptor, descriptor.elementDescriptors.drop(1).first().elementDescriptors)

private fun TypeContext.messageOfPolymorphicClass(
    descriptor: SerialDescriptor,
    subTypes: Iterable<SerialDescriptor>
): FieldEncoding.MessageReference = putOrGetMessage(descriptor) {
    typeContext {
        val numbers = subTypes.map { subType ->
            requireFieldNumber(subType.annotations) { "Sub-type ${subType.serialName} of ${descriptor.serialName}" }
        }.requireNoDuplicates { duplicatedNumber ->
            "Duplicate field number $duplicatedNumber in sub-types of ${descriptor.serialName}: " +
                subTypes.map { it.serialName }
        }

        val fields = subTypes.zip(numbers) { subType, number -> subType to fieldForSubType(subType, number) }

        Message(
            Identifier(simpleTypeName(descriptor)),
            listOf(
                OneOf(
                    Identifier("subtypes"),
                    fields.map { it.second }
                )
            ),
            encoder = { output, fieldNumber, _ ->
                PolymorphicEncoder(
                    serializersModule,
                    fields.toMap(),
                    fieldNumber,
                    output
                )
            },
            decoder = { values ->
                PolymorphicDecoder(serializersModule, fields.associateBy { it.second.number }, values)
            }
        )
    }
}

private fun TypeContext.fieldForSubType(subDescriptor: SerialDescriptor, number: Int): Field =
    field(
        Identifier(simpleTypeName(subDescriptor).replaceFirstChar { it.lowercaseChar() }),
        FieldNumber(number),
        emptyList(),
        subDescriptor,
        forceEncodeZeroValue = true
    )
