package pro.felixo.protobuf.serialization.util

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor

private val polymorphicNamePattern = Regex("""^kotlinx\.serialization\.Polymorphic<(.*)>\??""")

internal fun simpleTypeName(descriptor: SerialDescriptor): String =
    fullTypeName(descriptor).substringAfterLast('.')

@OptIn(ExperimentalSerializationApi::class)
private fun fullTypeName(descriptor: SerialDescriptor): String =
    (polymorphicNamePattern.find(descriptor.serialName)?.groupValues?.get(1)
        ?: descriptor.serialName).removeSuffix("?")

@Suppress("UNCHECKED_CAST")
internal inline fun <reified T : Any> List<*>.castItems(): List<T> {
    require(all { it is T })
    return this as List<T>
}

internal fun <T, C : Iterable<T>> C.requireNoDuplicates(message: (duplicate: T) -> String): C {
    val seen = mutableSetOf<T>()
    forEach {
        require(seen.add(it)) { message(it) }
    }
    return this
}

internal inline fun <T> Boolean.then(value: () -> T): T? = if (this) value() else null
