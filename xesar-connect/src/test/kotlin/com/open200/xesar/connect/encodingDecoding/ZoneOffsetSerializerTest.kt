package com.open200.xesar.connect.encodingDecoding

import com.open200.xesar.connect.utils.ZoneOffsetSerializer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.equals.shouldBeEqual
import java.time.ZoneOffset
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.assertThrows

class ZoneOffsetSerializerTest :
    FunSpec(
        {
            val offset = ZoneOffset.ofHours(2)

            test("serialize ZoneOffset as its ID") {
                Json.encodeToString(ZoneOffsetSerializer, offset).shouldBeEqual("\"+02:00\"")
            }

            test("deserialize ZoneOffset from its ID") {
                Json.decodeFromString(ZoneOffsetSerializer, "\"+02:00\"").shouldBeEqual(offset)
            }

            test("deserialize ZoneOffset from its total seconds") {
                Json.decodeFromString(ZoneOffsetSerializer, "7200").shouldBeEqual(offset)
            }

            test("deserialize ZoneOffset from an object with totalSeconds") {
                Json.decodeFromString(
                        ZoneOffsetSerializer,
                        "{\"totalSeconds\":7200,\"id\":\"+02:00\"}",
                    )
                    .shouldBeEqual(offset)
            }

            test("deserialize ZoneOffset from an object with only an id") {
                Json.decodeFromString(ZoneOffsetSerializer, "{\"id\":\"+02:00\"}")
                    .shouldBeEqual(offset)
            }

            test("deserialize ZoneOffset from an object without totalSeconds or id fails") {
                assertThrows<SerializationException> {
                    Json.decodeFromString(ZoneOffsetSerializer, "{\"rules\":{}}")
                }
            }
        },
    )
