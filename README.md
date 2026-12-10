<div align="center">

# 💡 LumiConnect (PhoneNode)

### Smart IoT RGB Light Controller · Android + ESP32 + MQTT

Control the **power**, **brightness** and **color** of an ESP32 RGB light from your phone, in real time, over MQTT.

![Android](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![ESP32](https://img.shields.io/badge/ESP32-Arduino-00979D?logo=arduino&logoColor=white)
![MQTT](https://img.shields.io/badge/Protocol-MQTT%203.1.1-660066?logo=mqtt&logoColor=white)
![Paho](https://img.shields.io/badge/Client-Eclipse%20Paho-2C2255?logo=eclipse&logoColor=white)
![Wokwi](https://img.shields.io/badge/Simulator-Wokwi-F7B731)

</div>

---

## 📱 Demo

The app runs on a real Android phone and controls an ESP32 + RGB LED running in the **Wokwi** simulator on the laptop behind it. The simulated LED changes color and brightness as soon as the phone does.

<div align="center">

<table>
  <tr>
    <td align="center"><img src="Img3.jpg" width="250" alt="Yellow at 30 percent"/></td>
    <td align="center"><img src="Img2.jpg" width="250" alt="Purple at 96 percent"/></td>
    <td align="center"><img src="Img1.jpg" width="250" alt="Pink at 100 percent"/></td>
  </tr>
  <tr>
    <td align="center"><b>🟡 Yellow · 30%</b><br/><sub>Low brightness, dim LED</sub></td>
    <td align="center"><b>🟣 Purple · 96%</b><br/><sub>Glow follows the selected color</sub></td>
    <td align="center"><b>🩷 Pink · 100%</b><br/><sub>Full brightness</sub></td>
  </tr>
</table>

</div>

---

## ✨ Features

| | Feature | Details |
|---|---------|---------|
| 🎛️ | **Circular brightness dial** | Drag the knob from 1% to 100% |
| 🎨 | **10 color presets** | Scrollable row; the background glow animates to the chosen color |
| 🔘 | **One-tap power** | Tap the center of the dial to turn the light on or off |
| 🔄 | **Two-way sync** | The ESP32 reports its real state back, so the UI always shows the truth |
| 💾 | **Retained state** | The app gets the current light state the moment it connects |
| ⚡ | **Throttled updates** | About 15 messages per second while dragging, so the broker isn't flooded |
| 🔁 | **Auto reconnect** | Both the app and the ESP32 reconnect if the connection drops |
| 🟢 | **Connection indicator** | Live "Connected" status at the top of the screen |
| 🧪 | **No hardware needed** | Test everything in the free [Wokwi](https://wokwi.com) simulator |

---

## 🧰 Tech Stack

| Layer | Technology |
|-------|------------|
| Mobile app | Kotlin, Jetpack Compose, Material 3 |
| MQTT (Android) | [Eclipse Paho Java Client](https://github.com/eclipse-paho/paho.mqtt.java) `mqttv3 1.2.5` |
| Firmware | ESP32, Arduino framework, LEDC PWM |
| MQTT (ESP32) | [PubSubClient](https://github.com/knolleary/pubsubclient) |
| Broker | [HiveMQ public broker](https://www.hivemq.com/mqtt/public-mqtt-broker/) (`broker.hivemq.com:1883`) |
| Simulator | [Wokwi](https://wokwi.com) |

---

## 🏗️ How It Works

```
┌──────────────┐   .../light/set     ┌─────────────┐   .../light/set     ┌─────────────┐
│ Android App  │ ──────────────────► │ MQTT Broker │ ──────────────────► │    ESP32    │
│ (Compose UI) │ ◄────────────────── │  (HiveMQ)   │ ◄────────────────── │   RGB LED   │
└──────────────┘   .../light/state   └─────────────┘   .../light/state   └─────────────┘
```

1. You move the dial or tap a color in the app.
2. The app publishes a command to `lumiconnect/esp32-01/light/set`.
3. The ESP32 sets the LED with PWM and publishes its new state to `.../light/state` (retained).
4. The app receives that state and updates the UI.

### Topics

| Topic | Direction | Purpose |
|-------|-----------|---------|
| `lumiconnect/esp32-01/light/set` | App → ESP32 | Commands |
| `lumiconnect/esp32-01/light/state` | ESP32 → App | Current state (retained) |

### Payload format

```
POWER,BRIGHTNESS,R,G,B
```

| Example | Meaning |
|---------|---------|
| `ON,75,255,0,128` | On, 75%, pink |
| `ON,30,255,255,0` | On, 30%, yellow |
| `OFF,50,255,255,255` | Off (brightness and color are remembered) |
| `ON` / `OFF` | Simple power toggle |

The ESP32 scales each channel by brightness before writing PWM:
`duty = color × brightness / 100`

---

## 🔌 Wiring

| ESP32 Pin | RGB LED | Resistor |
|-----------|---------|----------|
| GPIO 25 | R | 220 Ω |
| GPIO 26 | G | 220 Ω |
| GPIO 27 | B | 220 Ω |
| GND | COM (common cathode) | none |

Each color inside an RGB LED is a separate LED, so each one gets its own current-limiting resistor.

---

## 🚀 Getting Started

### 1. ESP32 (Wokwi)

1. Open a new ESP32 project on [wokwi.com](https://wokwi.com).
2. Paste in `esp32/diagram.json` and `esp32/sketch.ino`.
3. Add `PubSubClient` in the **Library Manager** (or to `libraries.txt`).
4. Start the simulation and wait for `MQTT Connected!` in the serial monitor.

> Wokwi's simulated Wi-Fi network is `Wokwi-GUEST` with no password.

### 2. Android app

1. Clone the repo and open it in Android Studio:
   ```bash
   git clone https://github.com/Kingjha13/LumiConnect.git
   ```
2. Check that `app/build.gradle.kts` includes the Paho client:
   ```kotlin
   implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
   ```
3. Check that `AndroidManifest.xml` has the internet permission:
   ```xml
   <uses-permission android:name="android.permission.INTERNET" />
   ```
4. Run the app on your phone (internet required, any network).

> ⚠️ The broker address and topic names must be **identical** in `sketch.ino` and `MqttManager.kt`.

---

## 🛠️ Troubleshooting

| Problem | Fix |
|---------|-----|
| ESP32 shows `state=-4` | Broker timed out. Use `broker.hivemq.com` or `broker.emqx.io`. |
| ESP32 shows `state=-2` | Network/connect failed. Check Wi-Fi (`Wokwi-GUEST`) and the broker host. |
| Android shows `ECONNREFUSED` on an IPv6 address | Force IPv4 with the `Ipv4SocketFactory` in `MqttConnectOptions`. |
| App says Connected but LED does nothing | Broker or topics don't match on both sides. |
| Two people control the same light | Public broker is shared. Change `esp32-01` to a unique ID. |

**Debugging tips**
- Filter Logcat with `tag:LumiMQTT` to see every connect, publish and receive event.
- Use [MQTT Explorer](https://mqtt-explorer.com/) or the [HiveMQ WebSocket client](https://www.hivemq.com/demos/websocket-client/) to watch the topics live and send test payloads.

> 🔒 Public brokers are open to everyone and unencrypted. Don't send anything private, and use a private broker with TLS and a username/password for a real installation.

---

## 📁 Project Structure

```
LumiConnect/
├── app/                        # Android app (Kotlin + Jetpack Compose)
│   └── src/main/java/com/oceanx/lumiconnect/
│       ├── MainActivity.kt     # UI: dial, power button, color presets
│       └── MqttManager.kt      # Paho MQTT client + LightState model
├── esp32/                      # Firmware and Wokwi circuit
│   ├── sketch.ino
│   └── diagram.json
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
├── Img1.jpg  Img2.jpg  Img3.jpg  # Demo photos
└── README.md
```

---

## 🗺️ Roadmap

- [ ] Full color wheel picker
- [ ] Scenes and effects (breathing, rainbow, strobe)
- [ ] Schedules and timers
- [ ] Control several ESP32 nodes from one app
- [ ] Private broker with TLS and authentication
- [ ] Home Assistant MQTT discovery
- [ ] Run on a real ESP32 + RGB LED

---

## 📚 References

**MQTT clients**
- [Eclipse Paho Java Client](https://github.com/eclipse-paho/paho.mqtt.java): the MQTT client used in the Android app
- [Paho Java API docs](https://eclipse.dev/paho/files/javadoc/index.html): `MqttClient`, `MqttConnectOptions`, `MqttCallback`
- [Eclipse Paho project](https://eclipse.dev/paho/): MQTT clients for many languages
- [PubSubClient](https://github.com/knolleary/pubsubclient) and its [API docs](https://pubsubclient.knolleary.net/api): the MQTT client used on the ESP32

**MQTT protocol**
- [MQTT.org](https://mqtt.org/) and the [MQTT specification](https://mqtt.org/mqtt-specification/)
- [HiveMQ MQTT Essentials](https://www.hivemq.com/mqtt/): topics, QoS, retained messages, keep alive
- [HiveMQ public broker](https://www.hivemq.com/mqtt/public-mqtt-broker/) and [EMQX public broker](https://www.emqx.com/en/mqtt/public-mqtt5-broker)
- [MQTT Explorer](https://mqtt-explorer.com/): desktop tool to inspect topics

**ESP32**
- [arduino-esp32](https://github.com/espressif/arduino-esp32): Arduino core for ESP32
- [LEDC (PWM) API](https://docs.espressif.com/projects/arduino-esp32/en/latest/api/ledc.html): PWM color and brightness control
- [ESP32 Wi-Fi API](https://docs.espressif.com/projects/arduino-esp32/en/latest/api/wifi.html)

**Simulator**
- [Wokwi docs](https://docs.wokwi.com/), [ESP32 Wi-Fi guide](https://docs.wokwi.com/guides/esp32-wifi), [RGB LED part](https://docs.wokwi.com/parts/wokwi-rgb-led)

**Android**
- [Jetpack Compose](https://developer.android.com/compose) and [Material 3](https://m3.material.io/)
- [Compose Canvas / custom drawing](https://developer.android.com/develop/ui/compose/graphics/draw/overview): used for the circular dial
- [Compose animations](https://developer.android.com/develop/ui/compose/animation/introduction): used for the color glow
- [Kotlin coroutines](https://kotlinlang.org/docs/coroutines-overview.html) and [StateFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow)

---

## 👤 Author

**Avanish** · [github.com/Kingjha13](https://github.com/Kingjha13)

If you like this project, give it a ⭐ — it helps a lot!
