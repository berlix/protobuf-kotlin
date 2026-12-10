package pro.felixo.protobuf.protoscope

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.kotest.core.spec.style.StringSpec
import pro.felixo.protobuf.wire.WireBuffer

/**
 * A test that tests [ProtoscopeTokenizer] and [ProtoscopeConverter] (as well as [WireBuffer]) in integration.
 */
class ProtoscopeIntegrationTest : StringSpec({
    val converter = ProtoscopeConverter(ProtoscopeTokenizer())

    fun String.bytes() = replace(Regex("\\s"), "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    fun verify(protoscope: String, expected: String) =
        assertThat(converter.convert(protoscope)).isEqualTo(expected.bytes())

    "converts empty document to empty bytes" { verify("", "") }

    "converts empty bytes literal to empty bytes" { verify("``", "") }

    "converts bytes literal" { verify("`0001FEFF`", "00 01 FE FF") }

    "ignores comments" {
        verify(
            """
            # first comment
            `00`
            # second comment
            `01` # third comment `03`
            # fourth comment `02`
            """.trimIndent(),
            "00 01"
        )
    }

    "converts string literal as UTF-8" { verify("\"aä\"", "61 C3 A4") }

    "converts simple escape sequences in string literal" { verify("\"\\\\\\\"\\n\"", "5C 22 0A") }

    "converts hex escape sequences in string literal to bytes" {
        verify("\"\\x00\\x41\\x7f\\xfF\\xAb\"", "00 41 7F FF AB")
    }

    "converts octal escape sequences in string literal to bytes" {
        verify("\"\\0\\101\\377\\7a\"", "00 41 FF 07 61")
    }

    "rejects octal escape sequence that does not fit in a byte" {
        assertFailure { converter.convert("\"\\400\"") }
    }

    "rejects invalid escape sequence" {
        assertFailure { converter.convert("\"\\q\"") }
    }

    "converts tag with maximum field number as 5 bytes" { verify("536870911: 1", "F8 FF FF FF 0F 01") }

    "converts long-form tag with maximum field number" {
        verify("long-form:1 536870911:VARINT 1", "F8 FF FF FF 8F 00 01")
    }

    "converts negative varint as 10 bytes" { verify("-2", "FE FF FF FF FF FF FF FF FF 01") }

    "converts negative fixed32" { verify("-2i32", "FE FF FF FF") }

    "converts negative fixed64" { verify("-2i64", "FE FF FF FF FF FF FF FF") }

    "converts official Protoscope specification document exactly as the original tool does" {
        verify(
            PROTOSCOPE_SPECIFICATION,
            PROTOSCOPE_SPECIFICATION_HEX
        )
    }
})
