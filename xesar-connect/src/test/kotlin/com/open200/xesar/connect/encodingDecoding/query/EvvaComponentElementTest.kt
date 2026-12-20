package com.open200.xesar.connect.encodingDecoding.query

import com.open200.xesar.connect.exception.ParsingException
import com.open200.xesar.connect.messages.ComponentType
import com.open200.xesar.connect.messages.query.*
import com.open200.xesar.connect.util.fixture.EvvaComponentFixture
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.equals.shouldBeEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.util.*
import kotlinx.serialization.SerializationException

class EvvaComponentElementTest :
    FunSpec(
        {
            val evvaComponent =
                QueryElement(
                    UUID.fromString("d385ab22-0f51-4b97-9ecd-b8ff3fd4fcb6"),
                    EvvaComponentFixture.evvaComponentFixture,
                )

            val evvaComponentString =
                "{\"requestId\":\"d385ab22-0f51-4b97-9ecd-b8ff3fd4fcb6\",\"response\":{\"componentType\":\"WallReader\",\"serialNumber\":null,\"upgradeMedia\":null,\"batteryCondition\":\"Full\",\"btbFirmwareVersion\":null,\"id\":\"497f6eca-6276-4993-bfeb-53cbbbba6f08\",\"batteryStatusUpdatedAt\":\"2023-08-24T16:25:52.225991\",\"stateChangedAt\":\"2023-06-15T16:25:52.225991\",\"firmwareVersion\":null,\"status\":\"Synced\",\"bleMac\":null,\"maintenanceTask\":null,\"maintenanceTaskReasons\":null}}"

            val evvaComponentWithMaintenanceTask =
                QueryElement(
                    UUID.fromString("d385ab22-0f51-4b97-9ecd-b8ff3fd4fcb6"),
                    EvvaComponentFixture.evvaComponentWithMaintenanceTaskFixture,
                )

            val evvaComponentWithMaintenanceTaskString =
                "{\"requestId\":\"d385ab22-0f51-4b97-9ecd-b8ff3fd4fcb6\",\"response\":{\"componentType\":\"WallReader\",\"serialNumber\":null,\"upgradeMedia\":null,\"batteryCondition\":\"Full\",\"btbFirmwareVersion\":null,\"id\":\"497f6eca-6276-4993-bfeb-53cbbbba6f08\",\"batteryStatusUpdatedAt\":\"2023-08-24T16:25:52.225991\",\"stateChangedAt\":\"2023-06-15T16:25:52.225991\",\"firmwareVersion\":null,\"status\":\"Synced\",\"bleMac\":null,\"maintenanceTask\":\"CONFIG\",\"maintenanceTaskReasons\":[\"ZONE\",\"BLACKLIST_VERSION\"]}}"

            test("encoding QueryElement for an evva component") {
                val evvaComponentEncoded = encodeQueryElement(evvaComponent)
                evvaComponentEncoded.shouldBeEqual(evvaComponentString)
            }

            test("decoding QueryElement for an evva component") {
                val evvaComponentDecoded = decodeQueryElement<EvvaComponent>(evvaComponentString)
                evvaComponentDecoded.shouldBe(evvaComponent)
            }

            test("encoding QueryElement for an evva component with a maintenance task") {
                val evvaComponentEncoded = encodeQueryElement(evvaComponentWithMaintenanceTask)
                evvaComponentEncoded.shouldBeEqual(evvaComponentWithMaintenanceTaskString)
            }

            test("decoding QueryElement for an evva component with a maintenance task") {
                val evvaComponentDecoded =
                    decodeQueryElement<EvvaComponent>(evvaComponentWithMaintenanceTaskString)
                evvaComponentDecoded.shouldBe(evvaComponentWithMaintenanceTask)
            }

            test("decoding QueryElement for an evva component ignores unknown fields") {
                val json =
                    evvaComponentString.replace(
                        "\"bleMac\":null",
                        "\"bleMac\":null,\"someNewField\":{\"someKey\":[1,2]}",
                    )
                decodeQueryElement<EvvaComponent>(json).shouldBe(evvaComponent)
            }

            test(
                "decoding QueryElement for an evva component maps unknown maintenance task reasons to UNRECOGNIZED",
            ) {
                val json =
                    evvaComponentWithMaintenanceTaskString.replace(
                        "\"BLACKLIST_VERSION\"",
                        "\"BLACKLIST_VERSION\",\"SOME_NEW_REASON\"",
                    )
                decodeQueryElement<EvvaComponent>(json)
                    .response
                    .maintenanceTaskReasons
                    .shouldBe(
                        listOf(
                            MaintenanceTaskReason.ZONE,
                            MaintenanceTaskReason.BLACKLIST_VERSION,
                            MaintenanceTaskReason.UNRECOGNIZED,
                        ),
                    )
            }

            test(
                "decoding QueryElement for an evva component maps unknown enum values to UNRECOGNIZED",
            ) {
                val json =
                    evvaComponentString
                        .replace("\"Synced\"", "\"SomeNewStatus\"")
                        .replace("\"Full\"", "\"SomeNewBatteryCondition\"")
                decodeQueryElement<EvvaComponent>(json)
                    .shouldBe(
                        evvaComponent.copy(
                            response =
                                EvvaComponentFixture.evvaComponentFixture.copy(
                                    status = ComponentStatus.UNRECOGNIZED,
                                    batteryCondition = BatteryCondition.UNRECOGNIZED,
                                ),
                        ),
                    )
            }

            test(
                "decoding QueryElement for an evva component maps an unknown component type to UNRECOGNIZED",
            ) {
                val json = evvaComponentString.replace("\"WallReader\"", "\"SomeNewComponentType\"")
                decodeQueryElement<EvvaComponent>(json)
                    .response
                    .componentType
                    .shouldBe(ComponentType.UNRECOGNIZED)
            }

            test("decoding QueryElement for an evva component without a component type") {
                val json =
                    "{\"requestId\":\"d385ab22-0f51-4b97-9ecd-b8ff3fd4fcb6\",\"response\":{\"id\":\"f12896ef-6f6f-4350-9bce-ed2d8250725d\",\"upgradeMedia\":true}}"
                decodeQueryElement<EvvaComponent>(json)
                    .response
                    .shouldBe(
                        EvvaComponent(
                            id = UUID.fromString("f12896ef-6f6f-4350-9bce-ed2d8250725d"),
                            upgradeMedia = true,
                        ),
                    )
            }

            test("decoding QueryElement without an id keeps the cause") {
                val json =
                    evvaComponentString.replace(
                        "\"id\":\"497f6eca-6276-4993-bfeb-53cbbbba6f08\",",
                        "",
                    )
                val exception =
                    shouldThrow<ParsingException> { decodeQueryElement<EvvaComponent>(json) }
                exception.cause.shouldBeInstanceOf<SerializationException>()
            }
        },
    )
