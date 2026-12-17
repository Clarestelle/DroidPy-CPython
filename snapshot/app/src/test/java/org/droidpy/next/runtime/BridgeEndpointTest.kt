package org.droidpy.next.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class BridgeEndpointTest {
    @Test fun usesAnOperatingSystemAssignedEphemeralPort() {
        ServerSocket(0).use { socket ->
            val endpoint = BridgeEndpoint(socket.localPort)
            assertTrue(endpoint.port in 1..65535)
            assertTrue(endpoint.url.endsWith(":" + socket.localPort))
        }
    }
    @Test fun validatesLoopbackHostAndExactOrigin() {
        val endpoint = BridgeEndpoint(49173)
        assertTrue(endpoint.acceptsHostHeader("127.0.0.1:49173"))
        assertTrue(endpoint.acceptsHostHeader("localhost:49173"))
        assertFalse(endpoint.acceptsHostHeader("127.0.0.1:8765"))
        assertFalse(endpoint.acceptsHostHeader("example.com:49173"))
        assertTrue(endpoint.acceptsOrigin("http://127.0.0.1:49173"))
        assertFalse(endpoint.acceptsOrigin("http://127.0.0.1:8765"))
        assertFalse(endpoint.acceptsOrigin("http://localhost:49173"))
    }
}
