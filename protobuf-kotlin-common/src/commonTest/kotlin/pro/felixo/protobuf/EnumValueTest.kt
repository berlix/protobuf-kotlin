package pro.felixo.protobuf

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import io.kotest.core.spec.style.StringSpec

class EnumValueTest : StringSpec({
    val a0 = EnumValue(Identifier("A"), 0)
    val b0 = EnumValue(Identifier("B"), 0)
    val a1 = EnumValue(Identifier("A"), 1)

    "orders by number first" {
        assertThat(b0.compareTo(a1)).isLessThan(0)
        assertThat(a1.compareTo(b0)).isGreaterThan(0)
    }

    "orders aliases with the same number by name" {
        assertThat(a0.compareTo(b0)).isLessThan(0)
        assertThat(b0.compareTo(a0)).isGreaterThan(0)
    }

    "is consistent with equals" {
        assertThat(a0.compareTo(EnumValue(Identifier("A"), 0))).isEqualTo(0)
    }

    "sorts aliases deterministically, regardless of input order" {
        assertThat(listOf(a1, b0, a0).sorted()).containsExactly(a0, b0, a1)
        assertThat(listOf(a0, a1, b0).sorted()).containsExactly(a0, b0, a1)
    }
})
