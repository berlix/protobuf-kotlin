package pro.felixo.protobuf.serialization.integrationtests

import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.StringSpec
import kotlinx.serialization.Serializable
import pro.felixo.protobuf.serialization.testutil.IntegrationTestUtil
import pro.felixo.protobuf.serialization.testutil.SimpleClass

/**
 * Tests how the decoder deals with input that it would not produce itself, but which is valid according to the
 * protobuf encoding spec (https://protobuf.dev/programming-guides/encoding/), e.g. fields that appear multiple times.
 */
class DecodingSemanticsIntegrationTest : StringSpec({
    isolationMode = IsolationMode.InstancePerTest
    with (IntegrationTestUtil()) {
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
    }
}) {
    @Serializable
    data class ClassWithString(val string: String)

    @Serializable
    data class ClassWithNullableString(val string: String?)

    @Serializable
    data class ClassWithNestedString(val nested: ClassWithString)

    @Serializable
    data class Pair(val a: Int, val b: Int)

    @Serializable
    data class ClassWithNestedPair(val pair: Pair)

    @Serializable
    data class ClassWithListOfInt(val list: List<Int>)

    @Serializable
    class ClassWithBytes(val bytes: ByteArray) {
        override fun equals(other: Any?) = other is ClassWithBytes && bytes.contentEquals(other.bytes)
        override fun hashCode() = bytes.contentHashCode()
        override fun toString() = "ClassWithBytes(${bytes.contentToString()})"
    }
}
