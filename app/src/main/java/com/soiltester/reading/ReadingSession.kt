package com.soiltester.reading

import com.soiltester.L10n
import com.soiltester.R

import com.soiltester.data.model.Crop
import com.soiltester.data.model.Sensor
import com.soiltester.data.model.SoilReading
import kotlin.math.roundToInt

enum class ReadingPhase {
    /** Sampling the probe until every sensor settles. */
    READING,
    /** Probe was unplugged (or stopped answering) mid-reading. */
    PAUSED,
    /** Reading finished but the values look like the probe isn't in soil. Nothing is saved. */
    CHECK_PROBE,
    /** Reading finished and passed the sanity check. */
    DONE
}

data class SensorState(val value: Float? = null, val settled: Boolean = false)

data class ProbeIssue(
    val sensor: Sensor,
    /** Formatted value, or null when the sensor never produced a steady value. */
    val value: Float?,
    val explanation: String
)

data class ReadingSession(
    /** Plot name, for display and the reading's label. */
    val plot: String?,
    val plotId: Long? = null,
    val crop: Crop,
    val phase: ReadingPhase = ReadingPhase.READING,
    /** 0..1 */
    val progress: Float = 0f,
    val sensors: Map<Sensor, SensorState> = Sensor.entries.associateWith { SensorState() },
    /** Final averaged reading, set once the reading finishes. */
    val result: SoilReading? = null,
    val issues: List<ProbeIssue> = emptyList(),
    /** True while the Results screen is showing (vs. the completed live-reading screen). */
    val showingResults: Boolean = false,
    val saved: Boolean = false
) {
    val title: String get() = plot?.let { "$it · ${crop.label}" } ?: crop.label
}

/**
 * Collects samples from the probe and decides when each sensor has settled:
 * a sensor is settled once its last [WINDOW] samples are all within the sensor's tolerance.
 * Once settled it stays settled, and its final value is the mean of that window.
 */
class SettleTracker {

    private val samples = mutableListOf<SoilReading>()
    private val settledValue = mutableMapOf<Sensor, Float>()

    val sampleCount: Int get() = samples.size
    val allSettled: Boolean get() = settledValue.size == Sensor.entries.size
    val timedOut: Boolean get() = samples.size >= MAX_SAMPLES

    fun add(reading: SoilReading) {
        samples += reading
        if (samples.size < WINDOW) return
        val window = samples.takeLast(WINDOW)
        for (sensor in Sensor.entries) {
            if (sensor in settledValue) continue
            val values = window.map { sensor.of(it) }
            if (values.max() - values.min() <= sensor.tolerance) {
                settledValue[sensor] = values.average().toFloat()
            }
        }
    }

    fun states(): Map<Sensor, SensorState> = Sensor.entries.associateWith { sensor ->
        val settled = settledValue[sensor]
        SensorState(
            value = settled ?: samples.lastOrNull()?.let { sensor.of(it) },
            settled = settled != null
        )
    }

    /** Settled sensors count fully; unsettled ones creep up to 75% as samples arrive. */
    fun progress(): Float {
        val n = samples.size.coerceAtMost(WINDOW)
        val perSensor = Sensor.entries.map { if (it in settledValue) 1f else n / (WINDOW + 1f) }
        return perSensor.average().toFloat()
    }

    fun unsettled(): Set<Sensor> = Sensor.entries.toSet() - settledValue.keys

    /** Final reading: settled means, or the last raw value for sensors that never settled. */
    fun result(template: SoilReading): SoilReading {
        fun v(s: Sensor) = settledValue[s] ?: s.of(samples.last())
        return template.copy(
            id = 0,
            timestamp = System.currentTimeMillis(),
            moisture = round1(v(Sensor.MOISTURE)),
            temperature = round1(v(Sensor.TEMPERATURE)),
            ph = round1(v(Sensor.PH)),
            ec = v(Sensor.EC).roundToInt(),
            nitrogen = v(Sensor.NITROGEN).roundToInt(),
            phosphorus = v(Sensor.PHOSPHORUS).roundToInt(),
            potassium = v(Sensor.POTASSIUM).roundToInt()
        )
    }

    private fun round1(f: Float) = (f * 10).roundToInt() / 10f

    companion object {
        const val WINDOW = 3
        /** Give up waiting for stragglers after this many samples (~20 s). */
        const val MAX_SAMPLES = 20
    }
}

/** Catches readings that are almost certainly the probe sitting in air or a fault. */
object ProbeCheck {
    fun issues(result: SoilReading, unsettled: Set<Sensor>): List<ProbeIssue> = buildList {
        if (result.moisture < 1f && Sensor.MOISTURE !in unsettled) {
            add(ProbeIssue(Sensor.MOISTURE, result.moisture, L10n.s(R.string.probe_issue_dry)))
        }
        if (result.ec == 0 && Sensor.EC !in unsettled) {
            add(ProbeIssue(Sensor.EC, 0f, L10n.s(R.string.probe_issue_zero)))
        }
        for (sensor in Sensor.entries.filter { it in unsettled }) {
            add(ProbeIssue(sensor, null, L10n.s(R.string.probe_issue_unsettled, sensor.inSentence)))
        }
    }
}
