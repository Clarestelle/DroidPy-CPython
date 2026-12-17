package org.droidpy.next.runtime

internal data class BridgeEndpoint(val port: Int) {
    init { require(port in 1..65535) }
    val url: String get() = "http://127.0.0.1:$port"
    val origin: String get() = url
    fun acceptsHostHeader(value: String?): Boolean {
        val host = value?.lowercase() ?: return false
        return host == "127.0.0.1:$port" || host == "localhost:$port"
    }
    fun acceptsOrigin(value: String?): Boolean = value == origin
}
