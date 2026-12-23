package com.soiltester.usb

import com.soiltester.R
import com.soiltester.L10n
import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.soiltester.data.model.SoilReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class ModbusReader(private val context: Context) {

    private var port: UsbSerialPort? = null

    data class ConnectionState(
        val connected: Boolean,
        val deviceName: String? = null,
        val error: String? = null
    )

    fun findDevice(): UsbSerialDriver? {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        return UsbSerialProber.getDefaultProber().findAllDrivers(manager).firstOrNull()
    }

    fun connect(driver: UsbSerialDriver): ConnectionState {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager

        if (!manager.hasPermission(driver.device)) {
            return ConnectionState(false, error = L10n.s(R.string.err_usb_required))
        }

        val connection = manager.openDevice(driver.device)
            ?: return ConnectionState(false, error = L10n.s(R.string.err_cant_open))

        port = driver.ports[0].apply {
            open(connection)
            setParameters(9600, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
        }

        return ConnectionState(true, deviceName = driver.device.productName ?: "Soil Sensor")
    }

    fun disconnect() {
        try { port?.close() } catch (_: IOException) {}
        port = null
    }

    val isConnected: Boolean get() = port != null

    suspend fun readSoil(latitude: Double? = null, longitude: Double? = null): SoilReading? =
        withContext(Dispatchers.IO) {
            val p = port ?: return@withContext null
            try {
                val registers = readHoldingRegisters(p, slaveAddress = 1, startRegister = 0, count = 7)
                    ?: return@withContext null

                SoilReading(
                    moisture = registers[0] / 10f,
                    temperature = registers[1] / 10f,
                    ec = registers[2],
                    ph = registers[3] / 10f,
                    nitrogen = registers[4],
                    phosphorus = registers[5],
                    potassium = registers[6],
                    latitude = latitude,
                    longitude = longitude
                )
            } catch (e: IOException) {
                null
            }
        }

    private fun readHoldingRegisters(
        port: UsbSerialPort,
        slaveAddress: Int,
        startRegister: Int,
        count: Int
    ): IntArray? {
        // Build Modbus RTU request: [addr][0x03][regHi][regLo][countHi][countLo][crcLo][crcHi]
        val request = ByteArray(8)
        request[0] = slaveAddress.toByte()
        request[1] = 0x03 // Read Holding Registers
        request[2] = (startRegister shr 8).toByte()
        request[3] = (startRegister and 0xFF).toByte()
        request[4] = (count shr 8).toByte()
        request[5] = (count and 0xFF).toByte()

        val crc = crc16(request, 6)
        request[6] = (crc and 0xFF).toByte()
        request[7] = (crc shr 8).toByte()

        port.write(request, 1000)
        Thread.sleep(200)

        val response = ByteArray(5 + count * 2)
        val bytesRead = port.read(response, 1000)

        if (bytesRead < 5 + count * 2) return null
        if (response[1] != 0x03.toByte()) return null

        val values = IntArray(count)
        for (i in 0 until count) {
            val offset = 3 + i * 2
            values[i] = ((response[offset].toInt() and 0xFF) shl 8) or
                    (response[offset + 1].toInt() and 0xFF)
        }
        return values
    }

    private fun crc16(data: ByteArray, length: Int): Int {
        var crc = 0xFFFF
        for (i in 0 until length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) {
                crc = if (crc and 1 != 0) (crc shr 1) xor 0xA001 else crc shr 1
            }
        }
        return crc
    }
}
