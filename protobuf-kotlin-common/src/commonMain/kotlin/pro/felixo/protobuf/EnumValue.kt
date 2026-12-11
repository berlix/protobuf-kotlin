package pro.felixo.protobuf

/**
 * Represents a Protobuf enum value, consisting of a name and a number.
 *
 * Enum values are ordered by number, and values with the same number (aliases) by name, so that the ordering is
 * consistent with [equals].
 */
public data class EnumValue(
    val name: Identifier,
    val number: Int
) : Comparable<EnumValue> {
    override fun compareTo(other: EnumValue): Int = compareValuesBy(this, other, { it.number }, { it.name })
}
