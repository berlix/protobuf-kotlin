package pro.felixo.protobuf.schemadocument.validation

import assertk.assertThat
import io.kotest.core.spec.style.StringSpec
import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.FieldRule
import pro.felixo.protobuf.Identifier
import pro.felixo.protobuf.schemadocument.EnumDeclaration
import pro.felixo.protobuf.schemadocument.FieldDeclaration
import pro.felixo.protobuf.schemadocument.FieldType
import pro.felixo.protobuf.schemadocument.MessageDeclaration
import pro.felixo.protobuf.schemadocument.OneOfDeclaration
import pro.felixo.protobuf.schemadocument.SchemaDocument

class ValidationsTest : StringSpec({

    fun assertValidation(
        schema: SchemaDocument,
        errors: (ValidationScope) -> Array<ValidationError>
    ) = assertThat(validate(schema)).isEquivalentTo(resultOf(*errors(ValidationScope(schema, null))))

    fun assertValidation(
        message: MessageDeclaration,
        errors: (ValidationScope) -> Array<ValidationError>
    ) = assertThat(testScope.validate(message)).isEquivalentTo(resultOf(*errors(testScope.sub(message))))

    fun assertValidation(
        oneOf: OneOfDeclaration,
        errors: (ValidationScope) -> Array<ValidationError>
    ) = assertThat(testScope.validate(oneOf)).isEquivalentTo(resultOf(*errors(testScope.sub(oneOf))))

    fun assertValidation(
        field: FieldDeclaration,
        errors: (ValidationScope) -> Array<ValidationError>
    ) {
        val scope = testScope.sub(field)
        assertThat(testScope.validate(field)).isEquivalentTo(resultOf(*errors(scope)))
    }

    fun assertValidation(
        enum: EnumDeclaration,
        errors: (ValidationScope) -> Array<ValidationError>
    ) = assertThat(testScope.validate(enum)).isEquivalentTo(resultOf(*errors(testScope.sub(enum))))

    "validates identifiers" {
        listOf(
            "" to false,
            "." to false,
            "a.b" to false,
            "1" to false,
            "1a" to false,
            "1_" to false,
            "_" to true,
            "_a" to true,
            "_1" to true,
            "a" to true,
            "a1" to true,
            "a_" to true,
            "_1a2b3c_" to true,
        ).forEach { (name, valid) ->
            val identifier = Identifier(name)
            assertThat(testScope.validate(identifier)).isEquivalentTo(
                resultOf(
                    ValidationError.InvalidIdentifier(testScope, identifier).takeIf { !valid }
                )
            )
        }
    }

    "validates field numbers" {
        listOf(
            Int.MIN_VALUE to false,
            -1_000_000_000 to false,
            -100_000_000 to false,
            -10_000_000 to false,
            -1_000_000 to false,
            -100_000 to false,
            -10_000 to false,
            -1_000 to false,
            -100 to false,
            -10 to false,
            -1 to false,
            0 to false,
            1 to true,
            10 to true,
            100 to true,
            1_000 to true,
            10_000 to true,
            18_999 to true,
            19_000 to false,
            19_999 to false,
            20_000 to true,
            100_000 to true,
            1_000_000 to true,
            10_000_000 to true,
            100_000_000 to true,
            536_870_911 to true,
            536_870_912 to false,
            1_000_000_000 to false,
            Int.MAX_VALUE to false,
        ).forEach { (int, valid) ->
            val number = FieldNumber(int)
            assertThat(testScope.validate(number)).isEquivalentTo(
                resultOf(
                    ValidationError.InvalidFieldNumber(testScope, number).takeIf { !valid }
                )
            )
        }
    }

    "validates enum values" {
        listOf(
            EnumValue(invalidIdentifier, 1) to ValidationError.InvalidIdentifier(testScope, invalidIdentifier),
            EnumValue(validIdentifier, Int.MIN_VALUE) to null,
            EnumValue(validIdentifier, -1) to null,
            EnumValue(validIdentifier, 0) to null,
            EnumValue(validIdentifier, 1) to null,
            EnumValue(validIdentifier, 19_500) to null,
            EnumValue(validIdentifier, Int.MAX_VALUE) to null,
        ).forEach { (value, error) ->
            assertThat(testScope.validate(value)).isEquivalentTo(resultOf(error))
        }
    }

    "validates enums" {
        assertValidation(
            EnumDeclaration(
                invalidIdentifier,
                emptyList(),
                reservedNames = listOf(invalidIdentifier2)
            )
        ) { scope: ValidationScope ->
            arrayOf(
                ValidationError.InvalidIdentifier(scope, invalidIdentifier),
                ValidationError.EnumContainsNoValues(scope),
                ValidationError.InvalidIdentifier(scope, invalidIdentifier2),
            )
        }

        assertValidation(
            EnumDeclaration(
                validIdentifier,
                listOf(
                    EnumValue(invalidIdentifier, 1),
                    EnumValue(validIdentifier, 1),
                    EnumValue(validIdentifier, 2),
                    EnumValue(validIdentifier2, 3),
                    EnumValue(validIdentifier3, 3),
                ),
                allowAlias = false,
                reservedNames = listOf(validIdentifier2, validIdentifier3),
                reservedNumbers = listOf(1..1, 2..3)
            )
        ) { scope: ValidationScope ->
            arrayOf(
                ValidationError.InvalidIdentifier(scope, invalidIdentifier),
                ValidationError.FirstEnumIsNotDefaultValue(scope),
                ValidationError.DuplicateEnumValueName(scope, validIdentifier),
                ValidationError.DuplicateEnumValueNumber(scope, 1),
                ValidationError.DuplicateEnumValueNumber(scope, 3),
                ValidationError.ReservedEnumValueName(scope, validIdentifier2),
                ValidationError.ReservedEnumValueName(scope, validIdentifier3),
                ValidationError.ReservedEnumValueNumber(scope, 1),
                ValidationError.ReservedEnumValueNumber(scope, 1),
                ValidationError.ReservedEnumValueNumber(scope, 2),
                ValidationError.ReservedEnumValueNumber(scope, 3),
                ValidationError.ReservedEnumValueNumber(scope, 3),
            )
        }

        assertValidation(
            EnumDeclaration(
                validIdentifier,
                listOf(
                    EnumValue(validIdentifier, 0),
                    EnumValue(validIdentifier2, 1),
                    EnumValue(validIdentifier3, 1),
                ),
                allowAlias = true,
                reservedNames = listOf(validIdentifier4),
                reservedNumbers = listOf(2..3)
            )
        ) { emptyArray() }

        assertValidation(
            EnumDeclaration(
                validIdentifier,
                listOf(EnumValue(validIdentifier, 0))
            )
        ) { emptyArray() }
    }

    "validates fields" {
        assertValidation(
            FieldDeclaration(
                validIdentifier,
                FieldType.Int32,
                FieldNumber(1),
                FieldRule.Singular
            )
        ) { emptyArray() }

        assertValidation(
            FieldDeclaration(
                invalidIdentifier,
                FieldType.Reference(listOf(invalidIdentifier2)),
                FieldNumber(0),
                FieldRule.Optional
            )
        ) { scope ->
            arrayOf(
                ValidationError.InvalidIdentifier(scope, invalidIdentifier),
                ValidationError.InvalidIdentifier(scope, invalidIdentifier2),
                ValidationError.InvalidFieldNumber(scope, FieldNumber(0)),
            )
        }

        assertValidation(
            FieldDeclaration(
                validIdentifier,
                FieldType.Reference(emptyList()),
                FieldNumber(1),
                FieldRule.Repeated
            )
        ) { scope ->
            arrayOf(
                ValidationError.EmptyReference(scope)
            )
        }
    }

    "validates oneofs" {
        assertValidation(
            OneOfDeclaration(
                validIdentifier,
                listOf(
                    FieldDeclaration(
                        validIdentifier2,
                        FieldType.Int32,
                        FieldNumber(1),
                        FieldRule.Singular
                    ),
                    FieldDeclaration(
                        validIdentifier3,
                        FieldType.UInt64,
                        // Note it is not the responsibility of the oneof validation to prevent duplicate field numbers,
                        // since this is covered by the message validation.
                        FieldNumber(1),
                        FieldRule.Singular
                    ),
                )
            )
        ) { emptyArray() }

        assertValidation(
            OneOfDeclaration(validIdentifier, emptyList())
        ) { scope ->
            arrayOf(ValidationError.OneOfWithoutFields(scope))
        }

        val invalidField = FieldDeclaration(
            invalidIdentifier2,
            FieldType.Int32,
            FieldNumber(2),
            FieldRule.Singular
        )
        assertValidation(
            OneOfDeclaration(
                invalidIdentifier,
                listOf(
                    FieldDeclaration(
                        validIdentifier,
                        FieldType.Int32,
                        FieldNumber(1),
                        FieldRule.Repeated
                    ),
                    invalidField
                )
            )
        ) { scope ->
            arrayOf(
                ValidationError.InvalidIdentifier(scope, invalidIdentifier),
                ValidationError.InvalidIdentifier(scope.sub(invalidField), invalidIdentifier2),
                ValidationError.RepeatedFieldInOneOf(scope, validIdentifier),
            )
        }
    }

    "validates messages" {
        assertValidation(
            MessageDeclaration(validIdentifier)
        ) { emptyArray() }

        assertValidation(
            MessageDeclaration(
                validIdentifier,
                listOf(
                    FieldDeclaration(
                        validIdentifier2,
                        FieldType.Int32,
                        FieldNumber(1),
                        FieldRule.Singular
                    ),
                    OneOfDeclaration(
                        validIdentifier3,
                        listOf(
                            FieldDeclaration(
                                validIdentifier3,
                                FieldType.Int32,
                                FieldNumber(2),
                                FieldRule.Singular
                            )
                        )
                    ),
                ),
                listOf(
                    MessageDeclaration(
                        validIdentifier4,
                        listOf(
                            FieldDeclaration(
                                validIdentifier4,
                                FieldType.Int32,
                                FieldNumber(1),
                                FieldRule.Singular
                            )
                        )
                    )
                ),
                listOf(validIdentifier4),
                listOf(
                    3..8,
                )
            )
        ) { emptyArray() }

        val invalidField1 = FieldDeclaration(
            invalidIdentifier2,
            FieldType.Int32,
            FieldNumber(2),
            FieldRule.Singular
        )
        val invalidField2 = FieldDeclaration(
            invalidIdentifier4,
            FieldType.Int32,
            FieldNumber(1),
            FieldRule.Singular
        )
        val invalidOneOf = OneOfDeclaration(
            invalidIdentifier3,
            listOf(invalidField2)
        )
        val invalidSubType = MessageDeclaration(invalidIdentifier5, emptyList())

        assertValidation(
            MessageDeclaration(
                invalidIdentifier,
                listOf(
                    FieldDeclaration(
                        validIdentifier,
                        FieldType.Int32,
                        FieldNumber(1),
                        FieldRule.Singular
                    ),
                    invalidField1,
                    invalidOneOf,
                ),
                listOf(invalidSubType),
                listOf(validIdentifier, invalidIdentifier5),
                listOf(2..2)
            )
        ) { scope ->
            arrayOf(
                ValidationError.InvalidIdentifier(scope, invalidIdentifier),
                ValidationError.InvalidIdentifier(scope.sub(invalidField1), invalidIdentifier2),
                ValidationError.InvalidIdentifier(scope.sub(invalidOneOf).sub(invalidField2), invalidIdentifier4),
                ValidationError.InvalidIdentifier(scope.sub(invalidOneOf), invalidIdentifier3),
                ValidationError.InvalidIdentifier(scope.sub(invalidSubType), invalidIdentifier5),
                ValidationError.DuplicateFieldNumber(scope, FieldNumber(1)),
                ValidationError.InvalidIdentifier(scope, invalidIdentifier5),
                ValidationError.ReservedFieldName(scope, validIdentifier),
                ValidationError.ReservedFieldNumber(scope, FieldNumber(2)),
            )
        }
    }

    "validates schemas" {
        assertValidation(
            SchemaDocument()
        ) { emptyArray() }

        assertValidation(
            SchemaDocument(
                listOf(
                    MessageDeclaration(validIdentifier)
                )
            )
        ) { emptyArray() }

        val invalidMessage1 = MessageDeclaration(invalidIdentifier)
        val invalidMessage2 = MessageDeclaration(invalidIdentifier2)
        assertValidation(
            SchemaDocument(
                listOf(
                    invalidMessage1,
                    invalidMessage2,
                )
            )
        ) { scope ->
            arrayOf(
                ValidationError.InvalidIdentifier(scope.sub(invalidMessage1), invalidIdentifier),
                ValidationError.InvalidIdentifier(scope.sub(invalidMessage2), invalidIdentifier2)
            )
        }
    }

})
