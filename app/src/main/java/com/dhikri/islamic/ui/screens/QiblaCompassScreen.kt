package com.dhikri.islamic.ui.screens

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dhikri.islamic.R
import com.dhikri.islamic.domain.util.PrayerCity
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import com.dhikri.islamic.domain.util.QiblaMath
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QiblaCompassScreen(cityName: String, onCity: (String)->Unit, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cities = remember { PrayerTimesCalculator.cities }
    var selectedCity by remember(cityName) { mutableStateOf(cities.firstOrNull { it.nameArabic==cityName } ?: cities.first()) }
    val activeLat = selectedCity.latitude
    val activeLon = selectedCity.longitude

    // Normalized true geographic azimuth [0, 360) for readouts & alignment check
    var trueAzimuthDeg by remember { mutableFloatStateOf(0f) }
    // Continuous unwrapped azimuth for smooth rotation without 359° -> 0° spin glitch
    var continuousAzimuthDeg by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }
    var reliable by remember { mutableStateOf(false) }
    var wasAligned by remember { mutableStateOf(false) }

    // True geographic Qibla bearing & distance using verified WGS-84 Kaaba coordinates
    val qiblaBearing = remember(activeLat, activeLon) {
        QiblaMath.calculateQiblaBearing(activeLat, activeLon).toFloat()
    }
    val distanceKm = remember(activeLat, activeLon) {
        QiblaMath.distanceToKaabaKm(activeLat, activeLon).roundToInt()
    }
    // Magnetic declination (degrees East positive) to convert Magnetic North -> True Geographic North
    val magneticDeclination = remember(activeLat, activeLon) {
        runCatching {
            GeomagneticField(
                activeLat.toFloat(),
                activeLon.toFloat(),
                0f,
                System.currentTimeMillis()
            ).declination
        }.getOrDefault(0f)
    }

    // Lifecycle-bound compass sensor with ROTATION_VECTOR + ACCEL/MAG fallback, tilt compensation & continuous unwrapping
    DisposableEffect(context, lifecycleOwner, magneticDeclination) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val useRotVector = rotSensor != null

        if (!useRotVector && (accelSensor == null || magSensor == null)) {
            hasSensor = false
            onDispose { }
        } else {
            var smoothedAzimuth = -1f
            var unwrappedAzimuth = 0f
            val gravity = FloatArray(3)
            val geomagnetic = FloatArray(3)
            var hasGravity = false
            var hasGeomagnetic = false

            fun publishTrueAzimuth(trueDeg: Float) {
                if (smoothedAzimuth < 0f) {
                    smoothedAzimuth = trueDeg
                    unwrappedAzimuth = trueDeg
                    trueAzimuthDeg = trueDeg
                    continuousAzimuthDeg = trueDeg
                    return
                }
                val nextSmoothed = QiblaMath.smoothAzimuth(smoothedAzimuth, trueDeg, alpha = 0.15f)
                val step = QiblaMath.shortestAngleDelta(nextSmoothed, smoothedAzimuth)
                if (abs(step) >= 0.35f) {
                    smoothedAzimuth = nextSmoothed
                    unwrappedAzimuth += step
                    trueAzimuthDeg = nextSmoothed
                    continuousAzimuthDeg = unwrappedAzimuth
                }
            }

            val listener = object : SensorEventListener {
                val rotMatrix = FloatArray(9)
                val remappedMatrix = FloatArray(9)
                val orient = FloatArray(3)

                override fun onSensorChanged(event: SensorEvent) {
                    val isHeadingSensor = event.sensor.type == Sensor.TYPE_ROTATION_VECTOR ||
                        event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD
                    if (isHeadingSensor && event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) {
                        reliable = false
                        hasGeomagnetic = false
                        return
                    }
                    val gotMatrix = when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            // Truncate to 4 floats for ColorOS/Xiaomi/Samsung HAL compatibility
                            val safeVec = if (event.values.size > 4) {
                                floatArrayOf(event.values[0], event.values[1], event.values[2], event.values[3])
                            } else {
                                event.values
                            }
                            SensorManager.getRotationMatrixFromVector(rotMatrix, safeVec)
                            true
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            val a = 0.2f
                            for (i in 0..2) {
                                gravity[i] = if (hasGravity) gravity[i] + a * (event.values[i] - gravity[i]) else event.values[i]
                            }
                            hasGravity = true
                            hasGeomagnetic && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            val a = 0.2f
                            for (i in 0..2) {
                                geomagnetic[i] = if (hasGeomagnetic) geomagnetic[i] + a * (event.values[i] - geomagnetic[i]) else event.values[i]
                            }
                            hasGeomagnetic = true
                            hasGravity && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)
                        }
                        else -> false
                    }

                    if (!gotMatrix) {
                        reliable = false
                        return
                    }
                    if (isHeadingSensor || hasGeomagnetic) reliable = true

                    SensorManager.getOrientation(rotMatrix, orient)
                    val pitchDeg = Math.toDegrees(orient[1].toDouble())
                    // If user holds the phone tilted upright (> 55°), remap Z axis so heading stays accurate
                    val activeMatrix = if (abs(pitchDeg) > 55.0) {
                        SensorManager.remapCoordinateSystem(
                            rotMatrix,
                            SensorManager.AXIS_X,
                            SensorManager.AXIS_Z,
                            remappedMatrix
                        )
                        remappedMatrix
                    } else {
                        rotMatrix
                    }
                    SensorManager.getOrientation(activeMatrix, orient)
                    val magneticDeg = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
                    val trueDeg = QiblaMath.applyMagneticDeclination(magneticDeg, magneticDeclination)
                    publishTrueAzimuth(trueDeg)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    if (sensor?.type != Sensor.TYPE_ACCELEROMETER && accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) {
                        reliable = false
                        hasGeomagnetic = false
                    }
                }
            }

            fun registerSensors() {
                reliable = false
                hasGeomagnetic = false
                hasGravity = false
                smoothedAzimuth = -1f
                if (useRotVector) {
                    sensorManager.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_GAME)
                } else {
                    sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
                    sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_GAME)
                }
            }

            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> registerSensors()
                    Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                registerSensors()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                sensorManager.unregisterListener(listener)
            }
        }
    }

    val diffToQibla = QiblaMath.shortestAngleDelta(qiblaBearing, trueAzimuthDeg)
    val isAligned = hasSensor && reliable && abs(diffToQibla) <= 5f

    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned && hasSensor) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(45L)
                }
            }
        }
        wasAligned = isAligned
    }

    // Continuous rotation values prevent 359° -> 0° reverse spinning
    val dialRotation by animateFloatAsState(
        targetValue = -continuousAzimuthDeg,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 220f),
        label = "qibla_dial"
    )
    val needleRotation by animateFloatAsState(
        targetValue = qiblaBearing - continuousAzimuthDeg,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 220f),
        label = "qibla_needle"
    )

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgGradient = if (isDarkTheme) {
        listOf(Color(0xFF061124), EmeraldDark, Color(0xFF10284B))
    } else {
        listOf(Color(0xFFF8F4EC), Color(0xFFF0EADF), Color(0xFFE7DFD0))
    }
    val cardBg = if (isDarkTheme) Color(0xFF122847).copy(alpha = 0.9f) else Color.White.copy(alpha = 0.96f)
    val primaryText = if (isDarkTheme) Color.White else EmeraldDark
    val secondaryText = if (isDarkTheme) Color.White.copy(alpha = 0.72f) else EmeraldDark.copy(alpha = 0.72f)
    val goldAccent = if (isDarkTheme) SoftGold else Color(0xFF9C7826)
    val activeLocationLabel = selectedCity.nameArabic

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgGradient))
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                DhikriCompactTopBar(
                    title = "اتجاه القبلة",
                    onBack = onBack
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding).verticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                var menu by remember { mutableStateOf(false) }
                var guidance by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { menu = true }) {
                        Icon(Icons.Default.LocationOn,null)
                        Text("  $activeLocationLabel  ⌄",fontSize=18.sp)
                    }
                    DropdownMenu(menu,{menu=false}) {
                        cities.forEach { c-> DropdownMenuItem(text={Text(c.nameArabic)},onClick={selectedCity=c;onCity(c.nameArabic);menu=false}) }
                    }
                }
                if (guidance) {
                    AlertDialog(onDismissRequest={guidance=false}, title={Text("معايرة البوصلة")},
                    text={Text("ابتعد عن المعادن والمغناطيس. حرّك الهاتف على شكل الرقم 8 عدة مرات، ثم ضعه أفقيًا وانتظر ثبات القراءة. يُحسب الاتجاه من المدينة المختارة.")},
                    confirmButton={TextButton(onClick={guidance=false}) {Text("حسنًا")}})
                }

                Box(Modifier.fillMaxWidth().height(158.dp)) {
                    Image(painterResource(if (isDarkTheme) R.drawable.kaaba_night else R.drawable.kaaba_day),
                        "الكعبة المشرفة", Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        0f to bgGradient.first().copy(alpha=.48f), .27f to Color.Transparent,
                        .65f to Color.Transparent, 1f to bgGradient[1])))
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(Modifier.widthIn(max=282.dp).fillMaxWidth(.79f).aspectRatio(1f),
                        contentAlignment = Alignment.Center) {
                        val rim = if (isAligned) Color(0xFF39BF84) else goldAccent
                        Canvas(Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            drawCircle(Brush.radialGradient(listOf(cardBg, bgGradient.first())), r)
                            drawCircle(rim,r-2.dp.toPx(),style=Stroke(3.dp.toPx()))
                            drawCircle(goldAccent.copy(.6f),r-7.dp.toPx(),style=Stroke(1.dp.toPx()))
                            drawCircle(goldAccent.copy(.24f),r*.74f,style=Stroke(1.dp.toPx()))
                        }
                        Canvas(Modifier.fillMaxSize().rotate(if (hasSensor && reliable) dialRotation else 0f)) {
                            val r = size.minDimension / 2f
                            for (i in 0 until 120) {
                                val a = Math.toRadians(i * 3.0 - 90)
                                val unit = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat())
                                val major = i % 5 == 0
                                drawLine(goldAccent.copy(if (major) 1f else .55f),
                                    center + unit * (r * .90f), center + unit * (r * if (major) .79f else .85f),
                                    if (major) 2.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        if (hasSensor && reliable) {
                            Box(Modifier.fillMaxSize().rotate(needleRotation),contentAlignment = Alignment.Center) {
                                Image(painterResource(R.drawable.kaaba_icon), "اتجاه الكعبة",
                                    Modifier.align(Alignment.TopCenter).padding(top = 32.dp).size(30.dp)
                                        .rotate(-needleRotation).clip(CircleShape).border(1.dp, goldAccent, CircleShape),
                                    contentScale = ContentScale.Crop)
                                Canvas(Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2f
                                    val x = center.x
                                    val y = center.y
                                    for (side in listOf(-1f,1f)) {
                                        val facet = Path().apply {
                                            moveTo(x,y-r*.49f)
                                            lineTo(x+side*r*.102f,y+r*.17f)
                                            lineTo(x,y+r*.68f)
                                            close()
                                        }
                                        drawPath(facet,Brush.verticalGradient(if (side<0f)
                                            listOf(Color(0xFFFFF2AE),SoftGold,Color(0xFFA05D0A))
                                            else listOf(SoftGold,Color(0xFFAA6207),Color(0xFFFFDF87))))
                                    }
                                }
                            }
                        } else {
                            Icon(Icons.Default.Explore, null, tint = goldAccent, modifier = Modifier.size(54.dp))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                // Alignment Status Pill
                val statusText = when {
                    !hasSensor -> "لا يتوفر حساس بوصلة — اتجه نحو الزاوية ${qiblaBearing.roundToInt()}° من الشمال"
                    !reliable -> "انتظر ثبات القراءة، وأبعد الهاتف عن المعادن وعاير البوصلة"
                    isAligned -> "أنت باتجاه القبلة تقريبًا"
                    diffToQibla > 0 -> "استدر نحو اليمين (${abs(diffToQibla).roundToInt()}°)"
                    else -> "استدر نحو اليسار (${abs(diffToQibla).roundToInt()}°)"
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAligned && hasSensor) Color(0xFF135E3A) else cardBg,
                    border = BorderStroke(1.2.dp, if (isAligned && hasSensor) Color(0xFF5BE39D) else SoftGold.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isAligned && hasSensor) Icons.Default.CheckCircle else Icons.Default.Explore,
                            contentDescription = null,
                            tint = if (isAligned && hasSensor) Color(0xFF6EF5AE) else goldAccent,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = statusText,
                            color = if (isAligned && hasSensor) Color.White else primaryText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(cardBg).border(1.dp,goldAccent.copy(.55f),RoundedCornerShape(18.dp))
                    .padding(vertical=12.dp), horizontalArrangement=Arrangement.SpaceEvenly) {
                    Text("القبلة  ${qiblaBearing.roundToInt()}°", color=primaryText,fontWeight=FontWeight.Bold)
                    Text("│",color=goldAccent)
                    Text("$distanceKm كم",color=primaryText,fontWeight=FontWeight.Bold)
                }
                Text("ضع الهاتف أفقيًا بعيدًا عن المعادن",color=secondaryText, fontSize=13.sp)
                OutlinedButton(onClick={guidance=true},border=BorderStroke(1.dp,goldAccent),modifier=Modifier.fillMaxWidth(.82f)) {
                    Text("معايرة البوصلة")
                }

                if (hasSensor && reliable) Text("اتجاه الهاتف ${trueAzimuthDeg.roundToInt()}°  •  الانحراف المغناطيسي ${"%.1f".format(magneticDeclination)}°",
                    color=secondaryText,fontSize=12.sp)
            }
        }
    }
}
