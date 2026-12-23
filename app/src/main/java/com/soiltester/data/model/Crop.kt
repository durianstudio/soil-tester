package com.soiltester.data.model

import androidx.annotation.StringRes
import com.soiltester.L10n
import com.soiltester.R

data class TargetRange(val min: Float, val max: Float) {
    val width: Float get() = max - min
    operator fun contains(v: Float): Boolean = v in min..max
}

private fun r(min: Number, max: Number) = TargetRange(min.toFloat(), max.toFloat())

/**
 * Target ranges per crop. EC is in µS/cm (raw probe units).
 *
 * "General" keeps the broad thresholds the app used before crops existed.
 * The Tomatoes values come from the Linang design; the other crops are
 * reasonable starting points and should be reviewed by an agronomist.
 */
enum class Crop(
    val id: String,
    @StringRes private val labelRes: Int,
    @StringRes private val singularRes: Int,
    val targets: Map<Sensor, TargetRange>
) {
    GENERAL(
        "general", R.string.crop_general, R.string.crop_general_singular,
        mapOf(
            Sensor.MOISTURE to r(20, 60), Sensor.TEMPERATURE to r(15, 30), Sensor.PH to r(6.0, 7.0),
            Sensor.EC to r(200, 800), Sensor.NITROGEN to r(40, 80), Sensor.PHOSPHORUS to r(20, 60),
            Sensor.POTASSIUM to r(100, 250)
        )
    ),
    TOMATOES(
        "tomatoes", R.string.crop_tomatoes, R.string.crop_tomatoes_singular,
        mapOf(
            Sensor.MOISTURE to r(30, 45), Sensor.TEMPERATURE to r(18, 26), Sensor.PH to r(6.2, 6.8),
            Sensor.EC to r(1000, 2500), Sensor.NITROGEN to r(60, 120), Sensor.PHOSPHORUS to r(25, 60),
            Sensor.POTASSIUM to r(150, 250)
        )
    ),
    PEPPERS(
        "peppers", R.string.crop_peppers, R.string.crop_peppers_singular,
        mapOf(
            Sensor.MOISTURE to r(30, 45), Sensor.TEMPERATURE to r(21, 29), Sensor.PH to r(6.0, 6.8),
            Sensor.EC to r(800, 2000), Sensor.NITROGEN to r(60, 120), Sensor.PHOSPHORUS to r(25, 60),
            Sensor.POTASSIUM to r(150, 250)
        )
    ),
    LETTUCE(
        "lettuce", R.string.crop_lettuce, R.string.crop_lettuce_singular,
        mapOf(
            Sensor.MOISTURE to r(35, 50), Sensor.TEMPERATURE to r(15, 22), Sensor.PH to r(6.0, 7.0),
            Sensor.EC to r(600, 1500), Sensor.NITROGEN to r(50, 100), Sensor.PHOSPHORUS to r(20, 50),
            Sensor.POTASSIUM to r(120, 200)
        )
    ),
    HERBS(
        "herbs", R.string.crop_herbs, R.string.crop_herbs_singular,
        mapOf(
            Sensor.MOISTURE to r(20, 40), Sensor.TEMPERATURE to r(15, 27), Sensor.PH to r(6.0, 7.5),
            Sensor.EC to r(400, 1200), Sensor.NITROGEN to r(30, 70), Sensor.PHOSPHORUS to r(15, 45),
            Sensor.POTASSIUM to r(100, 200)
        )
    ),
    CITRUS(
        "citrus", R.string.crop_citrus, R.string.crop_citrus_singular,
        mapOf(
            Sensor.MOISTURE to r(25, 40), Sensor.TEMPERATURE to r(20, 30), Sensor.PH to r(6.0, 7.0),
            Sensor.EC to r(400, 1200), Sensor.NITROGEN to r(50, 100), Sensor.PHOSPHORUS to r(20, 50),
            Sensor.POTASSIUM to r(150, 250)
        )
    );

    val label: String get() = L10n.s(labelRes)
    /** Used in phrases like "Tomato target". */
    val singular: String get() = L10n.s(singularRes)

    fun target(sensor: Sensor): TargetRange = targets.getValue(sensor)

    companion object {
        fun fromId(id: String?): Crop = entries.firstOrNull { it.id == id } ?: GENERAL
    }
}
