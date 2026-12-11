package pro.felixo.protobuf.schemadocument

import assertk.assertThat
import assertk.assertions.isEqualTo
import io.kotest.core.spec.style.StringSpec
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.Identifier

class SchemaDocumentWriterTest : StringSpec({
    "writes schema" {
        val written = StringBuilder().also {
            SchemaDocumentWriter(it).write(MAXIMAL_SCHEMA)
        }.toString()
        assertThat(written.trim()).isEqualTo(MAXIMAL_SCHEMA_TEXT.trim())
    }

    "writes open-ended message reserved range up to the maximum field number as max" {
        val written = StringBuilder().also {
            SchemaDocumentWriter(it).write(
                MessageDeclaration(Identifier("A"), reservedNumbers = listOf(5..FieldNumber.MAX, 1..1))
            )
        }.toString()
        assertThat(written.trim()).isEqualTo("message A {\n  reserved 5 to max, 1;\n}")
    }
})
