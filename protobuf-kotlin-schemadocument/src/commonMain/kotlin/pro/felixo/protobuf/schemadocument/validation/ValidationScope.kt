package pro.felixo.protobuf.schemadocument.validation

import pro.felixo.protobuf.schemadocument.SchemaElement
import pro.felixo.protobuf.schemadocument.elementName
import pro.felixo.protobuf.schemadocument.elementType

public data class ValidationScope(
    val element: SchemaElement,
    val parent: ValidationScope?
) {
    override fun toString(): String =
        (parent?.toString()?.let { "$it -> " } ?: "") + element.elementType + " " + element.elementName
}

internal fun ValidationScope.sub(element: SchemaElement) = ValidationScope(element, this)

internal fun <T> rootValidationScope(
    element: SchemaElement,
    block: ValidationScope.() -> T
): T = ValidationScope(element, null).block()

internal fun <T> ValidationScope.validationScope(
    element: SchemaElement,
    block: ValidationScope.() -> T
): T = sub(element).block()
