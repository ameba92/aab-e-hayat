package com.aabehayat.ahkam

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class QiblaSensorManager(
  private val context: Context,
  private val onHeading: (trueHeading: Double, accuracy: Int, declination: Float, source: String) -> Unit
) : SensorEventListener {

  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
  private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  private val magSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

  private var isRunning = false
  private var useRotationVector = false
  private var declinationDeg = 0f
  private var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM

  private val rotationMatrix = FloatArray(9)
  private val remappedMatrix = FloatArray(9)
  private val orientation = FloatArray(3)
  private val gravity = FloatArray(3)
  private val geomagnetic = FloatArray(3)
  private var hasGravity = false
  private var hasGeo = false

  // Circular low-pass EMA filter to prevent 359° -> 0° jumps and smooth hand tremor
  private var smoothSin = 0.0
  private var smoothCos = 1.0
  private var initializedSmooth = false
  private var lastEmitMs = 0L

  fun start(lat: Double, lng: Double): Boolean {
    stop()
    declinationDeg = try {
      GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()).declination
    } catch (_: Exception) {
      0f
    }

    initializedSmooth = false
    hasGravity = false
    hasGeo = false

    if (rotationSensor != null) {
      useRotationVector = true
      sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI)
      // Also listen to magnetometer solely to get real-time magnetic calibration accuracy updates
      if (magSensor != null) {
        sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_NORMAL)
      }
      isRunning = true
      return true
    }

    if (accelSensor != null && magSensor != null) {
      useRotationVector = false
      sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI)
      sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_UI)
      isRunning = true
      return true
    }

    return false
  }

  fun stop() {
    if (isRunning) {
      sensorManager.unregisterListener(this)
      isRunning = false
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
      currentAccuracy = accuracy
    }
  }

  override fun onSensorChanged(event: SensorEvent) {
    var rawAzimuthDeg: Double? = null

    if (useRotationVector && event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
      SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
      rawAzimuthDeg = extractAzimuthFromMatrix(rotationMatrix)
    } else if (!useRotationVector) {
      val alpha = 0.8f
      if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
        if (!hasGravity) {
          System.arraycopy(event.values, 0, gravity, 0, 3)
          hasGravity = true
        } else {
          gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
          gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
          gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
        }
      } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
        if (!hasGeo) {
          System.arraycopy(event.values, 0, geomagnetic, 0, 3)
          hasGeo = true
        } else {
          geomagnetic[0] = alpha * geomagnetic[0] + (1 - alpha) * event.values[0]
          geomagnetic[1] = alpha * geomagnetic[1] + (1 - alpha) * event.values[1]
          geomagnetic[2] = alpha * geomagnetic[2] + (1 - alpha) * event.values[2]
        }
      }
      if (hasGravity && hasGeo && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
        rawAzimuthDeg = extractAzimuthFromMatrix(rotationMatrix)
      }
    }

    val magAzimuth = rawAzimuthDeg ?: return
    val trueAzimuth = (magAzimuth + declinationDeg + 360.0) % 360.0

    val rad = Math.toRadians(trueAzimuth)
    val s = sin(rad)
    val c = cos(rad)
    if (!initializedSmooth) {
      smoothSin = s
      smoothCos = c
      initializedSmooth = true
    } else {
      val k = 0.18
      smoothSin += k * (s - smoothSin)
      smoothCos += k * (c - smoothCos)
    }

    val now = System.currentTimeMillis()
    if (now - lastEmitMs < 55L) return
    lastEmitMs = now

    val filtered = (Math.toDegrees(atan2(smoothSin, smoothCos)) + 360.0) % 360.0
    val rounded = Math.round(filtered * 10.0) / 10.0
    val source = if (useRotationVector) "rotation_vector" else "mag_accel"
    onHeading(rounded, currentAccuracy, declinationDeg, source)
  }

  private fun extractAzimuthFromMatrix(matrix: FloatArray): Double {
    SensorManager.getOrientation(matrix, orientation)
    val pitchRad = orientation[1]
    // If phone is tilted nearly vertical (>60°), remap Z axis to Y for stable upright holding
    val useMatrix = if (abs(Math.toDegrees(pitchRad.toDouble())) > 60.0) {
      SensorManager.remapCoordinateSystem(
        matrix,
        SensorManager.AXIS_X,
        SensorManager.AXIS_Z,
        remappedMatrix
      )
      remappedMatrix
    } else {
      matrix
    }
    SensorManager.getOrientation(useMatrix, orientation)
    val azimuthDeg = Math.toDegrees(orientation[0].toDouble())
    return (azimuthDeg + 360.0) % 360.0
  }
}
