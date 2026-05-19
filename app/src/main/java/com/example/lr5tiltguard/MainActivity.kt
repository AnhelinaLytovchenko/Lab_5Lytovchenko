package com.example.lr5tiltguard

import android.app.Activity
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

class MainActivity : Activity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null

    private lateinit var levelView: LevelView
    private lateinit var graphView: SparkLineView
    private lateinit var valuesText: TextView
    private lateinit var statusText: TextView
    private lateinit var statsText: TextView
    private lateinit var historyText: TextView
    private lateinit var pauseButton: Button

    private val history = ArrayDeque<String>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var basePitch = 0f
    private var baseRoll = 0f
    private var lastMagnitude = 9.81f
    private var maxTilt = 0f
    private var shakeCount = 0
    private var sampleCount = 0
    private var sumTilt = 0f
    private var lastShakeTime = 0L
    private var lastHistoryTime = 0L
    private var paused = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        setContentView(ScrollView(this).apply { addView(createUi()) })
    }

    private fun createUi(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 42, 36, 32)
            setBackgroundColor(Color.rgb(16, 24, 32))
            layoutParams = LinearLayout.LayoutParams(-1, -1)
        }

        root.addView(TextView(this).apply {
            text = "TiltGuard"
            textSize = 31f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Цифровий рівень + історія вимірювань акселерометра"
            textSize = 15f
            setTextColor(Color.rgb(200, 210, 220))
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 18)
        })

        levelView = LevelView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 430) }
        root.addView(levelView)

        valuesText = cardText("Очікування даних акселерометра...")
        root.addView(valuesText)

        statusText = cardText("Стан: спокій")
        root.addView(statusText)

        graphView = SparkLineView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 180).apply { setMargins(0, 16, 0, 16) }
            setBackgroundColor(Color.rgb(24, 34, 44))
        }
        root.addView(graphView)

        statsText = cardText("Статистика: max = 0°, avg = 0°, струшувань = 0")
        root.addView(statsText)

        historyText = cardText("Історія вимірювань:\nПоки що немає записів. Дані додаються приблизно раз на секунду.")
        root.addView(historyText)

        val buttonRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 18, 0, 0) }
        }
        buttonRow1.addView(Button(this).apply {
            text = "Калібрувати нуль"
            setOnClickListener { calibrate() }
        })
        buttonRow1.addView(Button(this).apply {
            text = "Скинути"
            setOnClickListener { resetStats() }
        })
        root.addView(buttonRow1)

        val buttonRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 10, 0, 0) }
        }
        pauseButton = Button(this).apply {
            text = "Пауза показників"
            setOnClickListener { togglePause() }
        }
        buttonRow2.addView(pauseButton)
        buttonRow2.addView(Button(this).apply {
            text = "Очистити історію"
            setOnClickListener { clearHistory() }
        })
        root.addView(buttonRow2)

        return root
    }

    private fun cardText(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 16f
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(24, 34, 44))
        setPadding(22, 18, 22, 18)
        layoutParams = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 10, 0, 0) }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.also { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        } ?: run {
            valuesText.text = "На пристрої немає акселерометра. Для емулятора відкрий Extended controls → Virtual sensors."
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER || paused) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val pitchRaw = Math.toDegrees(atan2(x.toDouble(), sqrt((y * y + z * z).toDouble()))).toFloat()
        val rollRaw = Math.toDegrees(atan2(y.toDouble(), sqrt((x * x + z * z).toDouble()))).toFloat()
        val pitch = pitchRaw - basePitch
        val roll = rollRaw - baseRoll
        val tilt = sqrt(pitch * pitch + roll * roll).coerceAtMost(90f)
        val magnitude = sqrt(x * x + y * y + z * z)
        val dynamicDelta = abs(magnitude - lastMagnitude)
        lastMagnitude = magnitude

        if (dynamicDelta > 4.2f && System.currentTimeMillis() - lastShakeTime > 450) {
            shakeCount++
            lastShakeTime = System.currentTimeMillis()
        }

        sampleCount++
        sumTilt += tilt
        maxTilt = maxOf(maxTilt, tilt)
        val avg = sumTilt / sampleCount
        val state = stateByTilt(tilt, dynamicDelta)

        levelView.updateValues(pitch, roll, tilt)
        graphView.addValue(tilt)

        valuesText.text = "X: %.2f м/с²   Y: %.2f м/с²   Z: %.2f м/с²\nPitch: %.1f°   Roll: %.1f°   Модуль: %.2f м/с²"
            .format(x, y, z, pitch, roll, magnitude)
        statusText.text = "Стан: $state"
        statsText.text = "Статистика: max = %.1f°, avg = %.1f°, струшувань = %d".format(maxTilt, avg, shakeCount)

        val now = System.currentTimeMillis()
        if (now - lastHistoryTime >= 1000) {
            lastHistoryTime = now
            addHistoryItem(now, tilt, pitch, roll, state)
        }
    }

    private fun addHistoryItem(time: Long, tilt: Float, pitch: Float, roll: Float, state: String) {
        if (history.size >= 12) history.removeFirst()
        val row = "${timeFormat.format(Date(time))}  |  нахил %.1f°  |  pitch %.1f°  |  roll %.1f°  |  $state"
            .format(tilt, pitch, roll)
        history.addLast(row)
        historyText.text = "Історія вимірювань:\n" + history.reversed().joinToString("\n")
    }

    private fun stateByTilt(tilt: Float, delta: Float): String = when {
        delta > 4.2f -> "різкий рух / струшування"
        tilt < 5f -> "майже рівно"
        tilt < 20f -> "легкий нахил"
        tilt < 45f -> "помітний нахил"
        else -> "сильний нахил"
    }

    private fun calibrate() {
        basePitch += levelView.pitch
        baseRoll += levelView.roll
        resetStats()
    }

    private fun resetStats() {
        maxTilt = 0f
        shakeCount = 0
        sampleCount = 0
        sumTilt = 0f
        statsText.text = "Статистика: max = 0°, avg = 0°, струшувань = 0"
    }

    private fun togglePause() {
        paused = !paused
        pauseButton.text = if (paused) "Продовжити" else "Пауза показників"
        statusText.text = if (paused) "Стан: показники зафіксовано на паузі" else "Стан: вимірювання продовжено"
    }

    private fun clearHistory() {
        history.clear()
        historyText.text = "Історія вимірювань:\nПоки що немає записів. Дані додаються приблизно раз на секунду."
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
