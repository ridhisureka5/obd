package com.example.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothSocket
import android.graphics.Color
import android.os.Bundle
import android.widget.TextView
import android.widget.Button
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import java.io.InputStream
import java.io.OutputStream

class ObdDataActivity : AppCompatActivity() {

    companion object {
        var bluetoothSocket: BluetoothSocket? = null

        // 🔥 LIVE VALUES FOR VEHICLE HEALTH PAGE
        var liveSpeed = 0
        var liveRPM = 0
        var liveTemp = 0
        var liveVoltage = 0.0
        var liveThrottle = 0
        var liveEngineLoad = 0
    }

    private lateinit var speedText: TextView
    private lateinit var rpmText: TextView
    private lateinit var tempText: TextView
    private lateinit var throttleText: TextView
    private lateinit var engineLoadText: TextView
    private lateinit var intakeTempText: TextView
    private lateinit var voltageText: TextView
    private lateinit var mapText: TextView
    private lateinit var timingText: TextView
    private lateinit var connectionStatus: TextView
    private lateinit var checkEngine: TextView
    private lateinit var speedChart: LineChart
    private lateinit var healthBtn: Button   // 🔥 ADDED

    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    private val entries = ArrayList<Entry>()
    private var xValue = 0f
    private var dataSet: LineDataSet? = null

