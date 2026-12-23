package com.soiltester.data

import com.soiltester.R
import com.soiltester.L10n
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.soiltester.data.model.SoilReading
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object BackupManager {

    private val gson = Gson()

    fun exportBackup(context: Context, readings: List<SoilReading>): Intent? {
        if (readings.isEmpty()) return null

        val json = gson.toJson(readings)
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(dir, "soiltester_backup_$dateStr.json")
        file.writeText(json)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, L10n.s(R.string.backup_subject, dateStr))
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun parseBackup(context: Context, uri: Uri): List<SoilReading>? {
        return try {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                ?: return null
            val type = object : TypeToken<List<SoilReading>>() {}.type
            gson.fromJson(json, type)
        } catch (_: Exception) {
            null
        }
    }
}
