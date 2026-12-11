package pro.felixo.protobuf.schemadocument

import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.FieldRule
import pro.felixo.protobuf.Identifier

/**
 * Common supertype of all the elements of a [SchemaDocument] that can be the subject of a validation error, see
 * [pro.felixo.protobuf.schemadocument.validation.ValidationScope].
 */
public sealed interface SchemaElement

/** The kind of this element, as it is written in a .proto file (e.g. `message`), for use in error messages. */
internal val SchemaElement.elementType: String get() = when (this) {
    is SchemaDocument -> "schema"
    is MessageDeclaration -> "message"
    is EnumDeclaration -> "enum"
    is FieldDeclaration -> "field"
    is OneOfDeclaration -> "oneof"
}

/** The name of this element, for use in error messages. */
internal val SchemaElement.elementName: String get() = when (this) {
    is SchemaDocument -> "root"
    is TypeDeclaration -> name.value
    is MemberDeclaration -> name.value
}

/**
 * Represents a .proto file and describes the declarations therein. Note that only a subset of the .proto syntax is
 * supported.
 */
public data class SchemaDocument(
    val types: List<TypeDeclaration> = emptyList()
) : SchemaElement {
    override fun toString(): String {
        val out = StringBuilder()
        SchemaDocumentWriter(out).write(this)
        return out.toString()
    }
}

/**
 * Represents a type declaration, which may be a [MessageDeclaration] or an [EnumDeclaration].
 */
public sealed class TypeDeclaration : SchemaElement {
    public abstract val name: Identifier

    override fun toString(): String {
        val out = StringBuilder()
        SchemaDocumentWriter(out).write(this)
        return out.toString()
    }
}

/**
 * Represents a message declaration.
 */
public data class MessageDeclaration(
    override val name: Identifier,
    val members: List<MemberDeclaration> = emptyList(),
    val nestedTypes: List<TypeDeclaration> = emptyList(),
    val reservedNames: List<Identifier> = emptyList(),
    val reservedNumbers: List<IntRange> = emptyList()
) : TypeDeclaration()

/**
 * Returns all the fields of this message, including those inside oneof declarations.
 */
public val MessageDeclaration.fields: List<FieldDeclaration> get() =
    (members.filterIsInstance<FieldDeclaration>() + members.filterIsInstance<OneOfDeclaration>().flatMap { it.fields })

/**
 * Represents a member of a [MessageDeclaration], which may be a [FieldDeclaration] or a [OneOfDeclaration].
 */
public sealed class MemberDeclaration : SchemaElement {
    public abstract val name: Identifier
}

/**
 * Represents a field declaration inside a [MessageDeclaration] or a [OneOfDeclaration].
 */
public data class FieldDeclaration(
    override val name: Identifier,
    val type: FieldType,
    val number: FieldNumber,
    val rule: FieldRule = FieldRule.Singular
) : MemberDeclaration()

/**
 * Represents a oneof declaration.
 */
public data class OneOfDeclaration(
    override val name: Identifier,
    val fields: List<FieldDeclaration>
) : MemberDeclaration()

/**
 * Represents an enum declaration.
 */
public data class EnumDeclaration(
    override val name: Identifier,
    val values: List<EnumValue>,
    val allowAlias: Boolean = false,
    val reservedNames: List<Identifier> = emptyList(),
    val reservedNumbers: List<IntRange> = emptyList()
) : TypeDeclaration()

/**
 * The declared type of a [FieldDeclaration].
 */
public sealed class FieldType {
    public sealed class Scalar(public val name: kotlin.String) : FieldType() {
        override fun toString(): kotlin.String = name
    }

    public sealed class Integer32(name: kotlin.String) : Scalar(name)
    public sealed class Integer64(name: kotlin.String) : Scalar(name)

    public object Double : Scalar("double")
    public object Float : Scalar("float")
    public object Int32 : Integer32("int32")
    public object Int64 : Integer64("int64")
    public object UInt32 : Integer32("uint32")
    public object UInt64 : Integer64("uint64")
    public object SInt32 : Integer32("sint32")
    public object SInt64 : Integer64("sint64")
    public object Fixed32 : Integer32("fixed32")
    public object Fixed64 : Integer64("fixed64")
    public object SFixed32 : Integer32("sfixed32")
    public object SFixed64 : Integer64("sfixed64")
    public object Bool : Scalar("bool")
    public object String : Scalar("string")
    public object Bytes : Scalar("bytes")

    /**
     * A reference to a message or enum type.
     */
    public data class Reference(val components: List<Identifier>) : FieldType() {
        override fun toString(): kotlin.String = components.joinToString(".")
    }
}

/**
 * All [FieldType]s that are [FieldType.Scalar]s.
 */
internal val SCALARS: List<FieldType.Scalar> = listOf(
    FieldType.Double,
    FieldType.Float,
    FieldType.Int32,
    FieldType.Int64,
    FieldType.UInt32,
    FieldType.UInt64,
    FieldType.SInt32,
    FieldType.SInt64,
    FieldType.Fixed32,
    FieldType.Fixed64,
    FieldType.SFixed32,
    FieldType.SFixed64,
    FieldType.Bool,
    FieldType.String,
    FieldType.Bytes
)
