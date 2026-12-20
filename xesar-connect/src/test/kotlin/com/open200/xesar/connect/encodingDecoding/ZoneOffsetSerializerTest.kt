package com.open200.xesar.connect.encodingDecoding

import com.open200.xesar.connect.utils.ZoneOffsetSerializer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.equals.shouldBeEqual
import java.time.ZoneOffset
import kotlinx.serialization.json.Json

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

            test("deserialize UTC from its ID Z") {
                Json.decodeFromString(ZoneOffsetSerializer, "\"Z\"").shouldBeEqual(ZoneOffset.UTC)
            }
        },
    )
