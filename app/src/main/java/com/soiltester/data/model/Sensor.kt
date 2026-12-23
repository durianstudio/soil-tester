package com.soiltester.data.model

import androidx.annotation.StringRes
import com.soiltester.L10n
import com.soiltester.R
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The seven channels of the 7-in-1 probe, in the order the UI lists them.
 *
 * [tolerance] is how far apart the last few samples may be (in raw probe units)
 * for that channel to count as "settled" during a reading.
 */
enum class Sensor(
    @StringRes private val labelRes: Int,
    @StringRes private val shortLabelRes: Int,
    val tolerance: Float
) {
    MOISTURE(R.string.sensor_moisture, R.string.sensor_moisture, 1.5f),
    TEMPERATURE(R.string.sensor_temperature, R.string.sensor_temperature, 0.3f),
    PH(0, 0, 0.15f),
    EC(R.string.sensor_ec, R.string.sensor_ec_short, 40f),          // raw unit: µS/cm
    NITROGEN(R.string.sensor_nitrogen, R.string.sensor_nitrogen_short, 4f),
    PHOSPHORUS(R.string.sensor_phosphorus, R.string.sensor_phosphorus_short, 4f),
    POTASSIUM(R.string.sensor_potassium, R.string.sensor_potassium_short, 6f);

    val label: String get() = if (this == PH) "pH" else L10n.s(labelRes)
    val shortLabel: String get() = if (this == PH) "pH" else L10n.s(shortLabelRes)
    /** The short label as it reads mid-sentence: "the moisture", but "the pH". */
    val inSentence: String get() = if (this == PH) "pH" else shortLabel.lowercase()

    /** Raw probe value for this channel. */
    fun of(r: SoilReading): Float = when (this) {
        MOISTURE -> r.moisture
        TEMPERATURE -> r.temperature
        PH -> r.ph
        EC -> r.ec.toFloat()
        NITROGEN -> r.nitrogen.toFloat()
        PHOSPHORUS -> r.phosphorus.toFloat()
        POTASSIUM -> r.potassium.toFloat()
    }

    val isNutrient: Boolean get() = this == NITROGEN || this == PHOSPHORUS || this == POTASSIUM
}

/** Display formatting. Raw values come straight from the probe (EC in µS/cm, temperature in °C). */
object SensorFormat {

    fun value(sensor: Sensor, raw: Float, fahrenheit: Boolean = false): String = when (sensor) {
        Sensor.MOISTURE -> raw.roundToInt().toString()
        Sensor.TEMPERATURE -> "%.1f".format(Locale.US, if (fahrenheit) raw * 9f / 5f + 32f else raw)
        Sensor.PH -> "%.1f".format(Locale.US, raw)
        Sensor.EC -> ecMs(raw)
        else -> raw.roundToInt().toString()
    }

    fun unit(sensor: Sensor, fahrenheit: Boolean = false): String = when (sensor) {
        Sensor.MOISTURE -> "%"
        Sensor.TEMPERATURE -> if (fahrenheit) "°F" else "°C"
        Sensor.PH -> "pH"
        Sensor.EC -> "mS/cm"
        else -> "ppm"
    }

    /** Value plus unit, as used in the live-reading list ("34 %", "6.4", "1.2 mS/cm"). */
    fun withUnit(sensor: Sensor, raw: Float, fahrenheit: Boolean = false): String {
        val v = value(sensor, raw, fahrenheit)
        return if (sensor == Sensor.PH) v else "$v ${unit(sensor, fahrenheit)}"
    }

    /** Target range as shown under a reading: "30–45 %", "6.2–6.8", "18–26 °C", "1.0–2.5", "60–120". */
    fun range(sensor: Sensor, range: TargetRange, fahrenheit: Boolean = false): String {
        fun fmt(v: Float) = value(sensor, v, fahrenheit).let {
            if (sensor == Sensor.TEMPERATURE) it.removeSuffix(".0") else it
        }
        val unit = when (sensor) {
            Sensor.MOISTURE, Sensor.TEMPERATURE -> " ${unit(sensor, fahrenheit)}"
            else -> ""
        }
        return "${fmt(range.min)}–${fmt(range.max)}$unit"
    }

    private fun ecMs(microSiemens: Float): String {
        val ms = microSiemens / 1000f
        return if (ms >= 1f) "%.1f".format(Locale.US, ms) else "%.2f".format(Locale.US, ms)
    }
}
