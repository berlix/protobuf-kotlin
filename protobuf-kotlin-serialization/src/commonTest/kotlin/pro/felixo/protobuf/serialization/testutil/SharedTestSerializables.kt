package pro.felixo.protobuf.serialization.testutil

import kotlinx.serialization.Serializable
import pro.felixo.protobuf.serialization.ProtoDefaultEnumValue
import pro.felixo.protobuf.serialization.ProtoNumber

@Serializable
class EmptyClass {
    override fun equals(other: Any?): Boolean = other != null && this::class == other::class
    override fun hashCode(): Int = 1
}

@Serializable
data class SimpleClass(@ProtoNumber(1) val value: Int)

@Serializable
enum class EnumClass {
    @ProtoDefaultEnumValue
    A,
    @ProtoNumber(1)
    B,
    @ProtoNumber(2)
    C
}

@Serializable
data class ClassWithNullableEnumClassMember(@ProtoNumber(1) val enum: EnumClass?)

@Serializable
sealed class SealedTopClass

@Serializable
@ProtoNumber(2)
data class SealedLevel2LeafClassA(
    @ProtoNumber(1)
    val int: Int
) : SealedTopClass()

@Serializable
@ProtoNumber(3)
data class SealedLevel2LeafClassB(
    @ProtoNumber(1)
    val intermediate: SealedLevel2Class
) : SealedTopClass()

@Serializable
sealed class SealedLevel2Class: SealedTopClass()

@Serializable
@ProtoNumber(4)
data class SealedLevel3LeafClass(
    @ProtoNumber(1)
    val top: SealedTopClass
) : SealedLevel2Class()
