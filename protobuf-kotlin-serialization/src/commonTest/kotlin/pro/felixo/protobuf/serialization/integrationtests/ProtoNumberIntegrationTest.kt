package pro.felixo.protobuf.serialization.integrationtests

import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.StringSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import pro.felixo.protobuf.serialization.ProtoDefaultEnumValue
import pro.felixo.protobuf.serialization.ProtoNumber
import pro.felixo.protobuf.serialization.testutil.IntegrationTestUtil
import kotlin.reflect.typeOf

/**
 * Proto numbers are never assigned automatically: they must be specified explicitly using [ProtoNumber] for every
 * field, enum value (other than the [ProtoDefaultEnumValue]) and polymorphic sub-type.
 */
class ProtoNumberIntegrationTest : StringSpec({
    isolationMode = IsolationMode.InstancePerTest
    with (IntegrationTestUtil()) {
        "creates message with explicit field numbers" {
            givenSchema(ClassWithNumbers.serializer().descriptor)
            verifySchema(
                """
                message ClassWithNumbers {
                    int32 b = 3;
                    int32 a = 7;
                }
                """
            )
            verifyConversion(ClassWithNumbers(1, 2), "7: 1 3: 2")
        }

        "fails for property without number" {
            givenSchema(ClassWithoutNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails if only some properties have numbers" {
            givenSchema(ClassWithSomeNumbers.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for property without number in referenced class" {
            givenSchema(ClassReferencingClassWithoutNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for property without number in class used as list item" {
            givenSchema(ClassWithListOfClassWithoutNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for property without number in class used as map value" {
            givenSchema(ClassWithMapOfClassWithoutNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for duplicate field numbers" {
            givenSchema(ClassWithDuplicateNumbers.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "accepts field numbers at the boundaries of the valid ranges" {
            givenSchema(ClassWithBoundaryNumbers.serializer().descriptor)
            verifyConversion(
                ClassWithBoundaryNumbers(1, 2, 3, 4),
                "1: 1 18999: 2 20000: 3 536870911: 4"
            )
        }

        "fails for field number 0" {
            givenSchema(ClassWithFieldNumber0.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for negative field number" {
            givenSchema(ClassWithNegativeFieldNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for field number in reserved range" {
            givenSchema(ClassWithFieldNumber19000.serializer().descriptor)
            verifySchemaGenerationFails()
            givenSchema(ClassWithFieldNumber19999.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for field number greater than maximum" {
            givenSchema(ClassWithTooLargeFieldNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "creates enum with explicit numbers" {
            givenSchema(ClassWithEnumWithNumbers.serializer().descriptor)
            verifySchema(
                """
                message ClassWithEnumWithNumbers {
                    EnumWithNumbers enum = 1;
                }

                enum EnumWithNumbers {
                    DEFAULT = 0;
                    A = 4;
                    B = 2;
                }
                """
            )
            verifyConversion(ClassWithEnumWithNumbers(EnumWithNumbers.A), "1: 4")
        }

        "fails for enum value without number" {
            givenSchema(ClassWithEnumWithoutNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for non-default enum value with number 0" {
            givenSchema(ClassWithEnumWithZeroNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for duplicate enum value numbers" {
            givenSchema(ClassWithEnumWithDuplicateNumbers.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for sealed sub-type without number" {
            givenSchema(ClassWithSealedTypeWithoutNumbers.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for sealed sub-type with invalid number" {
            givenSchema(ClassWithSealedTypeWithInvalidNumber.serializer().descriptor)
            verifySchemaGenerationFails()
        }

        "fails for open polymorphic sub-type without number" {
            givenSchema(
                typesFromSerializersModule = listOf(typeOf<OpenSuperClass>()),
                serializersModule = SerializersModule {
                    polymorphic(OpenSuperClass::class) {
                        subclass(OpenSubClassWithNumber::class)
                        subclass(OpenSubClassWithoutNumber::class)
                    }
                }
            )
            verifySchemaGenerationFails()
        }

        "creates message for open polymorphic sub-types with numbers" {
            givenSchema(
                typesFromSerializersModule = listOf(typeOf<OpenSuperClass>()),
                serializersModule = SerializersModule {
                    polymorphic(OpenSuperClass::class) {
                        subclass(OpenSubClassWithNumber::class)
                    }
                }
            )
            verifySchema(
                """
                message OpenSuperClass {
                    oneof subtypes {
                        OpenSubClassWithNumber openSubClassWithNumber = 3;
                    }
                }

                message OpenSubClassWithNumber {
                    int32 int = 1;
                }
                """
            )
        }
    }
}) {
    @Serializable
    data class ClassWithNumbers(@ProtoNumber(7) val a: Int, @ProtoNumber(3) val b: Int)

    @Serializable
    data class ClassWithoutNumber(val a: Int)

    @Serializable
    data class ClassWithSomeNumbers(@ProtoNumber(1) val a: Int, val b: Int)

    @Serializable
    data class ClassReferencingClassWithoutNumber(@ProtoNumber(1) val ref: ClassWithoutNumber)

    @Serializable
    data class ClassWithListOfClassWithoutNumber(@ProtoNumber(1) val list: List<ClassWithoutNumber>)

    @Serializable
    data class ClassWithMapOfClassWithoutNumber(@ProtoNumber(1) val map: Map<Int, ClassWithoutNumber>)

    @Serializable
    data class ClassWithDuplicateNumbers(@ProtoNumber(1) val a: Int, @ProtoNumber(1) val b: Int)

    @Serializable
    data class ClassWithBoundaryNumbers(
        @ProtoNumber(1) val a: Int,
        @ProtoNumber(18_999) val b: Int,
        @ProtoNumber(20_000) val c: Int,
        @ProtoNumber(536_870_911) val d: Int
    )

    @Serializable
    data class ClassWithFieldNumber0(@ProtoNumber(0) val a: Int)

    @Serializable
    data class ClassWithNegativeFieldNumber(@ProtoNumber(-1) val a: Int)

    @Serializable
    data class ClassWithFieldNumber19000(@ProtoNumber(19_000) val a: Int)

    @Serializable
    data class ClassWithFieldNumber19999(@ProtoNumber(19_999) val a: Int)

    @Serializable
    data class ClassWithTooLargeFieldNumber(@ProtoNumber(536_870_912) val a: Int)

    @Serializable
    enum class EnumWithNumbers {
        @ProtoNumber(4)
        A,
        @ProtoDefaultEnumValue
        DEFAULT,
        @ProtoNumber(2)
        B
    }

    @Serializable
    data class ClassWithEnumWithNumbers(@ProtoNumber(1) val enum: EnumWithNumbers)

    @Serializable
    enum class EnumWithoutNumber {
        @ProtoDefaultEnumValue
        DEFAULT,
        A
    }

    @Serializable
    data class ClassWithEnumWithoutNumber(@ProtoNumber(1) val enum: EnumWithoutNumber)

    @Serializable
    enum class EnumWithZeroNumber {
        @ProtoDefaultEnumValue
        DEFAULT,
        @ProtoNumber(0)
        A
    }

    @Serializable
    data class ClassWithEnumWithZeroNumber(@ProtoNumber(1) val enum: EnumWithZeroNumber)

    @Serializable
    enum class EnumWithDuplicateNumbers {
        @ProtoDefaultEnumValue
        DEFAULT,
        @ProtoNumber(1)
        A,
        @ProtoNumber(1)
        B
    }

    @Serializable
    data class ClassWithEnumWithDuplicateNumbers(@ProtoNumber(1) val enum: EnumWithDuplicateNumbers)

    @Serializable
    sealed interface SealedTypeWithoutNumbers

    @Serializable
    data class SealedSubTypeWithoutNumber(@ProtoNumber(1) val int: Int) : SealedTypeWithoutNumbers

    @Serializable
    @ProtoNumber(1)
    data class SealedSubTypeWithNumber(@ProtoNumber(1) val int: Int) : SealedTypeWithoutNumbers

    @Serializable
    data class ClassWithSealedTypeWithoutNumbers(@ProtoNumber(1) val value: SealedTypeWithoutNumbers)

    @Serializable
    sealed interface SealedTypeWithInvalidNumber

    @Serializable
    @ProtoNumber(19_500)
    data class SealedSubTypeWithInvalidNumber(@ProtoNumber(1) val int: Int) : SealedTypeWithInvalidNumber

    @Serializable
    data class ClassWithSealedTypeWithInvalidNumber(@ProtoNumber(1) val value: SealedTypeWithInvalidNumber)

    interface OpenSuperClass

    @Serializable
    @ProtoNumber(3)
    data class OpenSubClassWithNumber(@ProtoNumber(1) val int: Int) : OpenSuperClass

    @Serializable
    data class OpenSubClassWithoutNumber(@ProtoNumber(1) val int: Int) : OpenSuperClass
}
