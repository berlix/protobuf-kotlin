@file:Suppress("MagicNumber")

package pro.felixo.protobuf.protoscope

import pro.felixo.protobuf.wire.WireType
import kotlin.math.pow

/**
 * Represents a Protoscope token.
 */
internal sealed class Token {
    data object OpenBrace : Token()
    data object OpenGroupBrace : Token()
    data object CloseBrace : Token()

    data class Tag(val number: Int, val type: Int?) : Token() {
        companion object {
            fun of(numberDecimal: String, numberHex: String, wireType: String) =
                Tag(
                    if (numberDecimal.isNotEmpty()) numberDecimal.toInt() else numberHex.toInt(16),
                    when (wireType) {
                        "" -> null
                        "VARINT" -> WireType.VarInt.value
                        "I64" -> WireType.Fixed64.value
                        "LEN" -> WireType.Len.value
                        "SGROUP" -> WireType.SGroup.value
                        "EGROUP" -> WireType.EGroup.value
                        "I32" -> WireType.Fixed32.value
                        else -> wireType.toInt().also { require(it in 0..7) }
                    }
                )
        }
    }

    /**
     * A string literal. [bytes] holds the bytes it represents: literal characters are encoded as UTF-8, while hex
     * (`\xNN`) and octal (`\NNN`) escape sequences each represent a single byte.
     */
    class StringLiteral(val bytes: ByteArray) : Token() {
        /**
         * The literal's [bytes] decoded as UTF-8.
         */
        val text: String get() = bytes.decodeToString()

        override fun equals(other: Any?): Boolean = bytes.contentEquals((other as? StringLiteral)?.bytes)
        override fun hashCode() = bytes.contentHashCode()
        override fun toString() = "StringLiteral($text)"

        companion object {
            private val escapeRegex = Regex("""\\(?:(\\)|(")|(n)|x([\da-fA-F]{2})|([0-7]{1,3}))""")

            fun of(text: String): StringLiteral {
                val out = mutableListOf<Byte>()
                var position = 0
                for (match in escapeRegex.findAll(text)) {
                    out += text.substring(position, match.range.first).encodeToByteArray().asList()
                    val (backslash, quote, newline, hex, octal) = match.destructured
                    out += when {
                        backslash.isNotEmpty() -> '\\'.code.toByte()
                        quote.isNotEmpty() -> '"'.code.toByte()
                        newline.isNotEmpty() -> '\n'.code.toByte()
                        hex.isNotEmpty() -> hex.toInt(radix = 16).toByte()
                        else -> octal.toInt(radix = 8).also {
                            require(it <= UByte.MAX_VALUE.toInt()) { "Octal escape \\$octal does not fit in a byte" }
                        }.toByte()
                    }
                    position = match.range.last + 1
                }
                out += text.substring(position).encodeToByteArray().asList()
                return StringLiteral(out.toByteArray())
            }
        }
    }

    data class BooleanLiteral(val value: Boolean) : Token() {
        companion object {
            fun of(text: String) = BooleanLiteral(text.toBooleanStrict())
        }
    }

    data class IntegerLiteral(val value: Long, val type: Type) : Token() {
        enum class Type {
            Fixed32, Fixed64, VarInt, SVarInt
        }
        companion object {
            fun of(sign: String, decimal: String, hex: String, type: String): IntegerLiteral {
                return IntegerLiteral(
                    if (sign == "-")
                        "-$decimal$hex".toLong(if (decimal.isNotEmpty()) 10 else 16)
                    else
                        "$decimal$hex".toULong(if (decimal.isNotEmpty()) 10 else 16).toLong(),
                    when (type) {
                        "z" -> Type.SVarInt
                        "i32" -> Type.Fixed32
                        "i64" -> Type.Fixed64
                        else -> Type.VarInt
                    })
            }
        }
    }

    data class FloatLiteral(val value: Double, val isDouble: Boolean) : Token() {
        companion object {
            fun ofInfinity(sign: String, width: String) = FloatLiteral(
                if (sign == "-") Double.NEGATIVE_INFINITY else Double.POSITIVE_INFINITY,
                width == "64"
            )

            fun of(sign: String, decimal: String, hex: String, width: String) = FloatLiteral(
                (if (decimal.isNotEmpty()) decimal.toDouble() else parseHex(hex)).let {
                    if (sign == "-") -it else it
                },
                width != "32"
            )

            private fun parseHex(hexString: String): Double {
                val regex = Regex("""0x([\dA-Fa-f]+)\.([\dA-Fa-f]*)([pP]([+-]?\d+))?""")
                val match =
                    regex.matchEntire(hexString) ?: error("Invalid hexadecimal floating-point format: $hexString")
                val (wholePart, fractionalPart, _, exponentPart) = match.destructured
                val wholeValue = wholePart.toLong(radix = 16).toDouble()
                val fractionalValue = fractionalPart.toIntOrNull(radix = 16)?.toDouble() ?: 0.0
                val exponent = exponentPart.ifEmpty { "0" }.toInt()
                val normalizedFraction = fractionalValue / 2.0.pow(fractionalPart.length * 4.0)
                return (wholeValue + normalizedFraction) * 2.0.pow(exponent.toDouble())
            }
        }
    }

    data class BytesLiteral(val bytes: ByteArray) : Token() {
        companion object {
            fun of(text: String) = BytesLiteral(text.chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        }

        override fun equals(other: Any?): Boolean = bytes.contentEquals((other as? BytesLiteral)?.bytes)
        override fun hashCode() = bytes.contentHashCode()
    }

    data class LongForm(val extraBytes: Int): Token() {
        companion object {
            fun of(extraBytes: String) = LongForm(extraBytes.toInt())
        }
    }
}
