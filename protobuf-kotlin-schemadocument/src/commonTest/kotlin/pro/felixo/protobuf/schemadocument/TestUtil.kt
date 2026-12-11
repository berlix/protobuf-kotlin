package pro.felixo.protobuf.schemadocument

import pro.felixo.protobuf.EnumValue
import pro.felixo.protobuf.FieldNumber
import pro.felixo.protobuf.FieldRule
import pro.felixo.protobuf.Identifier

val MAXIMAL_SCHEMA = SchemaDocument(
    listOf(
        MessageDeclaration(
            Identifier("EmptyMessage")
        ),
        EnumDeclaration(
            Identifier("MaximalEnum"),
            listOf(
                EnumValue(Identifier("A"), 1),
                EnumValue(Identifier("B"), 0),
                EnumValue(Identifier("C"), 2)
            ),
            true,
            listOf(Identifier("x"), Identifier("y")),
            listOf(10..10, 20..30, 40..Int.MAX_VALUE)
        ),
        MessageDeclaration(
            Identifier("MaximalMessage"),
            listOf(
                FieldDeclaration(
                    Identifier("field1"),
                    FieldType.Bytes,
                    FieldNumber(1)
                ),
                FieldDeclaration(
                    Identifier("field2"),
                    FieldType.SFixed64,
                    FieldNumber(2),
                    FieldRule.Repeated
                ),
                FieldDeclaration(
                    Identifier("field3"),
                    FieldType.Double,
                    FieldNumber(3),
                    FieldRule.Optional
                ),
                FieldDeclaration(
                    Identifier("empty"),
                    FieldType.Reference(listOf(Identifier("EmptyMessage"))),
                    FieldNumber(4)
                ),
                FieldDeclaration(
                    Identifier("nested"),
                    FieldType.Reference(listOf(Identifier("NestedMessage"))),
                    FieldNumber(5),
                    FieldRule.Repeated
                ),
                FieldDeclaration(
                    Identifier("enum"),
                    FieldType.Reference(listOf(Identifier("NestedEnum"))),
                    FieldNumber(6)
                ),
            ),
            listOf(
                EnumDeclaration(
                    Identifier("NestedEnum"),
                    listOf(
                        EnumValue(Identifier("X"), 0)
                    )
                ),
                MessageDeclaration(
                    Identifier("NestedMessage"),
                    listOf(
                        FieldDeclaration(
                            Identifier("field"),
                            FieldType.Float,
                            FieldNumber(1)
                        )
                    )
                )
            ),
            listOf(Identifier("x"), Identifier("y")),
            listOf(10..10, 20..30, 40..Int.MAX_VALUE)
        ),
        EnumDeclaration(
            Identifier("MinimalEnum"),
            listOf(EnumValue(Identifier("Value"), 0))
        ),
        MessageDeclaration(
            Identifier("SmallMessage"),
            listOf(
                FieldDeclaration(
                    Identifier("field"),
                    FieldType.Int32,
                    FieldNumber(1)
                )
            )
        ),

    )
)

const val MAXIMAL_SCHEMA_TEXT = """
syntax = "proto3";

message EmptyMessage {
}

enum MaximalEnum {
  option allow_alias = true;
  reserved 10, 20 to 30, 40 to max;
  reserved "x", "y";
  A = 1;
  B = 0;
  C = 2;
}

message MaximalMessage {
  enum NestedEnum {
    X = 0;
  }
  message NestedMessage {
    float field = 1;
  }
  reserved 10, 20 to 30, 40 to max;
  reserved "x", "y";
  bytes field1 = 1;
  repeated sfixed64 field2 = 2;
  optional double field3 = 3;
  EmptyMessage empty = 4;
  repeated NestedMessage nested = 5;
  NestedEnum enum = 6;
}

enum MinimalEnum {
  Value = 0;
}

message SmallMessage {
  int32 field = 1;
}
"""
