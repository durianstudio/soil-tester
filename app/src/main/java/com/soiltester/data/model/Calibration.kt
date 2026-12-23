package com.soiltester.data.model

import com.soiltester.L10n
import com.soiltester.R

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Corrections applied in the app to the probe's raw pH and EC.
 * The probe itself is never written to, so clearing a calibration restores the factory readings.
 */
data class Calibration(
    /** Raw pH the probe showed in the pH 7.0 solution. */
    val phAt7: Float? = null,
    /** Raw pH the probe showed in the pH 4.0 solution. */
    val phAt4: Float? = null,
    val phCalibratedAt: Long? = null,
    /** Multiplier for raw EC, from a one-point check in 1413 µS/cm solution. */
    val ecFactor: Float? = null,
    val ecCalibratedAt: Long? = null
) {
    val hasPh: Boolean get() = phAt7 != null && phAt4 != null
    val hasEc: Boolean get() = ecFactor != null

    fun correctPh(raw: Float): Float {
        val m7 = phAt7 ?: return raw
        val m4 = phAt4 ?: return raw
        val slope = (PH_HIGH - PH_LOW) / (m7 - m4)
        return ((PH_HIGH + (raw - m7) * slope) * 10).roundToInt().coerceIn(0, 140) / 10f
    }

    fun correctEc(raw: Int): Int = ecFactor?.let { (raw * it).roundToInt() } ?: raw

    fun apply(r: SoilReading): SoilReading =
        if (!hasPh && !hasEc) r else r.copy(ph = correctPh(r.ph), ec = correctEc(r.ec))

    companion object {
        const val PH_HIGH = 7.0f
        const val PH_LOW = 4.0f
        const val EC_STANDARD = 1413
        /** Recommended time between calibrations. */
        const val DUE_MONTHS = 3

        /**
         * Why a pH calibration can't be used, or null when it looks sound.
         * A healthy probe reads the two solutions about 3 pH apart and within ~1.5 of the true value.
         */
        fun phProblem(at7: Float, at4: Float): String? {
            val span = at7 - at4
            return when {
                span <= 0f -> L10n.s(R.string.cal_err_swapped)
                span < 1.5f || span > 4.5f ->
                    L10n.s(R.string.cal_err_span, "%.1f".format(java.util.Locale.US, span))
                abs(at7 - PH_HIGH) > 1.5f || abs(at4 - PH_LOW) > 1.5f ->
                    L10n.s(R.string.cal_err_offset)
                else -> null
            }
        }

        fun ecProblem(measured: Int): String? {
            val factor = EC_STANDARD.toFloat() / measured.coerceAtLeast(1)
            return when {
                measured <= 0 -> L10n.s(R.string.cal_err_ec_zero)
                factor < 0.5f || factor > 2f ->
                    L10n.s(R.string.cal_err_ec_far, measured, EC_STANDARD)
                else -> null
            }
        }
    }
}
