package pro.felixo.protobuf.serialization.integrationtests

import assertk.assertThat
import assertk.assertFailure
import assertk.assertions.isEmpty
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import io.kotest.core.spec.style.StringSpec
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.serializer
import pro.felixo.protobuf.serialization.EncodingSchema
import pro.felixo.protobuf.serialization.IntegerType
import pro.felixo.protobuf.serialization.ProtoDefaultEnumValue
import pro.felixo.protobuf.serialization.ProtoIntegerType
import pro.felixo.protobuf.serialization.ProtoNumber
import pro.felixo.protobuf.serialization.generation.encodingSchema
import pro.felixo.protobuf.serialization.testutil.SimpleClass
import kotlin.random.Random

/**
 * Verifies that decoding input that is malformed, or that does not match the schema, either succeeds or fails with a
 * [SerializationException], but never fails with any other exception.
 */
class MalformedInputIntegrationTest : StringSpec({
    val schema = encodingSchema(SAMPLES.map { it.serializer.descriptor })

    "random bytes" {
        val random = Random(SEED)
        verifyNoUnexpectedExceptions(schema) {
            List(ITERATIONS) { random.nextBytes(random.nextInt(MAX_RANDOM_LENGTH)) }
        }
    }

    "mutations of valid input" {
        val random = Random(SEED)
        verifyNoUnexpectedExceptions(schema) {
            SAMPLES.flatMap { sample ->
                val valid = sample.encode(schema)
                List(ITERATIONS / SAMPLES.size) { random.mutate(valid) }
            }
        }
    }

    "valid input of a different type" {
        verifyNoUnexpectedExceptions(schema) { SAMPLES.map { it.encode(schema) } }
    }

    "fails with SerializationException for unexpected wire type" {
        // field 1 (int32) as fixed32
        assertFailure { schema.decodeFromByteArray<FuzzNested>(byteArrayOf(0x0d, 1, 0, 0, 0)) }
            .isInstanceOf<SerializationException>()
            .messageContains("Cannot decode int32 from fixed32")
    }

    "fails with SerializationException for truncated input" {
        // field 1 (int32) with an unterminated varint
        assertFailure { schema.decodeFromByteArray<FuzzNested>(byteArrayOf(0x08, 0x80.toByte())) }
            .isInstanceOf<SerializationException>()
            .messageContains("Malformed protobuf data")
    }

    "fails with SerializationException for embedded message with unexpected wire type" {
        // field 2 (message) as varint
        assertFailure { schema.decodeFromByteArray<FuzzNested>(byteArrayOf(0x10, 1)) }
            .isInstanceOf<SerializationException>()
            .messageContains("Cannot decode embedded message from varint")
    }

    "fails with SerializationException for missing value of polymorphic type" {
        assertFailure { schema.decodeFromByteArray<FuzzPolymorphic>(byteArrayOf()) }
            .isInstanceOf<SerializationException>()
            .messageContains("Missing value of polymorphic type")
    }

    "fails with SerializationException for unknown sub-type of polymorphic type" {
        // field 1 (polymorphic) containing field 3, which is not a sub-type
        assertFailure { schema.decodeFromByteArray<FuzzPolymorphic>(byteArrayOf(0x0a, 2, 0x1a, 0)) }
            .isInstanceOf<SerializationException>()
            .messageContains("Unknown field number for polymorphic type: 3")
    }

    "fails with SerializationException for type that is not part of the schema" {
        assertFailure { schema.decodeFromByteArray<SimpleClass>(byteArrayOf()) }
            .isInstanceOf<SerializationException>()
        assertFailure { schema.encodeToByteArray(SimpleClass(1)) }
            .isInstanceOf<SerializationException>()
    }
})

private fun verifyNoUnexpectedExceptions(schema: EncodingSchema, inputs: () -> List<ByteArray>) {
    val unexpected = inputs().flatMap { input ->
        SAMPLES.mapNotNull { sample ->
            try {
                val _ = schema.decodeFromByteArray(sample.serializer, input)
                null
            } catch (_: SerializationException) {
                null
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                "${sample.serializer.descriptor.serialName} from ${input.toHex()}: $e"
            }
        }
    }
    assertThat(unexpected.distinctBy { it.substringAfter(": ").substringBefore(":") }).isEmpty()
}

