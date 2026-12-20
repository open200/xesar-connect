package com.open200.xesar.connect.encodingDecoding.event

import com.open200.xesar.connect.messages.event.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.equals.shouldBeEqual
import io.kotest.matchers.nulls.shouldBeNull
import java.util.*

class PartitionChangedSerializationTest :
    FunSpec(
        {
            val id = UUID.fromString("43edc7cf-80ab-4486-86db-41cda2c7a2cd")
            val commandId = UUID.fromString("faf3d0c4-1281-40ae-89d7-5c541d77a757")

            test("deserialize PartitionChanged with a password policy (API 1.53.0)") {
                val text =
                    "{\"commandId\":\"$commandId\",\"event\":{\"id\":\"$id\"," +
                        "\"passwordPolicy\":{\"enabled\":true,\"minLength\":12," +
                        "\"digits\":{\"required\":true,\"minCount\":2}," +
                        "\"lowercase\":{\"required\":true,\"minCount\":1}," +
                        "\"uppercase\":{\"required\":false,\"minCount\":1}," +
                        "\"symbols\":{\"required\":true,\"minCount\":3}}}}"

                decodeEvent<PartitionChanged>(text)
                    .shouldBeEqual(
                        ApiEvent(
                            commandId,
                            PartitionChanged(
                                id = id,
                                passwordPolicy =
                                    PartitionChanged.PasswordPolicy(
                                        enabled = true,
                                        minLength = 12,
                                        digits = PartitionChanged.CharacterRule(true, 2),
                                        lowercase = PartitionChanged.CharacterRule(true, 1),
                                        uppercase = PartitionChanged.CharacterRule(false, 1),
                                        symbols = PartitionChanged.CharacterRule(true, 3),
                                    ),
                            ),
                        ),
                    )
            }

            test("deserialize PartitionChanged without a password policy") {
                val text = "{\"commandId\":\"$commandId\",\"event\":{\"id\":\"$id\"}}"

                decodeEvent<PartitionChanged>(text).event.passwordPolicy.shouldBeNull()
            }
        },
    )
