package com.soiltester.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Locale

/** A bed or area the user tests repeatedly. Readings point at it through [SoilReading.plotId]. */
@Entity(tableName = "plots")
data class Plot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** [Crop.id] whose targets this plot's readings are judged against. */
    val crop: String,
    val size: Double? = null,
    /** One of [SizeUnit] ids. */
    val sizeUnit: String = SizeUnit.M2.id,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** When the user asked to be reminded to re-test, or null. */
    val retestDueAt: Long? = null
) {
    val cropInfo: Crop get() = Crop.fromId(crop)

    /** "Tomatoes · 6 m²" (size left out when unknown). */
    val subtitle: String
        get() = listOfNotNull(cropInfo.label, size?.let { SizeUnit.format(it, sizeUnit) }).joinToString(" · ")
}

enum class SizeUnit(val id: String, val label: String) {
    M2("m2", "m²"), FT2("ft2", "ft²"), HA("ha", "ha");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: M2
        fun format(size: Double, unit: String): String {
            val n = if (size % 1.0 == 0.0) size.toLong().toString() else "%.1f".format(Locale.US, size)
            return "$n ${fromId(unit).label}"
        }
    }
}
