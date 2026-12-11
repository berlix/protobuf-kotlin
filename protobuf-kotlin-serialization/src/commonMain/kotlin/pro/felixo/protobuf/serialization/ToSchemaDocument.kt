package pro.felixo.protobuf.serialization

import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.schemadocument.EnumDeclaration
import pro.felixo.protobuf.schemadocument.FieldDeclaration
import pro.felixo.protobuf.schemadocument.FieldType
import pro.felixo.protobuf.schemadocument.MemberDeclaration
import pro.felixo.protobuf.schemadocument.MessageDeclaration
import pro.felixo.protobuf.schemadocument.OneOfDeclaration
import pro.felixo.protobuf.schemadocument.SchemaDocument
import pro.felixo.protobuf.schemadocument.SchemaDocumentWriter
import pro.felixo.protobuf.schemadocument.TypeDeclaration
import pro.felixo.protobuf.schemadocument.validation.validate
import pro.felixo.protobuf.serialization.encoding.FieldEncoding
import pro.felixo.protobuf.serialization.util.topologicalIndex

/**
 * Converts an [EncodingSchema] to a [SchemaDocument], which may be serialized using [SchemaDocumentWriter], validated
 * using [validate], and compared with other [SchemaDocument]s.
 */
public fun EncodingSchema.toSchemaDocument(): SchemaDocument {
    val typeOrdering = topologicalIndex(types.values.sortedBy { it.name }) { typeDependencies(it) }
    return SchemaDocument(
        types.values.sortedBy { typeOrdering[it] }.map { it.toDocumentType(typeOrdering) }
    )
}

private fun typeDependencies(type: Type): List<Type> = when (type) {
    is Message -> (
        type.fields.sortedBy { it.number }.mapNotNull { fieldDependency(it) } +
        type.nestedTypes.sortedBy { it.name }.flatMap { typeDependencies(it) }
    )
    is Enum -> emptyList()
}

private fun fieldDependency(field: Field): Type? = when (field.encoding) {
    is FieldEncoding.Reference<*> -> field.encoding.type
    else -> null
}

private fun Type.toDocumentType(typeOrdering: Map<Type, Int>): TypeDeclaration = when (this) {
    is Message -> toDocumentMessage(typeOrdering)
    is Enum -> toDocumentEnum()
}

private fun Message.toDocumentMessage(typeOrdering: Map<Type, Int>) = MessageDeclaration(
    name,
    members.sortedBy { member ->
        when (member) {
            is Field -> member.number
            is OneOf -> member.fields.minOf { it.number }
        }
    }.map { it.toDocumentMember() },
    nestedTypes.sortedBy { typeOrdering[it] }.map { it.toDocumentType(typeOrdering) }
)

private fun Enum.toDocumentEnum() = EnumDeclaration(
    name,
    values.sortedWith { a: EnumValue, b: EnumValue ->
        if (a.number == 0 && b.number != 0) -1
        else if (b.number == 0 && a.number != 0) 1
        else 0
    }
)

private fun Member.toDocumentMember(): MemberDeclaration = when (this) {
    is OneOf -> toDocumentOneOf()
    is Field -> toDocumentField()
}

private fun OneOf.toDocumentOneOf() = OneOfDeclaration(
    name,
    fields.sortedBy { it.number }.map { it.toDocumentField() }
)

private fun Field.toDocumentField() = FieldDeclaration(
    name,
    encoding.toDocumentFieldType(),
    number,
    rule
)

private fun FieldEncoding.toDocumentFieldType() = when (this) {
    FieldEncoding.Bool -> FieldType.Bool
    FieldEncoding.Bytes -> FieldType.Bytes
    FieldEncoding.Double -> FieldType.Double
    FieldEncoding.Float -> FieldType.Float
    FieldEncoding.Fixed32 -> FieldType.Fixed32
    FieldEncoding.Int32 -> FieldType.Int32
    FieldEncoding.SFixed32 -> FieldType.SFixed32
    FieldEncoding.SInt32 -> FieldType.SInt32
    FieldEncoding.UInt32 -> FieldType.UInt32
    FieldEncoding.Fixed64 -> FieldType.Fixed64
    FieldEncoding.Int64 -> FieldType.Int64
    FieldEncoding.SFixed64 -> FieldType.SFixed64
    FieldEncoding.SInt64 -> FieldType.SInt64
    FieldEncoding.UInt64 -> FieldType.UInt64
    FieldEncoding.String -> FieldType.String
    is FieldEncoding.Reference<*> -> FieldType.Reference(listOf(name))
}
