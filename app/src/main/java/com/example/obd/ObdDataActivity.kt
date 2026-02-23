package com.example.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothSocket
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.InputStream
import java.io.OutputStream

class ObdDataActivity : AppCompatActivity() {

    companion object {
        var bluetoothSocket: BluetoothSocket? = null
    }

    private lateinit var speedText: TextView
    private lateinit var rpmText: TextView
    private lateinit var tempText: TextView

    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_obd_data)

        speedText = findViewById(R.id.speedText)
        rpmText = findViewById(R.id.rpmText)
        tempText = findViewById(R.id.tempText)

        bluetoothSocket?.let {
            inputStream = it.inputStream
            outputStream = it.outputStream
            initializeELM327()
            startReadingData()
        }
    }

    private fun initializeELM327() {
        sendCommand("ATZ")
        sendCommand("ATE0")   // echo off
        sendCommand("ATL0")   // linefeed off
        sendCommand("ATS0")   // spaces off
        sendCommand("ATH0")   // headers off
    }

    @SuppressLint("MissingPermission")
    private fun startReadingData() {

        Thread {
            while (true) {
                try {

                    val speed = getSpeed()
                    val rpm = getRPM()
                    val temp = getCoolantTemp()

                    runOnUiThread {
                        speedText.text = "Speed: $speed km/h"
                        rpmText.text = "RPM: $rpm"
                        tempText.text = "Engine Temp: $temp °C"
                    }

                    Thread.sleep(2000)

                } catch (e: Exception) {
                    e.printStackTrace()
                    break
                }
            }
        }.start()
    }

    private fun getSpeed(): Int {
        val response = sendAndRead("010D")
        return try {
            val valueHex = response.substringAfter("410D").take(2)
            Integer.parseInt(valueHex, 16)
        } catch (e: Exception) { 0 }
    }

    private fun getRPM(): Int {
        val response = sendAndRead("010C")
        return try {
            val valueHex = response.substringAfter("410C").take(4)
            val A = Integer.parseInt(valueHex.substring(0, 2), 16)
            val B = Integer.parseInt(valueHex.substring(2, 4), 16)
            ((A * 256) + B) / 4
        } catch (e: Exception) { 0 }
    }

    private fun getCoolantTemp(): Int {
        val response = sendAndRead("0105")
        return try {
            val valueHex = response.substringAfter("4105").take(2)
            Integer.parseInt(valueHex, 16) - 40
        } catch (e: Exception) { 0 }
    }

    private fun sendAndRead(command: String): String {
        sendCommand(command)
        Thread.sleep(300)

        val buffer = ByteArray(1024)
        val bytes = inputStream?.read(buffer) ?: 0
        return String(buffer, 0, bytes)
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .replace(" ", "")
            .trim()
    }

    private fun sendCommand(command: String) {
        outputStream?.write("$command\r".toByteArray())
        Thread.sleep(200)
    }
}