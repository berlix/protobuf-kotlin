package pro.felixo.protobuf.schemadocument

import assertk.assertThat
import assertk.assertions.isEqualTo
import io.kotest.core.spec.style.StringSpec
import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.Identifier

class SchemaDocumentReaderTest : StringSpec({
    "reads schema" {
        assertThat(SchemaDocumentReader().readSchema(MAXIMAL_SCHEMA_TEXT)).isEqualTo(MAXIMAL_SCHEMA)
    }

    "reads identifiers starting with underscore" {
        assertThat(
            SchemaDocumentReader().readSchema(
                """
                syntax = "proto3";
                message _Message {
                  int32 _field = 1;
                }
                """.trimIndent()
            )
        ).isEqualTo(
            SchemaDocument(
                listOf(
                    MessageDeclaration(
                        Identifier("_Message"),
                        listOf(FieldDeclaration(Identifier("_field"), FieldType.Int32, FieldNumber(1)))
                    )
                )
            )
        )
    }

    "reads single-line comment at end of input without trailing newline" {
        assertThat(
            SchemaDocumentReader().readSchema("syntax = \"proto3\";\nmessage A {}\n// comment")
        ).isEqualTo(SchemaDocument(listOf(MessageDeclaration(Identifier("A")))))
    }

    "reads negative enum values" {
        assertThat(
            SchemaDocumentReader().readSchema(
                """
                syntax = "proto3";
                enum E {
                  A = 0;
                  B = -1;
                }
                """.trimIndent()
            )
        ).isEqualTo(
            SchemaDocument(
                listOf(
                    EnumDeclaration(
                        Identifier("E"),
                        listOf(EnumValue(Identifier("A"), 0), EnumValue(Identifier("B"), -1))
                    )
                )
            )
        )
    }

    "reads written schema back" {
        val written = StringBuilder().also { SchemaDocumentWriter(it).write(MAXIMAL_SCHEMA) }.toString()
        assertThat(SchemaDocumentReader().readSchema(written)).isEqualTo(MAXIMAL_SCHEMA)
    }
})
