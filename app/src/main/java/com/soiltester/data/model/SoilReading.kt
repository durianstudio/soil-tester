package com.soiltester.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "soil_readings")
data class SoilReading(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val moisture: Float,
    val temperature: Float,
    val ec: Int,
    val ph: Float,
    val nitrogen: Int,
    val phosphorus: Int,
    val potassium: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val label: String? = null,
    val synced: Boolean = false,
    val photoPath: String? = null,
    val deviceName: String? = null,
    val soilType: String? = null,
    val soilTypeConfidence: Double? = null,
    /** Crop id (see [Crop]) whose targets this reading was judged against. */
    val crop: String? = null,
    /** The [Plot] this reading belongs to. [label] keeps the plot's name for older screens. */
    val plotId: Long? = null
)
