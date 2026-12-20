package com.open200.xesar.connect.encodingDecoding

import com.open200.xesar.connect.messages.MobileServiceMode
import com.open200.xesar.connect.messages.TimeSerie
import com.open200.xesar.connect.messages.Weekday
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json

class FallbackEnumSerializerTest :
    FunSpec(
        {
            test("decoding a known value") {
                Json.decodeFromString<Weekday>("\"MONDAY\"").shouldBe(Weekday.MONDAY)
            }

            test("decoding an unknown value falls back to UNRECOGNIZED") {
                Json.decodeFromString<Weekday>("\"SOMEDAY\"").shouldBe(Weekday.UNRECOGNIZED)
            }

            test("encoding a value uses its name") {
                Json.encodeToString(Weekday.FRIDAY).shouldBe("\"FRIDAY\"")
            }

            test("encoding UNRECOGNIZED keeps decoded messages encodable") {
                Json.encodeToString(Weekday.UNRECOGNIZED).shouldBe("\"UNRECOGNIZED\"")
                Json.decodeFromString<Weekday>("\"UNRECOGNIZED\"").shouldBe(Weekday.UNRECOGNIZED)
            }

            test("values with a different name in the JSON are mapped both ways") {
                Json.encodeToString(MobileServiceMode.SELF_SERVICE).shouldBe("\"self-service\"")
                Json.decodeFromString<MobileServiceMode>("\"xms\"").shouldBe(MobileServiceMode.XMS)
                Json.decodeFromString<MobileServiceMode>("\"SELF_SERVICE\"")
                    .shouldBe(MobileServiceMode.UNRECOGNIZED)
            }

            test("an unknown value in a list doesn't break the list") {
                Json.decodeFromString<TimeSerie>(
                        "{\"times\":[],\"days\":[\"MONDAY\",\"SOMEDAY\"]}",
                    )
                    .days
                    .shouldBe(listOf(Weekday.MONDAY, Weekday.UNRECOGNIZED))
            }
        },
    )
