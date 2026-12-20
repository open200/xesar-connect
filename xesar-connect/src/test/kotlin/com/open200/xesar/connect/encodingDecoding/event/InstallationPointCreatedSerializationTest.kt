package com.open200.xesar.connect.encodingDecoding.event

import com.open200.xesar.connect.messages.event.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.*

class InstallationPointCreatedSerializationTest :
    FunSpec(
        {
            val id = UUID.fromString("43edc7cf-80ab-4486-86db-41cda2c7a2cd")
            val commandId = UUID.fromString("faf3d0c4-1281-40ae-89d7-5c541d77a757")

            test("deserialize InstallationPointCreated with dstTransitions (API 1.51.0)") {
                val text =
                    "{\"commandId\":\"$commandId\",\"event\":{\"id\":\"$id\"," +
                        "\"dstTransitions\":{\"dstTransitions\":[" +
                        "{\"epochSecond\":1774746000,\"offsetBefore\":\"+01:00\"," +
                        "\"offsetAfter\":\"+02:00\",\"transition\":\"2026-03-29T02:00:00\"}," +
                        "{\"epochSecond\":1792890000,\"offsetBefore\":\"+02:00\"," +
                        "\"offsetAfter\":\"+01:00\",\"transition\":\"2026-10-25T03:00:00\"}]}}}"

                val expected =
                    InstallationPointCreated.DstTransitions(
                        listOf(
                            InstallationPointCreated.DstTransition(
                                epochSecond = 1774746000,
                                offsetBefore = ZoneOffset.ofHours(1),
                                offsetAfter = ZoneOffset.ofHours(2),
                                transition = LocalDateTime.of(2026, 3, 29, 2, 0),
                            ),
                            InstallationPointCreated.DstTransition(
                                epochSecond = 1792890000,
                                offsetBefore = ZoneOffset.ofHours(2),
                                offsetAfter = ZoneOffset.ofHours(1),
                                transition = LocalDateTime.of(2026, 10, 25, 3, 0),
                            ),
                        ),
                    )

                decodeEvent<InstallationPointCreated>(text).event.dstTransitions shouldBe expected
            }

            test("deserialize InstallationPointCreated with nextDstTransition as object") {
                // Jackson writes a ZoneOffsetTransition as an object with its getters
                val transition =
                    "{\"dateTimeBefore\":\"2026-03-29T02:00:00\"," +
                        "\"dateTimeAfter\":\"2026-03-29T03:00:00\"," +
                        "\"offsetBefore\":\"+01:00\",\"offsetAfter\":\"+02:00\"," +
                        "\"gap\":true,\"overlap\":false}"
                val text =
                    "{\"commandId\":\"$commandId\",\"event\":{\"id\":\"$id\"," +
                        "\"nextDstTransition\":$transition," +
                        "\"afterNextDstTransition\":null}}"

                val event = decodeEvent<InstallationPointCreated>(text).event

                @Suppress("DEPRECATION")
                event.nextDstTransition shouldBe transition
                @Suppress("DEPRECATION") event.afterNextDstTransition.shouldBeNull()
            }

            test("deserialize InstallationPointCreated with nextDstTransition as string") {
                val text =
                    "{\"commandId\":\"$commandId\",\"event\":{\"id\":\"$id\"," +
                        "\"nextDstTransition\":\"2026-03-29T02:00:00\"}}"

                @Suppress("DEPRECATION")
                decodeEvent<InstallationPointCreated>(text).event.nextDstTransition shouldBe
                    "2026-03-29T02:00:00"
            }

            test("deserialize InstallationPointCreated without dstTransitions") {
                val text = "{\"commandId\":\"$commandId\",\"event\":{\"id\":\"$id\"}}"

                decodeEvent<InstallationPointCreated>(text).event.dstTransitions.shouldBeNull()
            }
        },
    )
