package com.open200.xesar.connect.command

import com.open200.xesar.connect.Topics
import com.open200.xesar.connect.extension.revokeSmartphoneAsync
import com.open200.xesar.connect.messages.event.MediumRevoked
import com.open200.xesar.connect.util.MockedXesarConnect
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.equals.shouldBeEqual
import java.util.UUID
import kotlinx.coroutines.test.runTest

class RevokeSmartphoneTest :
    FunSpec(
        {
            test("revoke smartphone medium") {
                val smartphoneId = UUID.fromString("43edc7cf-80ab-4486-86db-41cda2c7a2cd")
                runTest {
                    val harness = MockedXesarConnect(this)
                    harness.respondTo(Topics.Command.REVOKE_SMARTPHONE) {
                        // payload as specified in the Xesar MQTT API
                        emitMessage(
                            Topics.Event.MEDIUM_REVOKED,
                            "{\"commandId\":\"00000000-1281-40ae-89d7-5c541d77a757\"," +
                                "\"event\":{\"authorizationProfileId\":\"b2c3d4e5-2345-6789-abcd-ef0123456789\"," +
                                "\"id\":\"43edc7cf-80ab-4486-86db-41cda2c7a2cd\"," +
                                "\"individualAuthorizations\":[\"c3d4e5f6-3456-789a-bcde-f01234567890\"]," +
                                "\"sagaId\":\"d4e5f6a7-4567-89ab-cdef-012345678901\"}}",
                        )
                    }

                    val api = harness.api
                    val result = api.revokeSmartphoneAsync(smartphoneId).await()

                    result.shouldBeEqual(
                        MediumRevoked(
                            id = smartphoneId,
                            authorizationProfileId =
                                UUID.fromString("b2c3d4e5-2345-6789-abcd-ef0123456789"),
                            individualAuthorizations =
                                listOf(UUID.fromString("c3d4e5f6-3456-789a-bcde-f01234567890")),
                            sagaId = UUID.fromString("d4e5f6a7-4567-89ab-cdef-012345678901"),
                        ),
                    )

                    harness
                        .publishedPayload(Topics.Command.REVOKE_SMARTPHONE)
                        .shouldBeEqual(
                            "{\"commandId\":\"00000000-1281-40ae-89d7-5c541d77a757\",\"id\":\"43edc7cf-80ab-4486-86db-41cda2c7a2cd\",\"token\":\"JDJhJDEwJDFSNEljZ2FaRUNXUXBTQ25XN05KbE9qRzFHQ1VjMzkvWTBVcFpZb1M4Vmt0dnJYZ0tJVFBx\"}",
                        )
                }
            }
        },
    )
