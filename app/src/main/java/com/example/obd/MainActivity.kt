package com.example.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.InputStream
import java.io.OutputStream
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var scanBtn: Button
    private lateinit var deviceListView: ListView
    private lateinit var statusText: TextView

    private val bluetoothAdapter: BluetoothAdapter? =
        BluetoothAdapter.getDefaultAdapter()

    private val deviceList = ArrayList<BluetoothDevice>()
    private lateinit var adapter: ArrayAdapter<String>

    private val uuid: UUID =
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        scanBtn = findViewById(R.id.scanBtn)
        deviceListView = findViewById(R.id.deviceListView)
        statusText = findViewById(R.id.statusText)

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1)
        deviceListView.adapter = adapter

        scanBtn.setOnClickListener {
            checkPermissionsAndScan()
        }

        deviceListView.setOnItemClickListener { _, _, position, _ ->
            val device = deviceList[position]
            connectToDevice(device)
        }

        registerReceiver(receiver, IntentFilter(BluetoothDevice.ACTION_FOUND))
    }

    private fun checkPermissionsAndScan() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_SCAN
                ) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(
                        Manifest.permission.BLUETOOTH_SCAN,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ),
                    1
                )
                return
            }
        }

        startScan()
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        deviceList.clear()
        adapter.clear()

        statusText.text = "Scanning..."

        bluetoothAdapter?.startDiscovery()
    }

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            if (BluetoothDevice.ACTION_FOUND == intent?.action) {
                val device: BluetoothDevice? =
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

                if (device != null && device.name != null) {
                    deviceList.add(device)
                    adapter.add("${device.name} - ${device.address}")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToDevice(device: BluetoothDevice) {

        statusText.text = "Connecting to ${device.name}..."

        try {
            bluetoothAdapter?.cancelDiscovery()

            val socket =
                device.createRfcommSocketToServiceRecord(uuid)

            socket.connect()

            val outputStream: OutputStream = socket.outputStream
            val inputStream: InputStream = socket.inputStream

            outputStream.write("ATZ\r".toByteArray())

            val buffer = ByteArray(1024)
            val bytes = inputStream.read(buffer)
            val response = String(buffer, 0, bytes)

            statusText.text = "Connected: $response"

            // ✅ ADDED CODE (ONLY THIS PART IS NEW)
            ObdDataActivity.bluetoothSocket = socket
            val intent = Intent(this, ObdDataActivity::class.java)
            startActivity(intent)

        } catch (e: Exception) {
            statusText.text = "Connection Failed: ${e.message}"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
    }
}