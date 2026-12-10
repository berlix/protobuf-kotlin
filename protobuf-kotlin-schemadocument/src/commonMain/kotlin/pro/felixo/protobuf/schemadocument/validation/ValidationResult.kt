package pro.felixo.protobuf.schemadocument.validation

import pro.felixo.protobuf.schemadocument.SchemaElement

/**
 * The result of validating a [SchemaElement]. An absence of errors indicates that the element is valid, in which
 * case [isValid] will be `true`.
 */
public data class ValidationResult(
    val errors: List<ValidationError>
) {
    val isValid: Boolean get() = errors.isEmpty()

    override fun toString(): String = if (isValid)
        "Schema is valid."
    else
        errors.joinToString("\n")

    internal operator fun plus(other: ValidationResult) = ValidationResult(errors + other.errors)
    internal operator fun plus(other: List<ValidationResult>) = ValidationResult(errors + other.flatMap { it.errors })

    public companion object {
        public val OK: ValidationResult = ValidationResult(emptyList())
    }
}
