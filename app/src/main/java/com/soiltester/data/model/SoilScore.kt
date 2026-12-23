package com.soiltester.data.model

import androidx.annotation.StringRes
import com.soiltester.L10n
import com.soiltester.R
import kotlin.math.max
import kotlin.math.roundToInt

enum class ValueStatus(@StringRes private val res: Int) {
    OPTIMAL(R.string.status_optimal), LOW(R.string.status_low), HIGH(R.string.status_high);
    val label: String get() = L10n.s(res)
}

enum class Grade(@StringRes private val res: Int) {
    GOOD(R.string.grade_good), FAIR(R.string.grade_fair), NEEDS_CARE(R.string.grade_needs_care);
    val label: String get() = L10n.s(res)
}

data class SensorResult(
    val sensor: Sensor,
    val value: Float,
    val target: TargetRange,
    val status: ValueStatus,
    /** 0 = in range; otherwise distance outside the range relative to the range width. */
    val severity: Float
)

data class Advice(val sensor: Sensor, val title: String, val body: String)

data class Evaluation(
    val crop: Crop,
    val results: List<SensorResult>,
    val score: Int,
    val grade: Grade,
    val inRange: Int,
    val advice: List<Advice>
) {
    fun of(sensor: Sensor): SensorResult = results.first { it.sensor == sensor }
}

/**
 * Soil health score (0–100) against a crop's targets.
 *
 * Each in-range reading scores 1. A reading outside its range scores at most 0.5,
 * falling to 0 once it is half a range-width away, so one clearly-low nutrient
 * costs roughly a grade step rather than collapsing the whole score.
 */
object SoilScore {

    fun evaluate(reading: SoilReading, crop: Crop): Evaluation {
        val results = Sensor.entries.map { sensor ->
            val v = sensor.of(reading)
            val t = crop.target(sensor)
            val status = when {
                v < t.min -> ValueStatus.LOW
                v > t.max -> ValueStatus.HIGH
                else -> ValueStatus.OPTIMAL
            }
            val dist = when (status) {
                ValueStatus.LOW -> t.min - v
                ValueStatus.HIGH -> v - t.max
                ValueStatus.OPTIMAL -> 0f
            }
            SensorResult(sensor, v, t, status, if (t.width > 0) dist / t.width else 0f)
        }

        val points = results.sumOf { res ->
            if (res.status == ValueStatus.OPTIMAL) 1.0
            else 0.5 * max(0f, 1f - res.severity * 2f).toDouble()
        }
        val score = (points / results.size * 100).roundToInt()
        val grade = when {
            score >= 80 -> Grade.GOOD
            score >= 65 -> Grade.FAIR
            else -> Grade.NEEDS_CARE
        }
        val advice = results
            .filter { it.status != ValueStatus.OPTIMAL }
            .sortedByDescending { it.severity }
            .map { adviceFor(it) }

        return Evaluation(
            crop = crop,
            results = results,
            score = score,
            grade = grade,
            inRange = results.count { it.status == ValueStatus.OPTIMAL },
            advice = advice
        )
    }

    /** Short "what's off" line for lists, e.g. "Nitrogen low" or "All in range". */
    fun headline(e: Evaluation): String {
        val worst = e.results.filter { it.status != ValueStatus.OPTIMAL }.maxByOrNull { it.severity }
            ?: return L10n.s(R.string.headline_all_in_range)
        return when {
            worst.sensor == Sensor.PH && worst.status == ValueStatus.LOW -> L10n.s(R.string.headline_ph_acidic)
            worst.sensor == Sensor.PH -> L10n.s(R.string.headline_ph_alkaline)
            worst.status == ValueStatus.LOW -> L10n.s(R.string.headline_low, worst.sensor.shortLabel, worst.sensor.inSentence)
            else -> L10n.s(R.string.headline_high, worst.sensor.shortLabel, worst.sensor.inSentence)
        }
    }

    private fun adviceFor(r: SensorResult): Advice {
        val low = r.status == ValueStatus.LOW
        val (title, body) = when (r.sensor) {
            Sensor.NITROGEN -> if (low) R.string.advice_n_low_t to R.string.advice_n_low_b
                else R.string.advice_n_high_t to R.string.advice_n_high_b
            Sensor.PHOSPHORUS -> if (low) R.string.advice_p_low_t to R.string.advice_p_low_b
                else R.string.advice_p_high_t to R.string.advice_p_high_b
            Sensor.POTASSIUM -> if (low) R.string.advice_k_low_t to R.string.advice_k_low_b
                else R.string.advice_k_high_t to R.string.advice_k_high_b
            Sensor.PH -> if (low) R.string.advice_ph_low_t to R.string.advice_ph_low_b
                else R.string.advice_ph_high_t to R.string.advice_ph_high_b
            Sensor.MOISTURE -> if (low) R.string.advice_m_low_t to R.string.advice_m_low_b
                else R.string.advice_m_high_t to R.string.advice_m_high_b
            Sensor.TEMPERATURE -> if (low) R.string.advice_t_low_t to R.string.advice_t_low_b
                else R.string.advice_t_high_t to R.string.advice_t_high_b
            Sensor.EC -> if (low) R.string.advice_ec_low_t to R.string.advice_ec_low_b
                else R.string.advice_ec_high_t to R.string.advice_ec_high_b
        }
        return Advice(r.sensor, L10n.s(title), L10n.s(body))
    }
}
