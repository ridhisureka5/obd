package com.example.obd

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class VehicleHealthActivity : AppCompatActivity() {

    private lateinit var healthScoreText: TextView
    private lateinit var remainingLifeText: TextView
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vehicle_health)

        healthScoreText = findViewById(R.id.healthScoreText)
        remainingLifeText = findViewById(R.id.remainingLifeText)
        statusText = findViewById(R.id.statusText)
        progressBar = findViewById(R.id.healthProgress)

        startUpdatingHealth()
    }

    private fun startUpdatingHealth() {

        handler.post(object : Runnable {
            override fun run() {

                val speed = ObdDataActivity.liveSpeed
                val rpm = ObdDataActivity.liveRPM
                val temp = ObdDataActivity.liveTemp
                val voltage = ObdDataActivity.liveVoltage
                val load = ObdDataActivity.liveEngineLoad

                val health = calculateHealth(speed, rpm, temp, voltage, load)

                healthScoreText.text = health.toString()
                progressBar.progress = health

                remainingLifeText.text = "Remaining Life: ${health} days"

                if (health > 75) {
                    statusText.text = "Excellent"
                    statusText.setTextColor(Color.GREEN)
                } else if (health > 50) {
                    statusText.text = "Moderate"
                    statusText.setTextColor(Color.YELLOW)
                } else {
                    statusText.text = "Critical"
                    statusText.setTextColor(Color.RED)
                }

                handler.postDelayed(this, 2000)
            }
        })
    }

    private fun calculateHealth(
        speed: Int,
        rpm: Int,
        temp: Int,
        voltage: Double,
        load: Int
    ): Int {

        var score = 100

        if (temp > 100) score -= 20
        if (rpm > 4000) score -= 15
        if (voltage < 12) score -= 20
        if (load > 80) score -= 10
        if (speed > 120) score -= 10

        if (score < 0) score = 0

        return score
    }
}