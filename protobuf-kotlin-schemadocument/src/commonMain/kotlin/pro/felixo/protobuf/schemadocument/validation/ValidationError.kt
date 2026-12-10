package pro.felixo.protobuf.schemadocument.validation

import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.Identifier
import pro.felixo.protobuf.schemadocument.SchemaElement

/**
 * An error encountered during validation of a [SchemaElement]. The error is described by its concrete type with any
 * of its additional fields, a human-readable [message], and a [scope] which describes the location of the error
 * in the schema.
 */
public sealed class ValidationError {
    public abstract val message: String
    public abstract val scope: ValidationScope

    override fun toString(): String = "$scope: $message"

    public data class InvalidIdentifier(
        override val scope: ValidationScope,
        val identifier: Identifier
    ) : ValidationError() {
        override val message: String get() = "Invalid identifier: $identifier"
    }

    public data class DuplicateTypeName(
        override val scope: ValidationScope,
        val name: Identifier
    ) : ValidationError() {
        override val message: String get() = "Duplicate type name: $name"
    }

    public data class InvalidFieldNumber(
        override val scope: ValidationScope,
        val number: FieldNumber
    ) : ValidationError() {
        override val message: String get() = "Invalid field number: $number"
    }

    public data class DuplicateFieldNumber(
        override val scope: ValidationScope,
        val number: FieldNumber
    ) : ValidationError() {
        override val message: String get() = "Duplicate field number: $number"
    }

    public data class DuplicateFieldName(
        override val scope: ValidationScope,
        val name: Identifier
    ) : ValidationError() {
        override val message: String get() = "Duplicate field name: $name"
    }

    public data class ReservedFieldNumber(
        override val scope: ValidationScope,
        val number: FieldNumber
    ) : ValidationError() {
        override val message: String get() = "Reserved field number: $number"
    }

    public data class ReservedFieldName(
        override val scope: ValidationScope,
        val name: Identifier
    ) : ValidationError() {
        override val message: String get() = "Reserved field name: $name"
    }

    public data class OneOfWithoutFields(
        override val scope: ValidationScope
    ) : ValidationError() {
        override val message: String get() = "oneof contains no fields"
    }

    public data class RepeatedFieldInOneOf(
        override val scope: ValidationScope,
        val fieldName: Identifier
    ) : ValidationError() {
        override val message: String get() = "Repeated field in oneof: $fieldName"
    }

    public data class EmptyReference(
        override val scope: ValidationScope
    ) : ValidationError() {
        override val message: String get() = "Empty reference"
    }

    public data class EnumContainsNoValues(
        override val scope: ValidationScope
    ) : ValidationError() {
        override val message: String get() = "Enum contains no values"
    }

    public data class FirstEnumIsNotDefaultValue(
        override val scope: ValidationScope
    ) : ValidationError() {
        override val message: String get() = "Fist enum value does not have number 0"
    }

    public data class DuplicateEnumValueName(
        override val scope: ValidationScope,
        val name: Identifier
    ) : ValidationError() {
        override val message: String get() = "Duplicate enum value name: $name"
    }

    public data class DuplicateEnumValueNumber(
        override val scope: ValidationScope,
        val number: Int
    ) : ValidationError() {
        override val message: String get() = "Duplicate enum value name: $number"
    }

    public data class ReservedEnumValueNumber(
        override val scope: ValidationScope,
        val number: Int
    ) : ValidationError() {
        override val message: String get() = "Reserved enum value number: $number"
    }

    public data class ReservedEnumValueName(
        override val scope: ValidationScope,
        val name: Identifier
    ) : ValidationError() {
        override val message: String get() = "Reserved enum value name: $name"
    }
}
