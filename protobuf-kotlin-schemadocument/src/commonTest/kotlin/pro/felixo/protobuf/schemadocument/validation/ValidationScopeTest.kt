package pro.felixo.protobuf.schemadocument.validation

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import io.kotest.core.spec.style.StringSpec
import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.Identifier
import pro.felixo.protobuf.schemadocument.EnumDeclaration
import pro.felixo.protobuf.schemadocument.FieldDeclaration
import pro.felixo.protobuf.schemadocument.FieldType
import pro.felixo.protobuf.schemadocument.MessageDeclaration
import pro.felixo.protobuf.schemadocument.OneOfDeclaration
import pro.felixo.protobuf.schemadocument.SchemaDocument

class ValidationScopeTest : StringSpec({
    val rootElement = SchemaDocument()
    val nestedElement = MessageDeclaration(Identifier("Outer"))

    "rootValidationScope creates a root scope" {
        lateinit var scope: ValidationScope
        rootValidationScope(rootElement) {
            scope = this
        }
        assertThat(scope.element).isSameInstanceAs(rootElement)
        assertThat(scope.parent).isNull()
        assertThat(scope.toString()).isEqualTo("schema root")
    }

    "validationScope creates a nested scope" {
        lateinit var scope: ValidationScope
        rootValidationScope(rootElement) {
            validationScope(nestedElement) {
                scope = this@validationScope
            }
        }
        assertThat(scope.element).isSameInstanceAs(nestedElement)
        assertThat(scope.parent?.element).isSameInstanceAs(rootElement)
        assertThat(scope.toString()).isEqualTo("schema root -> message Outer")
    }

    "describes each kind of schema element" {
        val field = FieldDeclaration(Identifier("field1"), FieldType.Int32, FieldNumber(1))
        val elements = listOf(
            EnumDeclaration(Identifier("Enum1"), listOf(EnumValue(Identifier("A"), 0))),
            field,
            OneOfDeclaration(Identifier("oneOf1"), listOf(field))
        )
        assertThat(elements.map { ValidationScope(it, null).toString() })
            .isEqualTo(listOf("enum Enum1", "field field1", "oneof oneOf1"))
    }
})
