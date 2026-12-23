package com.soiltester.usb

import com.soiltester.data.model.SoilReading
import kotlinx.coroutines.delay
import kotlin.random.Random

class DemoModbusReader {

    var isConnected: Boolean = false
        private set

    /** Scales the random drift. The reading flow turns this down so demo sensors settle. */
    var jitterScale: Float = 1f

    /**
     * Pretend the probe is in a calibration solution: (pH, null) or (null, µS/cm).
     * The simulated probe reads pH a little high and EC a little low, so calibration has something to fix.
     */
    var solution: Pair<Float?, Int?>? = null

    private var baseValues = floatArrayOf(45f, 24f, 350f, 6.5f, 85f, 42f, 195f)

    fun connect(): ModbusReader.ConnectionState {
        isConnected = true
        return ModbusReader.ConnectionState(true, deviceName = "Demo Sensor (Simulated)")
    }

    fun disconnect() {
        isConnected = false
    }

    suspend fun readSoil(latitude: Double? = null, longitude: Double? = null): SoilReading? {
        if (!isConnected) return null
        delay(150)

        baseValues = floatArrayOf(
            drift(baseValues[0], 20f, 80f, 2f),
            drift(baseValues[1], 15f, 40f, 0.5f),
            drift(baseValues[2], 100f, 800f, 20f),
            drift(baseValues[3], 4.5f, 8.5f, 0.1f),
            drift(baseValues[4], 10f, 200f, 5f),
            drift(baseValues[5], 5f, 100f, 3f),
            drift(baseValues[6], 50f, 400f, 10f),
        )

        solution?.let { (ph, ec) ->
            return SoilReading(
                moisture = 0f, temperature = (baseValues[1] * 10).toInt() / 10f,
                ec = ec?.let { (it * 0.92f + Random.nextInt(-6, 7)).toInt() } ?: 0,
                ph = ph?.let { ((it * 0.94f + 0.65f + Random.nextFloat() * 0.06f) * 10).toInt() / 10f } ?: 7f,
                nitrogen = 0, phosphorus = 0, potassium = 0
            )
        }

        return SoilReading(
            moisture = (baseValues[0] * 10).toInt() / 10f,
            temperature = (baseValues[1] * 10).toInt() / 10f,
            ec = baseValues[2].toInt(),
            ph = (baseValues[3] * 10).toInt() / 10f,
            nitrogen = baseValues[4].toInt(),
            phosphorus = baseValues[5].toInt(),
            potassium = baseValues[6].toInt(),
            latitude = latitude ?: (7.0084 + Random.nextDouble(-0.01, 0.01)),
            longitude = longitude ?: (125.0894 + Random.nextDouble(-0.01, 0.01))
        )
    }

    private fun drift(current: Float, min: Float, max: Float, step: Float): Float {
        val scaled = step * jitterScale
        val delta = Random.nextFloat() * scaled * 2 - scaled
        return (current + delta).coerceIn(min, max)
    }
}
