package pro.felixo.protobuf.wire

import kotlin.jvm.JvmInline

public sealed interface WireValue {
    @JvmInline
    public value class VarInt(public val value: Long) : WireValue
    @JvmInline
    public value class Fixed64(public val value: Long) : WireValue
    @JvmInline
    public value class Len(public val value: WireBuffer) : WireValue
    @JvmInline
    public value class Fixed32(public val value: Int) : WireValue
}
