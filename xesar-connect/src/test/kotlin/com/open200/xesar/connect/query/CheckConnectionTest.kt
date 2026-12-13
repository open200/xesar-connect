package com.open200.xesar.connect.query

import com.open200.xesar.connect.Topics
import com.open200.xesar.connect.XesarConnect
import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.extension.checkConnectionAsync
import com.open200.xesar.connect.messages.query.Person
import com.open200.xesar.connect.messages.query.QueryList
import com.open200.xesar.connect.messages.query.encodeQueryList
import com.open200.xesar.connect.util.MockedXesarConnect
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import kotlinx.coroutines.test.runTest

class CheckConnectionTest :
    FunSpec(
        {
            test("checkConnectionAsync succeeds when Xesar answers the query") {
                runTest {
                    val harness = MockedXesarConnect(this)
                    every { harness.client.isConnected() } returns true
                    harness.respondTo(Topics.Query.REQUEST) {
                        emitQueryResult(
                            encodeQueryList(
                                QueryList(commandId, QueryList.Response(emptyList<Person>(), 0, 0)),
                            ),
                        )
                    }

                    harness.api.checkConnectionAsync().isSuccess shouldBe true

                    harness.publishedPayload(Topics.Query.REQUEST).shouldContain("\"pageLimit\":1")
                }
            }

            test("checkConnectionAsync fails when the client is not connected") {
                runTest {
                    val harness = MockedXesarConnect(this)
                    every { harness.client.isConnected() } returns false

                    harness.api
                        .checkConnectionAsync()
                        .exceptionOrNull()
                        .shouldBeInstanceOf<ConnectionFailedException>()
                }
            }

            test("checkConnectionAsync fails when Xesar doesn't answer") {
                runTest {
                    val harness = MockedXesarConnect(this)
                    every { harness.client.isConnected() } returns true

                    harness.api
                        .checkConnectionAsync(XesarConnect.RequestConfig(timeout = 100))
                        .exceptionOrNull()
                        .shouldBeInstanceOf<ConnectionFailedException>()
                }
            }
        },
    )
