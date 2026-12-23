package com.soiltester.data.model

import androidx.annotation.StringRes
import com.soiltester.L10n
import com.soiltester.R

/** One numbered step: a bold lead ("Add garden lime (apog).") followed by detail. */
data class FixStep(val lead: String, val detail: String)

data class Fix(
    /** Why it matters, after "{Crop} does best at {range}." */
    val why: String,
    val steps: List<FixStep>,
    /** Suggested days until re-testing after acting on this. */
    val retestDays: Int
)

private fun fix(@StringRes why: Int, days: Int, vararg steps: Pair<Int, Int>) = Fix(
    L10n.s(why),
    steps.map { (lead, detail) -> FixStep(L10n.s(lead), if (detail == 0) "" else L10n.s(detail)) },
    days
)

/** What to do about the worst reading on a plot's results (screen 10). */
object FixGuide {

    /** Days until a re-test when nothing is wrong. */
    const val ROUTINE_RETEST_DAYS = 28

    /** One line for the map card: "Nitrogen low — add compost or a nitrogen-rich fertilizer and re-test in 10–14 days." */
    fun summary(e: Evaluation): String {
        val worst = e.results.filter { it.status != ValueStatus.OPTIMAL }.maxByOrNull { it.severity }
            ?: return L10n.s(R.string.fix_summary_all_good)
        val npkFine = e.results.filter { it.sensor.isNutrient }.all { it.status == ValueStatus.OPTIMAL }
        val steps = fix(worst, npkFine).steps
        fun clause(s: String) = s.trimEnd('.').replaceFirstChar { it.lowercase() }
        return L10n.s(R.string.fix_summary, SoilScore.headline(e), clause(steps.first().lead), clause(steps.last().lead))
    }

    fun headline(r: SensorResult, crop: Crop): String {
        val forCrop = if (crop == Crop.GENERAL) "" else L10n.s(R.string.fix_for_crop, crop.label.lowercase())
        val value = SensorFormat.withUnit(r.sensor, r.value)
        val low = r.status == ValueStatus.LOW
        return when (r.sensor) {
            Sensor.PH -> L10n.s(if (low) R.string.fix_h_ph_low else R.string.fix_h_ph_high, value, forCrop)
            Sensor.MOISTURE -> L10n.s(if (low) R.string.fix_h_m_low else R.string.fix_h_m_high, value, forCrop)
            Sensor.TEMPERATURE -> L10n.s(if (low) R.string.fix_h_t_low else R.string.fix_h_t_high, value, forCrop)
            else -> L10n.s(if (low) R.string.fix_h_low else R.string.fix_h_high, r.sensor.shortLabel, value, forCrop, r.sensor.inSentence)
        }
    }

    /**
     * [npkFine] lets the pH explanation say "even though N, P and K are all in range",
     * which is the point the design makes: the nutrients are there but locked up.
     */
    fun fix(r: SensorResult, npkFine: Boolean): Fix {
        val low = r.status == ValueStatus.LOW
        return when (r.sensor) {
            Sensor.PH -> if (low) fix(
                if (npkFine) R.string.fix_ph_low_why_npk else R.string.fix_ph_low_why, 35,
                R.string.fix_ph_low_1 to R.string.fix_ph_low_1d,
                R.string.fix_ph_low_2 to R.string.fix_ph_low_2d,
                R.string.fix_ph_low_3 to R.string.fix_ph_low_3d
            ) else fix(
                if (npkFine) R.string.fix_ph_high_why_npk else R.string.fix_ph_high_why, 35,
                R.string.fix_ph_high_1 to R.string.fix_ph_high_1d,
                R.string.fix_ph_high_2 to R.string.fix_ph_high_2d,
                R.string.fix_ph_high_3 to R.string.fix_ph_high_3d
            )
            Sensor.NITROGEN -> if (low) fix(
                R.string.fix_n_low_why, 12,
                R.string.fix_n_low_1 to R.string.fix_n_low_1d,
                R.string.fix_n_low_2 to R.string.fix_n_low_2d,
                R.string.fix_n_low_3 to R.string.fix_n_low_3d
            ) else fix(
                R.string.fix_n_high_why, 18,
                R.string.fix_n_high_1 to R.string.fix_n_high_1d,
                R.string.fix_n_high_2 to R.string.fix_n_high_2d,
                R.string.fix_n_high_3 to 0
            )
            Sensor.PHOSPHORUS -> if (low) fix(
                R.string.fix_p_low_why, 25,
                R.string.fix_p_low_1 to R.string.fix_p_low_1d,
                R.string.fix_p_low_2 to R.string.fix_p_low_2d,
                R.string.fix_p_low_3 to 0
            ) else fix(
                R.string.fix_p_high_why, 60,
                R.string.fix_p_high_1 to R.string.fix_p_high_1d,
                R.string.fix_p_high_2 to R.string.fix_p_high_2d,
                R.string.fix_p_high_3 to R.string.fix_p_high_3d
            )
            Sensor.POTASSIUM -> if (low) fix(
                R.string.fix_k_low_why, 12,
                R.string.fix_k_low_1 to R.string.fix_k_low_1d,
                R.string.fix_k_low_2 to 0,
                R.string.fix_k_low_3 to 0
            ) else fix(
                R.string.fix_k_high_why, 25,
                R.string.fix_k_high_1 to 0,
                R.string.fix_k_high_2 to R.string.fix_k_high_2d,
                R.string.fix_k_high_3 to 0
            )
            Sensor.MOISTURE -> if (low) fix(
                R.string.fix_m_low_why, 1,
                R.string.fix_m_low_1 to R.string.fix_m_low_1d,
                R.string.fix_m_low_2 to R.string.fix_m_low_2d,
                R.string.fix_m_low_3 to R.string.fix_m_low_3d
            ) else fix(
                R.string.fix_m_high_why, 3,
                R.string.fix_m_high_1 to 0,
                R.string.fix_m_high_2 to R.string.fix_m_high_2d,
                R.string.fix_m_high_3 to 0
            )
            Sensor.TEMPERATURE -> if (low) fix(
                R.string.fix_t_low_why, 7,
                R.string.fix_t_low_1 to R.string.fix_t_low_1d,
                R.string.fix_t_low_2 to R.string.fix_t_low_2d,
                R.string.fix_t_low_3 to 0
            ) else fix(
                R.string.fix_t_high_why, 7,
                R.string.fix_t_high_1 to R.string.fix_t_high_1d,
                R.string.fix_t_high_2 to 0,
                R.string.fix_t_high_3 to 0
            )
            Sensor.EC -> if (low) fix(
                R.string.fix_ec_low_why, 14,
                R.string.fix_ec_low_1 to R.string.fix_ec_low_1d,
                R.string.fix_ec_low_2 to 0,
                R.string.fix_ec_low_3 to 0
            ) else fix(
                R.string.fix_ec_high_why, 10,
                R.string.fix_ec_high_1 to R.string.fix_ec_high_1d,
                R.string.fix_ec_high_2 to R.string.fix_ec_high_2d,
                R.string.fix_ec_high_3 to 0
            )
        }
    }
}
