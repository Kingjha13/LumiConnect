package com.oceanx.lumiconnect

import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID

class MqttManager(
    private val onConnected: (Boolean) -> Unit,
    private val onStateChanged: (String) -> Unit
) {

    private val commandTopic =
        "lumiconnect/esp32-01/light/set"

    private val stateTopic =
        "lumiconnect/esp32-01/light/state"

    private val client = MqttAsyncClient(
        "tcp://test.mosquitto.org:1883",
        "LumiConnect-Android-${UUID.randomUUID()}",
        MemoryPersistence()
    )

    fun connect() {

        client.setCallback(object : MqttCallbackExtended{

            override fun connectComplete(
                reconnect: Boolean,
                serverURI: String?
            ) {
                onConnected(true)
                client.subscribe(stateTopic, 0)
            }

            override fun connectionLost(cause: Throwable?) {
                onConnected(false)
            }


            override fun messageArrived(
                topic: String?,
                message: MqttMessage?
            ) {
                message?.let {
                    onStateChanged(it.toString())
                }
            }

            override fun deliveryComplete(
                token: IMqttDeliveryToken?
            ) {}
        })

        val options = MqttConnectOptions().apply {
            isAutomaticReconnect = true
            isCleanSession = true
            connectionTimeout = 15
            keepAliveInterval = 30
        }

        client.connect(
            options,
            null,
            object : IMqttActionListener {

                override fun onSuccess(token: IMqttToken?) {
                    onConnected(true)
                    client.subscribe(stateTopic, 0)
                }

                override fun onFailure(
                    token: IMqttToken?,
                    exception: Throwable?
                ) {
                    onConnected(false)
                    exception?.printStackTrace()
                }
            }
        )
    }

    fun turnOn() = sendCommand("ON")

    fun turnOff() = sendCommand("OFF")

    private fun sendCommand(command: String) {

        if (!client.isConnected) return

        val message = MqttMessage(
            command.toByteArray()
        ).apply {
            qos = 0
        }

        client.publish(commandTopic, message)
    }

    fun disconnect() {
        if (client.isConnected) {
            client.disconnect()
        }
    }
}
