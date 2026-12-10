package pro.felixo.protobuf.serialization

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialInfo

/**
 * Specifies a proto number, which is required (proto numbers are never assigned automatically):
 *
 * - on every property of a serializable class: the field number, which must be in [1, 19000) or [20000, 536870911],
 * - on every enum value except the [ProtoDefaultEnumValue]: the enum value's number, which must be > 0,
 * - on every sub-type of a polymorphic type (on the class): the field number of the sub-type in the `oneof` that
 *   represents the polymorphic type.
 */
@SerialInfo
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@OptIn(ExperimentalSerializationApi::class)
public annotation class ProtoNumber(val number: Int)

@SerialInfo
@Target(AnnotationTarget.PROPERTY)
@OptIn(ExperimentalSerializationApi::class)
public annotation class ProtoListItem(
    val integerType: IntegerType = IntegerType.Default,
    val messageName: String = "",
    val fieldName: String = "value",
    val fieldNumber: Int = 1,
)

@SerialInfo
@Target(AnnotationTarget.PROPERTY)
@OptIn(ExperimentalSerializationApi::class)
@Suppress("LongParameterList")
public annotation class ProtoMapEntry(
    val messageName: String = "",
    val keyName: String = "key",
    val keyNumber: Int = 1,
    val keyIntegerType: IntegerType = IntegerType.Default,
    val valueName: String = "value",
    val valueNumber: Int = 2,
    val valueIntegerType: IntegerType = IntegerType.Default
)

/**
 * Marks the default value of an enum, which is assigned the number 0. Every enum must have exactly one default value,
 * as required by proto3. It is used when a field of the enum's type is absent or has a number that is not known.
 *
 * Adding a default value to an enum does not change the numbers of its other values.
 */
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
@OptIn(ExperimentalSerializationApi::class)
public annotation class ProtoDefaultEnumValue

@SerialInfo
@Target(AnnotationTarget.PROPERTY)
@OptIn(ExperimentalSerializationApi::class)
public annotation class ProtoIntegerType(val type: IntegerType)

public enum class IntegerType {
    /**
     * Uses variable-length encoding. Inefficient for encoding negative numbers – if your field is likely to have
     * negative values, use [Signed] instead.
     */
    Default,

    /**
     * Uses variable-length encoding.
     */
    Unsigned,

    /**
     * Uses variable-length encoding. Signed int value. This more efficiently encodes negative numbers than [Default].
     */
    Signed,

    /**
     * Uses fixed-length encoding.
     *
     * In the case of 32-bit numbers: Always four bytes. More efficient than [Unsigned] if values are often greater
     * than 2^28.
     *
     * In the case of 64-bit numbers: Always eight bytes. More efficient than [Unsigned] if values are often greater
     * than 2^56.
     */
    Fixed,

    /**
     * Uses fixed-length encoding.
     *
     * In the case of 32-bit numbers: Always four bytes.
     *
     * In the case of 64-bit numbers: Always eight bytes.
     */
    SignedFixed
}
