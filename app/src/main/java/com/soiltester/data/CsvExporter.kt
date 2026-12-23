package com.soiltester.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.soiltester.data.model.SoilReading
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object CsvExporter {

    fun export(context: Context, readings: List<SoilReading>): Intent? {
        if (readings.isEmpty()) return null

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val fileDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

        val csv = buildString {
            appendLine("Date,Label,Soil Type,Moisture(%),Temperature(C),pH,EC(uS/cm),Nitrogen(mg/kg),Phosphorus(mg/kg),Potassium(mg/kg),Latitude,Longitude,Device")
            readings.forEach { r ->
                appendLine(
                    "${dateFormat.format(Date(r.timestamp))}," +
                    "${r.label?.replace(",", ";") ?: ""}," +
                    "${r.soilType ?: ""}," +
                    "${r.moisture},${r.temperature},${r.ph},${r.ec}," +
                    "${r.nitrogen},${r.phosphorus},${r.potassium}," +
                    "${r.latitude ?: ""},${r.longitude ?: ""}," +
                    (r.deviceName?.replace(",", ";") ?: "")
                )
            }
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "soil_readings_$fileDate.csv")
        file.writeText(csv)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Soil Readings Export - $fileDate")
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
