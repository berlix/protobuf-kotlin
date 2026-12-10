package pro.felixo.protobuf.schemadocument

import assertk.assertThat
import assertk.assertions.isEqualTo
import io.kotest.core.spec.style.StringSpec

class SchemaDocumentReaderTest : StringSpec({
    "reads schema" {
        assertThat(SchemaDocumentReader().readSchema(MAXIMAL_SCHEMA_TEXT)).isEqualTo(MAXIMAL_SCHEMA)
    }

    "reads written schema back" {
        val written = StringBuilder().also { SchemaDocumentWriter(it).write(MAXIMAL_SCHEMA) }.toString()
        assertThat(SchemaDocumentReader().readSchema(written)).isEqualTo(MAXIMAL_SCHEMA)
    }
})
