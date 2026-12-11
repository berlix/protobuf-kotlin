package pro.felixo.protobuf.schemadocument

import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.FieldRule
import pro.felixo.protobuf.Identifier

/**
 * Converts [SchemaDocument]s to .proto syntax, in the "proto3" syntax.
 */
public class SchemaDocumentWriter(
    private val out: StringBuilder,
    private val indentSpaces: Int = 2
) {
    private var currentIndent = 0

    public fun write(schema: SchemaDocument) {
        line("""syntax = "proto3";""")
        line()
        schema.types.forEach {
            write(it)
            line()
        }
    }

    public fun write(type: TypeDeclaration) {
        when (type) {
            is MessageDeclaration -> writeMessage(type)
            is EnumDeclaration -> writeEnum(type)
        }
    }

    private fun writeMessage(message: MessageDeclaration) {
        line("message ${message.name} {")
        indent {
            message.nestedTypes.forEach { write(it) }
            writeMessageReservedNumbers(message.reservedNumbers)
            writeReservedNames(message.reservedNames)
            message.members.forEach { writeMember(it) }
        }
        line("}")
    }

    private fun writeMessageReservedNumbers(numbers: List<IntRange>) {
        if (numbers.isNotEmpty())
            line("reserved ${numbers.joinToString(", ", transform = ::fieldRangeToString)};")
    }

    private fun writeMember(member: MemberDeclaration) {
        when (member) {
            is FieldDeclaration -> writeField(member)
            is OneOfDeclaration -> writeOneOf(member)
        }
    }

    private fun writeOneOf(oneOf: OneOfDeclaration) {
        line("oneof ${oneOf.name} {")
        indent {
            oneOf.fields.forEach { writeField(it) }
        }
        line("}")
    }

    private fun writeField(field: FieldDeclaration) {
        line("${rulePrefix(field.rule)}${field.type} ${field.name} = ${field.number};")
    }

    private fun writeEnum(enum: EnumDeclaration) {
        line("enum ${enum.name} {")
        indent {
            if (enum.allowAlias)
                line("option allow_alias = true;")
            writeEnumReservedNumbers(enum.reservedNumbers)
            writeReservedNames(enum.reservedNames)
            enum.values.forEach { writeEnumValue(it) }
        }
        line("}")
    }

    private fun writeEnumReservedNumbers(numbers: List<IntRange>) {
        if (numbers.isNotEmpty())
            line("reserved ${numbers.joinToString(", ", transform = ::enumRangeToString)};")
    }

    private fun writeReservedNames(names: List<Identifier>) {
        if (names.isNotEmpty())
            line("reserved ${names.joinToString(", ", transform = { "\"$it\"" })};")
    }

    private fun writeEnumValue(value: EnumValue) {
        line("${value.name} = ${value.number};")
    }

    private fun enumRangeToString(intRange: IntRange): String =
        if (intRange.first == intRange.last)
            "${intRange.first}"
        else
            "${intRange.first} to ${if (intRange.last == Int.MAX_VALUE) "max" else intRange.last}"

    private fun fieldRangeToString(intRange: IntRange): String =
        if (intRange.first == intRange.last)
            "${intRange.first}"
        else
            "${intRange.first} to ${if (intRange.last >= FieldNumber.MAX) "max" else intRange.last}"

    private fun rulePrefix(rule: FieldRule): String = when(rule) {
        FieldRule.Singular -> ""
        FieldRule.Optional -> "optional "
        FieldRule.Repeated -> "repeated "
    }

    private fun line(s: String = "") {
        if (s.isEmpty())
            out.appendLine()
        else
            out.appendLine(" ".repeat(currentIndent * indentSpaces) + s)
    }

    private fun indent(block: () -> Unit) {
        currentIndent++
        try {
            block()
        } finally {
            currentIndent--
        }
    }
}