    private var isRunning = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_obd_data)

        speedText = findViewById(R.id.speedText)
        rpmText = findViewById(R.id.rpmText)
        tempText = findViewById(R.id.tempText)
        throttleText = findViewById(R.id.throttleText)
        engineLoadText = findViewById(R.id.engineLoadText)
        intakeTempText = findViewById(R.id.intakeTempText)
        voltageText = findViewById(R.id.voltageText)
        mapText = findViewById(R.id.mapText)
        timingText = findViewById(R.id.timingText)
        connectionStatus = findViewById(R.id.connectionStatus)
        checkEngine = findViewById(R.id.checkEngine)
        speedChart = findViewById(R.id.speedChart)
        healthBtn = findViewById(R.id.healthBtn)   // 🔥 ADDED

        // 🔥 BUTTON CLICK TO OPEN VEHICLE HEALTH PAGE
        healthBtn.setOnClickListener {
            startActivity(Intent(this, VehicleHealthActivity::class.java))
        }

        connectionStatus.text = "● Connected"
        connectionStatus.setTextColor(Color.GREEN)

        speedChart.description.isEnabled = false
        speedChart.setTouchEnabled(false)
        speedChart.setPinchZoom(false)
        speedChart.axisRight.isEnabled = false
        speedChart.xAxis.setDrawGridLines(false)
        speedChart.axisLeft.axisMinimum = 0f
        speedChart.axisLeft.axisMaximum = 120f

        bluetoothSocket?.let {
            inputStream = it.inputStream
            outputStream = it.outputStream
            initializeELM()
            startReadingData()
        }
    }

    private fun initializeELM() {
        sendCommand("ATZ")
        sendCommand("ATE0")
        sendCommand("ATL0")
        sendCommand("ATS0")
        sendCommand("ATH0")
    }

    @SuppressLint("MissingPermission")
    private fun startReadingData() {

        Thread {
            while (isRunning) {
                try {

                    val speed = getSpeed()
                    val rpm = getRPM()
                    val temp = getCoolantTemp()
                    val throttle = getThrottle()
                    val load = getEngineLoad()
                    val intakeTemp = getIntakeTemp()
                    val voltage = getVoltage()
                    val map = getMAP()
                    val timing = getTimingAdvance()

                    // 🔥 STORE LIVE VALUES
                    liveSpeed = speed
                    liveRPM = rpm
                    liveTemp = temp
                    liveVoltage = voltage
                    liveThrottle = throttle
                    liveEngineLoad = load

                    runOnUiThread {

                        speedText.text = "Speed: $speed km/h"
                        rpmText.text = "RPM: $rpm"
                        tempText.text = "Coolant Temp: $temp °C"
                        throttleText.text = "Throttle: $throttle %"
                        engineLoadText.text = "Engine Load: $load %"
                        intakeTempText.text = "Intake Temp: $intakeTemp °C"
                        voltageText.text = "Battery: $voltage V"
                        mapText.text = "MAP: $map kPa"
                        timingText.text = "Timing Advance: $timing°"

                        if (temp > 105) {
                            tempText.setTextColor(Color.RED)
                            checkEngine.visibility = TextView.VISIBLE
                        } else {
                            tempText.setTextColor(Color.CYAN)
                            checkEngine.visibility = TextView.GONE
                        }

                        addEntryToChart(speed)
                    }

                    Thread.sleep(2000)

                } catch (e: Exception) {
                    isRunning = false
                }
            }
        }.start()
    }

    private fun addEntryToChart(speed: Int) {

        entries.add(Entry(xValue, speed.toFloat()))
        xValue++

        if (dataSet == null) {
            dataSet = LineDataSet(entries, "Speed (km/h)")
            dataSet!!.color = Color.CYAN
            dataSet!!.setDrawCircles(true)
            dataSet!!.setDrawValues(false)
            dataSet!!.lineWidth = 2f
        }

        speedChart.data = LineData(dataSet)
        speedChart.invalidate()
    }

    private fun sendAndRead(cmd: String): String {

        inputStream?.available()?.let {
            if (it > 0) {
                val clear = ByteArray(it)
                inputStream?.read(clear)
            }
        }

        sendCommand(cmd)

        val response = StringBuilder()
        val buffer = ByteArray(1024)

        while (true) {
            val bytes = inputStream?.read(buffer) ?: break
            val chunk = String(buffer, 0, bytes)
            response.append(chunk)
            if (chunk.contains(">")) break
        }

        return response.toString()
            .replace("\r", "")
            .replace("\n", "")
            .replace(" ", "")
            .replace(">", "")
            .uppercase()
            .trim()
    }

    private fun sendCommand(command: String) {
        outputStream?.write("$command\r".toByteArray())
        Thread.sleep(200)
    }

    private fun parseA(response: String, pid: String): Int {
        return try {
            val start = response.indexOf("41$pid")
            if (start == -1) return 0
            val valueHex = response.substring(start + 4, start + 6)
            Integer.parseInt(valueHex, 16)
        } catch (e: Exception) { 0 }
    }

    private fun getSpeed() = parseA(sendAndRead("010D"), "0D")
    private fun getCoolantTemp() = parseA(sendAndRead("0105"), "05") - 40
    private fun getIntakeTemp() = parseA(sendAndRead("010F"), "0F") - 40
    private fun getThrottle() = (parseA(sendAndRead("0111"), "11") * 100) / 255
    private fun getEngineLoad() = (parseA(sendAndRead("0104"), "04") * 100) / 255
    private fun getMAP() = parseA(sendAndRead("010B"), "0B")
    private fun getTimingAdvance() = (parseA(sendAndRead("010E"), "0E") / 2) - 64

    private fun getRPM(): Int {
        val response = sendAndRead("010C")
        return try {
            val start = response.indexOf("410C")
            if (start == -1) return 0
            val A = Integer.parseInt(response.substring(start + 4, start + 6), 16)
            val B = Integer.parseInt(response.substring(start + 6, start + 8), 16)
            ((A * 256) + B) / 4
        } catch (e: Exception) { 0 }
    }

    private fun getVoltage(): Double {
        val response = sendAndRead("0142")
        return try {
            val start = response.indexOf("4142")
            if (start == -1) return 0.0
            val A = Integer.parseInt(response.substring(start + 4, start + 6), 16)
            val B = Integer.parseInt(response.substring(start + 6, start + 8), 16)
            ((A * 256) + B) / 1000.0
        } catch (e: Exception) { 0.0 }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
    }
}