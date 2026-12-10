package pro.felixo.protobuf.schemadocument

import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.FieldRule
import pro.felixo.protobuf.Identifier

/**
 * Common interface implemented by all the elements of a [SchemaDocument]. It serves to facilitate the
 * generation of useful validation error messages.
 */
public interface SchemaElement {
    public val elementType: String
    public val elementName: String
}

/**
 * Represents a .proto file and describes the declarations therein. Note that only a subset of the .proto syntax is
 * supported.
 */
public data class SchemaDocument(
    val types: List<Type> = emptyList()
) : SchemaElement {
    override val elementType: String = "schema"
    override val elementName: String = "root"

    override fun toString(): String {
        val out = StringBuilder()
        SchemaDocumentWriter(out).write(this)
        return out.toString()
    }
}

/**
 * Represents a type declaration, which may be a [Message] or an [Enum].
 */
public sealed class Type : SchemaElement {
    public abstract val name: Identifier

    override val elementName: String get() = name.toString()

    override fun toString(): String {
        val out = StringBuilder()
        SchemaDocumentWriter(out).write(this)
        return out.toString()
    }
}

/**
 * Represents a message declaration.
 */
public data class Message(
    override val name: Identifier,
    val members: List<Member> = emptyList(),
    val nestedTypes: List<Type> = emptyList(),
    val reservedNames: List<Identifier> = emptyList(),
    val reservedNumbers: List<IntRange> = emptyList()
) : Type() {
    override val elementType: String = "message"
}

/**
 * Returns all the fields of this message, including those inside oneof declarations.
 */
public val Message.fields: List<Field> get() =
    (members.filterIsInstance<Field>() + members.filterIsInstance<OneOf>().flatMap { it.fields })

/**
 * Represents a member of a [Message], which may be a [Field] or a [OneOf].
 */
public sealed class Member : SchemaElement {
    public abstract val name: Identifier
    override val elementName: String get() = name.toString()
}

/**
 * Represents a field declaration inside a [Message] or a [OneOf].
 */
public data class Field(
    override val name: Identifier,
    val type: FieldType,
    val number: FieldNumber,
    val rule: FieldRule = FieldRule.Singular
) : Member() {
    override val elementType: String = "field"
}

/**
 * Represents a oneof declaration.
 */
public data class OneOf(
    override val name: Identifier,
    val fields: List<Field>
) : Member() {
    override val elementType: String = "oneof"
}

/**
 * Represents an enum declaration.
 */
public data class Enum(
    override val name: Identifier,
    val values: List<EnumValue>,
    val allowAlias: Boolean = false,
    val reservedNames: List<Identifier> = emptyList(),
    val reservedNumbers: List<IntRange> = emptyList()
) : Type() {
    override val elementType: String = "enum"
}

/**
 * The declared type of a [Field].
 */
public sealed class FieldType {
    public sealed class Scalar<DecodedType: Any>(public val name: kotlin.String) : FieldType() {
        override fun toString(): kotlin.String = name
    }

    public sealed class Integer32(name: kotlin.String) : Scalar<Int>(name)
    public sealed class Integer64(name: kotlin.String) : Scalar<Long>(name)

    public object Double : Scalar<kotlin.Double>("double")
    public object Float : Scalar<kotlin.Float>("float")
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
    public object Bool : Scalar<Boolean>("bool")
    public object String : Scalar<kotlin.String>("string")
    public object Bytes : Scalar<ByteArray>("bytes")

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
internal val SCALARS: List<FieldType.Scalar<*>> = listOf(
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
