package com.open200.xesar.connect.it

import com.open200.xesar.connect.Config
import io.mockk.mockk
import java.util.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.testcontainers.containers.GenericContainer
import org.testcontainers.utility.MountableFile

object MosquittoContainer {
    const val TOKEN =
        "JDJhJDEwJDFSNEljZ2FaRUNXUXBTQ25XN05KbE9qRzFHQ1VjMzkvWTBVcFpZb1M4Vmt0dnJYZ0tJVFBx"

    /**
     * @param fixedHostPort binds the broker to this host port, so that it keeps its address when
     *   the container is restarted (e.g. to test reconnects)
     */
    fun container(fixedHostPort: Int? = null) =
        GenericContainer<Nothing>("eclipse-mosquitto:2.0").apply {
            withExposedPorts(1883)
            fixedHostPort?.let { setPortBindings(listOf("$it:1883")) }
            withCopyToContainer(
                MountableFile.forClasspathResource("mosquitto.conf"),
                "mosquitto/config/mosquitto.conf",
            )
            start()
        }

    fun config(
        container: GenericContainer<Nothing>,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) =
        Config(
            apiProperties =
                Config.ApiProperties(
                    hostname = container.host,
                    port = container.firstMappedPort.toString(),
                    userId = UUID.fromString("faf3d0c4-1281-40ae-89d7-5c541d77a757"),
                    token = TOKEN,
                ),
            uuidGenerator = mockk(),
            logoutOnClose = false,
            dispatcherForCommandsAndCleanUp = dispatcher,
        )
}