private fun Random.mutate(bytes: ByteArray): ByteArray = when (nextInt(4)) {
    0 -> if (bytes.isEmpty()) bytes else bytes.copyOf().also { it[nextInt(it.size)] = nextInt().toByte() }
    1 -> bytes.copyOf(nextInt(bytes.size + 1))
    2 -> nextInt(bytes.size + 1).let { i -> bytes.copyOf(i) + nextInt().toByte() + bytes.copyOfRange(i, bytes.size) }
    else -> if (bytes.isEmpty()) bytes else nextInt(bytes.size).let { i ->
        bytes.copyOf(i) + bytes.copyOfRange(i + 1, bytes.size)
    }
}

private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

private class Sample<T>(val serializer: KSerializer<T>, val value: T) {
    fun encode(schema: EncodingSchema): ByteArray = schema.encodeToByteArray(serializer, value)
}

private inline fun <reified T> sample(value: T) = Sample(serializer<T>(), value)

private const val SEED = 42
private const val ITERATIONS = 3000
private const val MAX_RANDOM_LENGTH = 48

@Serializable
private enum class FuzzEnum {
    @ProtoDefaultEnumValue
    DEFAULT,
    @ProtoNumber(1)
    A
}

@Serializable
private data class FuzzNested(@ProtoNumber(1) val value: Int, @ProtoNumber(2) val child: FuzzNested? = null)

@Serializable
private data class FuzzScalars(
    @ProtoNumber(1) val int: Int,
    @ProtoNumber(2) val long: Long,
    @ProtoNumber(3) val float: Float,
    @ProtoNumber(4) val double: Double,
    @ProtoNumber(5) val bool: Boolean,
    @ProtoNumber(6) val string: String,
    @ProtoNumber(7) val bytes: ByteArray,
    @ProtoNumber(8) @ProtoIntegerType(IntegerType.Signed) val sint: Int,
    @ProtoNumber(9) @ProtoIntegerType(IntegerType.Fixed) val fixed: Long,
    @ProtoNumber(10) val enum: FuzzEnum,
    @ProtoNumber(11) val nested: FuzzNested?,
    @ProtoNumber(12) val optionalInt: Int? = null
)

@Serializable
private data class FuzzCollections(
    @ProtoNumber(1) val ints: List<Int>,
    @ProtoNumber(2) val strings: List<String>,
    @ProtoNumber(3) val messages: List<FuzzNested>,
    @ProtoNumber(4) val nullableInts: List<Int?>,
    @ProtoNumber(5) val map: Map<String, Int>,
    @ProtoNumber(6) val messageMap: Map<Int, FuzzNested>,
    @ProtoNumber(7) val optionalList: List<Int>? = null,
    @ProtoNumber(8) val enums: List<FuzzEnum>
)

@Serializable
private sealed interface FuzzSealed

@Serializable
@ProtoNumber(1)
private data class FuzzSealedA(@ProtoNumber(1) val a: Int) : FuzzSealed

@Serializable
@ProtoNumber(2)
private data class FuzzSealedB(@ProtoNumber(1) val b: String) : FuzzSealed

@Serializable
private data class FuzzPolymorphic(
    @ProtoNumber(1) val sealed: FuzzSealed,
    @ProtoNumber(2) val optionalSealed: FuzzSealed? = null
)

private val SAMPLES: List<Sample<*>> = listOf(
    sample(
        FuzzScalars(
            -7, 1L shl 40, 1.5f, -2.25, true, "häh", byteArrayOf(1, 2, 3), -3, 99L, FuzzEnum.A,
            FuzzNested(5, FuzzNested(6)), 8
        )
    ),
    sample(
        FuzzCollections(
            listOf(1, -1, 300), listOf("a", ""), listOf(FuzzNested(1), FuzzNested(2, FuzzNested(3))),
            listOf(4, null), mapOf("x" to 1, "y" to -2), mapOf(7 to FuzzNested(8)), listOf(9),
            listOf(FuzzEnum.A, FuzzEnum.DEFAULT)
        )
    ),
    sample(FuzzPolymorphic(FuzzSealedA(1), FuzzSealedB("b"))),
    sample(FuzzNested(1, FuzzNested(2, FuzzNested(3))))
)
