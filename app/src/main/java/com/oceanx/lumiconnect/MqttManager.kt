package com.oceanx.lumiconnect

import android.util.Log
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import javax.net.SocketFactory


private const val TAG = "LumiMQTT"

/** color is a packed 0xRRGGBB value */
data class LightState(
    val on: Boolean = false,
    val brightness: Int = 100,
    val color: Int = 0xFFFFFF
) {
    fun encode(): String {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return "${if (on) "ON" else "OFF"},$brightness,$r,$g,$b"
    }

    companion object {
        fun parse(text: String, fallback: LightState): LightState {
            val p = text.trim().split(",")
            if (p.size == 5) {
                val r = p[2].toIntOrNull() ?: return fallback
                val g = p[3].toIntOrNull() ?: return fallback
                val b = p[4].toIntOrNull() ?: return fallback
                return LightState(
                    on = p[0] == "ON",
                    brightness = (p[1].toIntOrNull() ?: fallback.brightness).coerceIn(1, 100),
                    color = (r.coerceIn(0, 255) shl 16) or
                        (g.coerceIn(0, 255) shl 8) or
                        b.coerceIn(0, 255)
                )
            }
            return when (text.trim()) {
                "ON" -> fallback.copy(on = true)
                "OFF" -> fallback.copy(on = false)
                else -> fallback
            }
        }
    }
}

class MqttManager(
    private val onConnected: (Boolean) -> Unit,
    private val onRawState: (String) -> Unit
) {
    // Must match the ESP32 sketch exactly
    private val brokerUrl = "tcp://broker.hivemq.com:1883"
    private val commandTopic = "lumiconnect/esp32-01/light/set"
    private val stateTopic = "lumiconnect/esp32-01/light/state"

    private val client = MqttAsyncClient(
        brokerUrl,
        "LumiConnect-Android-${UUID.randomUUID()}",
        MemoryPersistence()
    )

    fun connect() {
        Log.d(TAG, "connect() -> $brokerUrl")

        client.setCallback(object : MqttCallbackExtended {

            // Called on first connect AND every automatic reconnect
            override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                Log.d(TAG, "connectComplete reconnect=$reconnect uri=$serverURI")
                onConnected(true)
                try {
                    client.subscribe(stateTopic, 0, null, object : IMqttActionListener {
                        override fun onSuccess(token: IMqttToken?) {
                            Log.d(TAG, "subscribed to $stateTopic")
                        }

                        override fun onFailure(token: IMqttToken?, exception: Throwable?) {
                            Log.e(TAG, "subscribe failed", exception)
                        }
                    })
                } catch (e: MqttException) {
                    Log.e(TAG, "subscribe exception", e)
                }
            }

            override fun connectionLost(cause: Throwable?) {
                Log.w(TAG, "connectionLost", cause)
                onConnected(false)
            }

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                Log.d(TAG, "state <- topic=$topic payload=$message")
                message?.let { onRawState(it.toString()) }
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) {
                Log.d(TAG, "deliveryComplete")
            }
        })

        val options = MqttConnectOptions().apply {
            isAutomaticReconnect = true
            isCleanSession = true
            connectionTimeout = 15
            keepAliveInterval = 30
            socketFactory = Ipv4SocketFactory()
        }

        try {
            client.connect(options, null, object : IMqttActionListener {
                override fun onSuccess(token: IMqttToken?) {
                    Log.d(TAG, "connect onSuccess")
                }

                override fun onFailure(token: IMqttToken?, exception: Throwable?) {
                    Log.e(TAG, "connect failed", exception)
                    onConnected(false)
                }
            })
        } catch (e: MqttException) {
            Log.e(TAG, "connect exception", e)
            onConnected(false)
        }
    }

    fun send(state: LightState) {
        Log.d(TAG, "send -> ${state.encode()} connected=${client.isConnected}")
        if (!client.isConnected) return
        try {
            val msg = MqttMessage(state.encode().toByteArray()).apply { qos = 0 }
            client.publish(commandTopic, msg)
        } catch (e: MqttException) {
            Log.e(TAG, "publish failed", e)
        }
    }

    fun disconnect() {
        Log.d(TAG, "disconnect()")
        try {
            if (client.isConnected) client.disconnect()
        } catch (e: MqttException) {
            Log.e(TAG, "disconnect failed", e)
        }
    }
}

private class Ipv4SocketFactory : SocketFactory() {

    override fun createSocket(): Socket = object : Socket() {
        override fun connect(endpoint: SocketAddress, timeout: Int) {
            val isa = endpoint as InetSocketAddress
            val v4 = InetAddress.getAllByName(isa.hostString)
                .firstOrNull { it is Inet4Address }
            val target = if (v4 != null) InetSocketAddress(v4, isa.port) else isa
            Log.d(TAG, "connecting to $target")
            super.connect(target, timeout)
        }
    }

    override fun createSocket(host: String, port: Int): Socket =
        createSocket().also { it.connect(InetSocketAddress(host, port)) }

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
        createSocket().also {
            it.bind(InetSocketAddress(localHost, localPort))
            it.connect(InetSocketAddress(host, port))
        }

    override fun createSocket(host: InetAddress, port: Int): Socket =
        Socket(host, port)

    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
        Socket(address, port, localAddress, localPort)
}
