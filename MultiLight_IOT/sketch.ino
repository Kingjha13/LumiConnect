#include <WiFi.h>
#include <PubSubClient.h>

// ---------- Pins ----------
#define PIN_R 25
#define PIN_G 26
#define PIN_B 27

#define PWM_FREQ 5000
#define PWM_BITS 8

// ---------- WiFi ----------
const char* ssid = "Wokwi-GUEST";
const char* password = "";

// ---------- MQTT ----------
const char* mqtt_server = "broker.hivemq.com";
const char* commandTopic = "lumiconnect/esp32-01/light/set";
const char* stateTopic   = "lumiconnect/esp32-01/light/state";

WiFiClient espClient;
PubSubClient client(espClient);

// ---------- Light state ----------
bool powerOn = false;
int brightness = 100;                  // 1..100
uint8_t colR = 255, colG = 255, colB = 255;

// ---------- PWM helpers (works on arduino-esp32 v2 and v3) ----------
void pwmSetup() {
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  ledcAttach(PIN_R, PWM_FREQ, PWM_BITS);
  ledcAttach(PIN_G, PWM_FREQ, PWM_BITS);
  ledcAttach(PIN_B, PWM_FREQ, PWM_BITS);
#else
  ledcSetup(0, PWM_FREQ, PWM_BITS); ledcAttachPin(PIN_R, 0);
  ledcSetup(1, PWM_FREQ, PWM_BITS); ledcAttachPin(PIN_G, 1);
  ledcSetup(2, PWM_FREQ, PWM_BITS); ledcAttachPin(PIN_B, 2);
#endif
}

void pwmWrite(int channel, int pin, uint8_t value) {
#if ESP_ARDUINO_VERSION_MAJOR >= 3
  ledcWrite(pin, value);
#else
  ledcWrite(channel, value);
#endif
}

// Gamma 2.0 makes the brightness slider feel linear to the eye
uint8_t scaleChannel(uint8_t c, float level) {
  float v = (c / 255.0f) * level;
  v = v * v;
  return (uint8_t)(v * 255.0f + 0.5f);
}

void applyLight() {
  float level = powerOn ? brightness / 100.0f : 0.0f;
  pwmWrite(0, PIN_R, scaleChannel(colR, level));
  pwmWrite(1, PIN_G, scaleChannel(colG, level));
  pwmWrite(2, PIN_B, scaleChannel(colB, level));
}

void publishState() {
  char buf[40];
  snprintf(buf, sizeof(buf), "%s,%d,%u,%u,%u",
           powerOn ? "ON" : "OFF", brightness, colR, colG, colB);
  client.publish(stateTopic, buf, true);   // retained
}

// ---------- MQTT callback ----------
void callback(char* topic, byte* payload, unsigned int length) {
  if (strcmp(topic, commandTopic) != 0) return;

  char buf[64];
  unsigned int n = min(length, (unsigned int)(sizeof(buf) - 1));
  memcpy(buf, payload, n);
  buf[n] = '\0';

  Serial.print("Received: ");
  Serial.println(buf);

  char p[8];
  int b, r, g, bl;

  if (sscanf(buf, "%7[^,],%d,%d,%d,%d", p, &b, &r, &g, &bl) == 5) {
    powerOn    = (strcmp(p, "ON") == 0);
    brightness = constrain(b, 1, 100);
    colR = constrain(r, 0, 255);
    colG = constrain(g, 0, 255);
    colB = constrain(bl, 0, 255);
  } else if (strcmp(buf, "ON") == 0) {
    powerOn = true;
  } else if (strcmp(buf, "OFF") == 0) {
    powerOn = false;
  } else {
    return;
  }

  applyLight();
  publishState();
}

void reconnect() {
  while (!client.connected()) {
    Serial.println("Connecting to MQTT...");
    String id = "PhoneNode-ESP32-" + String((uint32_t)esp_random(), HEX);

    if (client.connect(id.c_str())) {
      Serial.println("MQTT Connected!");
      client.subscribe(commandTopic);
      publishState();
    } else {
      Serial.print("Failed, state=");
      Serial.println(client.state());
      delay(3000);
    }
  }
}

void setup() {
  Serial.begin(115200);
  pwmSetup();
  applyLight();

  WiFi.begin(ssid, password, 6);
  Serial.print("Connecting WiFi");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("\nWiFi Connected!");

  client.setServer(mqtt_server, 1883);
  client.setCallback(callback);
  reconnect();
}

void loop() {
  if (!client.connected()) reconnect();
  client.loop();
}