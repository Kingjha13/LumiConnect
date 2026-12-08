package com.oceanx.lumiconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oceanx.lumiconnect.ui.theme.LumiConnectTheme

class MainActivity : ComponentActivity() {
    private lateinit var mqtt: MqttManager
    private var connected by mutableStateOf(false)
    private var lightState by mutableStateOf("OFF")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mqtt = MqttManager(
            onConnected = {
                runOnUiThread {
                    connected = it
                }
            },
            onStateChanged = {
                runOnUiThread {
                    lightState = it
                }
            }
        )

        mqtt.connect()

        setContent {
            MaterialTheme {

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {

                    Text(
                        "PhoneNode",
                        style = MaterialTheme.typography.headlineLarge
                    )

                    Text("Smart IoT Light Controller")

                    Spacer(Modifier.height(30.dp))

                    Text(
                        if (connected) "Connected to ESP32"
                        else "Connecting to MQTT..."
                    )

                    Spacer(Modifier.height(30.dp))

                    Text(
                        if (lightState == "ON") "💡" else "🌑",
                        style = MaterialTheme.typography.displayLarge
                    )

                    Text(
                        "Light: $lightState",
                        style = MaterialTheme.typography.headlineMedium
                    )

                    Spacer(Modifier.height(30.dp))

                    Button(
                        onClick = { mqtt.turnOn() },
                        enabled = connected,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("TURN ON")
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { mqtt.turnOff() },
                        enabled = connected,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("TURN OFF")
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        mqtt.disconnect()
        super.onDestroy()
    }
}
