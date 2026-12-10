package pro.felixo.protobuf.serialization.generation.internal

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.kotest.core.spec.style.StringSpec
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element

class UtilTest : StringSpec({
    val int = PrimitiveSerialDescriptor("Int", PrimitiveKind.INT)
    val string = PrimitiveSerialDescriptor("String", PrimitiveKind.STRING)

    val oneElement = buildClassSerialDescriptor("a.Same") { element("x", int) }
    val oneElementCopy = buildClassSerialDescriptor("b.Same") { element("x", int) }
    val twoElements = buildClassSerialDescriptor("c.Same") {
        element("x", int)
        element("y", int)
    }
    val differentName = buildClassSerialDescriptor("d.Same") { element("z", int) }
    val differentType = buildClassSerialDescriptor("e.Same") { element("x", string) }

    "descriptor is compatible with itself" {
        assertThat(oneElement.isCompatibleWith(oneElement)).isTrue()
    }

    "descriptors with equal elements are compatible" {
        assertThat(oneElement.isCompatibleWith(oneElementCopy)).isTrue()
        assertThat(oneElementCopy.isCompatibleWith(oneElement)).isTrue()
    }

    "descriptors with different number of elements are incompatible" {
        assertThat(oneElement.isCompatibleWith(twoElements)).isFalse()
        assertThat(twoElements.isCompatibleWith(oneElement)).isFalse()
    }

    "descriptors with different element names are incompatible" {
        assertThat(oneElement.isCompatibleWith(differentName)).isFalse()
    }

    "descriptors with different element types are incompatible" {
        assertThat(oneElement.isCompatibleWith(differentType)).isFalse()
    }

    "descriptors of different kinds are incompatible" {
        assertThat(int.isCompatibleWith(string)).isFalse()
    }
})
