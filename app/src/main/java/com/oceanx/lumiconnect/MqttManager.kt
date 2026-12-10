package com.oceanx.lumiconnect

import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID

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
    private val commandTopic = "lumiconnect/esp32-01/light/set"
    private val stateTopic = "lumiconnect/esp32-01/light/state"

    private val client = MqttAsyncClient(
        "tcp://test.mosquitto.org:1883",
        "LumiConnect-Android-${UUID.randomUUID()}",
        MemoryPersistence()
    )

    fun connect() {
        client.setCallback(object : MqttCallbackExtended {
            // Called on first connect AND every automatic reconnect
            override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                onConnected(true)
                try {
                    client.subscribe(stateTopic, 0)
                } catch (e: MqttException) {
                    e.printStackTrace()
                }
            }

            override fun connectionLost(cause: Throwable?) = onConnected(false)

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                message?.let { onRawState(it.toString()) }
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) {}
        })

        val options = MqttConnectOptions().apply {
            isAutomaticReconnect = true
            isCleanSession = true
            connectionTimeout = 15
            keepAliveInterval = 30
        }

        try {
            client.connect(options, null, object : IMqttActionListener {
                override fun onSuccess(token: IMqttToken?) {}   // handled in connectComplete
                override fun onFailure(token: IMqttToken?, exception: Throwable?) {
                    onConnected(false)
                    exception?.printStackTrace()
                }
            })
        } catch (e: MqttException) {
            onConnected(false)
            e.printStackTrace()
        }
    }

    fun send(state: LightState) {
        if (!client.isConnected) return
        try {
            val msg = MqttMessage(state.encode().toByteArray()).apply { qos = 0 }
            client.publish(commandTopic, msg)
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun disconnect() {
        try {
            if (client.isConnected) client.disconnect()
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }
}
