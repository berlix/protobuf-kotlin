@file:OptIn(ExperimentalUnsignedTypes::class)

package pro.felixo.protobuf.serialization.integrationtests

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.StringSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import pro.felixo.protobuf.serialization.ProtoNumber
import pro.felixo.protobuf.serialization.testutil.IntegrationTestUtil
import pro.felixo.protobuf.serialization.testutil.SimpleClass

/**
 * Tests how the decoder deals with input that it would not produce itself, but which is valid according to the
 * protobuf encoding spec (https://protobuf.dev/programming-guides/encoding/), e.g. fields that appear multiple times.
 */
class DecodingSemanticsIntegrationTest : StringSpec({
    isolationMode = IsolationMode.InstancePerTest
    with (IntegrationTestUtil()) {
        "decodes values of narrow integer types that fit into their bit width as signed or unsigned" {
            givenSchema(ClassWithNarrowIntegers.serializer().descriptor)
            verifyDecode(ClassWithNarrowIntegers(byte = Byte.MIN_VALUE), "1: -128")
            verifyDecode(ClassWithNarrowIntegers(byte = Byte.MAX_VALUE), "1: 127")
            verifyDecode(ClassWithNarrowIntegers(byte = -1), "1: 255")
            verifyDecode(ClassWithNarrowIntegers(short = Short.MIN_VALUE), "2: -32768")
            verifyDecode(ClassWithNarrowIntegers(short = -1), "2: 65535")
            verifyDecode(ClassWithNarrowIntegers(char = Char.MAX_VALUE), "3: 65535")
            verifyDecode(ClassWithNarrowIntegers(ubyte = UByte.MAX_VALUE), "4: 255")
            verifyDecode(ClassWithNarrowIntegers(shorts = listOf(Short.MIN_VALUE, -1)), "5: {-32768 65535}")
            verifyDecode(ClassWithNarrowIntegers(chars = listOf(Char.MIN_VALUE, Char.MAX_VALUE)), "6: {0 65535}")
        }

        "fails to decode values of narrow integer types that do not fit into their bit width" {
            givenSchema(ClassWithNarrowIntegers.serializer().descriptor)
            listOf(
                "1: 256" to "Byte: 256",
                "1: -129" to "Byte: -129",
                "2: 65536" to "Short: 65536",
                "2: -32769" to "Short: -32769",
                "3: -1" to "Char: -1",
                "3: 65536" to "Char: 65536",
                "4: 256" to "Byte: 256",
                "5: {1 65536}" to "Short: 65536",
                "6: {-1}" to "Char: -1"
            ).forEach { (protoscope, message) ->
                assertFailure {
                    schema.decodeFromByteArray(
                        ClassWithNarrowIntegers.serializer(),
                        protoscopeConverter.convert(protoscope)
                    )
                }.isInstanceOf<SerializationException>().messageContains("Value out of range for $message")
            }
        }

        "uses last value of string field that appears multiple times" {
            givenSchema(ClassWithString.serializer().descriptor)
            verifyDecode(ClassWithString("cd"), """1: {"ab"} 1: {"cd"}""")
            verifyDecode(ClassWithString(""), """1: {"ab"} 1: {}""")
        }

        "uses last value of nullable string field that appears multiple times" {
            givenSchema(ClassWithNullableString.serializer().descriptor)
            verifyDecode(ClassWithNullableString("cd"), """1: {"ab"} 1: {"cd"}""")
        }

        "uses last value of bytes field that appears multiple times" {
            givenSchema(ClassWithBytes.serializer().descriptor)
            verifyDecode(ClassWithBytes(byteArrayOf(3)), """1: {`0102`} 1: {`03`}""")
        }

        "uses last value of string field in nested message that appears multiple times" {
            givenSchema(ClassWithNestedString.serializer().descriptor)
            verifyDecode(
                ClassWithNestedString(ClassWithString("cd")),
                """1: { 1: {"ab"} } 1: { 1: {"cd"} }"""
            )
        }

        "merges nested message that appears multiple times" {
            givenSchema(ClassWithNestedPair.serializer().descriptor)
            verifyDecode(ClassWithNestedPair(Pair(5, 6)), "1: { 1: 5 } 1: { 2: 6 }")
            verifyDecode(ClassWithNestedPair(Pair(7, 6)), "1: { 1: 5 2: 6 } 1: { 1: 7 }")
        }

        "decodes negative int32 encoded as sign-extended 10-byte varint" {
            givenSchema(SimpleClass.serializer().descriptor)
            verifyConversion(SimpleClass(-256), "1: -256")
            verifyConversion(SimpleClass(Int.MIN_VALUE), "1: -2147483648")
        }

        "decodes packed negative int32 values" {
            givenSchema(ClassWithListOfInt.serializer().descriptor)
            verifyConversion(
                ClassWithListOfInt(listOf(-256, Int.MIN_VALUE, -123456789, 1)),
                "1: { -256 -2147483648 -123456789 1 }"
            )
        }

        "decodes mixed packed and unpacked values of repeated field in order" {
            givenSchema(ClassWithListOfInt.serializer().descriptor)
            verifyDecode(ClassWithListOfInt(listOf(1, 2, 3)), "1: { 1 2 } 1: 3")
            verifyDecode(ClassWithListOfInt(listOf(1, 2, 3, 4)), "1: 1 1: { 2 3 } 1: 4")
            verifyDecode(ClassWithListOfInt(listOf(1, 2, 3, 4, 5)), "1: { 1 } 1: {} 1: 2 1: 3 1: { 4 5 }")
        }

        "round-trips UIntArray" {
            givenSchema(ClassWithUIntArray.serializer().descriptor)
            val value = ClassWithUIntArray(uintArrayOf(0u, 1u, UInt.MAX_VALUE, 1234567u))
            val decoded = schema.decodeFromByteArray(
                ClassWithUIntArray.serializer(),
                schema.encodeToByteArray(ClassWithUIntArray.serializer(), value)
            )
            assertThat(decoded.array.toList()).isEqualTo(value.array.toList())
        }

        "round-trips ULongArray" {
            givenSchema(ClassWithULongArray.serializer().descriptor)
            val value = ClassWithULongArray(ulongArrayOf(0u, 1u, ULong.MAX_VALUE, 1234567890123u))
            val decoded = schema.decodeFromByteArray(
                ClassWithULongArray.serializer(),
                schema.encodeToByteArray(ClassWithULongArray.serializer(), value)
            )
            assertThat(decoded.array.toList()).isEqualTo(value.array.toList())
        }

        "round-trips UShortArray" {
            givenSchema(ClassWithUShortArray.serializer().descriptor)
            val value = ClassWithUShortArray(ushortArrayOf(0u, 1u, UShort.MAX_VALUE, 1234u))
            val decoded = schema.decodeFromByteArray(
                ClassWithUShortArray.serializer(),
                schema.encodeToByteArray(ClassWithUShortArray.serializer(), value)
            )
            assertThat(decoded.array.toList()).isEqualTo(value.array.toList())
        }

        "round-trips map with value class values" {
            givenSchema(ClassWithMapOfValueClass.serializer().descriptor)
            verifyConversion(
                ClassWithMapOfValueClass(mapOf(1 to UIntWrapper(2u), 3 to UIntWrapper(4u))),
                "1: { 1: 1 2: 2 } 1: { 1: 3 2: 4 }"
            )
        }
    }
}) {
    @Serializable
    data class ClassWithString(@ProtoNumber(1) val string: String)

    @Serializable
    data class ClassWithNullableString(@ProtoNumber(1) val string: String?)

    @Serializable
    data class ClassWithNestedString(@ProtoNumber(1) val nested: ClassWithString)

    @Serializable
    data class Pair(@ProtoNumber(1) val a: Int, @ProtoNumber(2) val b: Int)

    @Serializable
    data class ClassWithNestedPair(@ProtoNumber(1) val pair: Pair)

    @Serializable
    data class ClassWithListOfInt(@ProtoNumber(1) val list: List<Int>)

    @Serializable
    class ClassWithBytes(@ProtoNumber(1) val bytes: ByteArray) {
        override fun equals(other: Any?) = other is ClassWithBytes && bytes.contentEquals(other.bytes)
        override fun hashCode() = bytes.contentHashCode()
        override fun toString() = "ClassWithBytes(${bytes.contentToString()})"
    }

    @Serializable
    class ClassWithUIntArray(@ProtoNumber(1) val array: UIntArray)

    @Serializable
    class ClassWithULongArray(@ProtoNumber(1) val array: ULongArray)

    @Serializable
    class ClassWithUShortArray(@ProtoNumber(1) val array: UShortArray)

    @Serializable
    @kotlin.jvm.JvmInline
    value class UIntWrapper(val value: UInt)

    @Serializable
    data class ClassWithMapOfValueClass(@ProtoNumber(1) val map: Map<Int, UIntWrapper>)
}

@Serializable
data class ClassWithNarrowIntegers(
    @ProtoNumber(1) val byte: Byte = 0,
    @ProtoNumber(2) val short: Short = 0,
    @ProtoNumber(3) val char: Char = Char.MIN_VALUE,
    @ProtoNumber(4) val ubyte: UByte = 0u,
    @ProtoNumber(5) val shorts: List<Short> = emptyList(),
    @ProtoNumber(6) val chars: List<Char> = emptyList()
)
