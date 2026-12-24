package com.clickwise.nutria

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.FitnessLocal
import com.google.android.gms.fitness.LocalRecordingClient
import com.google.android.gms.fitness.data.LocalDataType
import com.google.android.gms.fitness.data.LocalField
import com.google.android.gms.fitness.request.LocalDataReadRequest
import com.google.android.gms.tasks.Tasks
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

const val STEP_GOAL = 10_000

/** Calorías estimadas: 200 al llegar a [STEP_GOAL] pasos, sin contar el peso ni el ritmo. */
fun stepCalories(steps: Int): Int = steps * 200 / STEP_GOAL

sealed interface Steps {
    data object NeedsPermission : Steps
    data object Unavailable : Steps
    data class Count(val value: Int) : Steps
}

/** Pasos que Google Play guarda en el teléfono, también con la app cerrada. Las lecturas bloquean. */
class StepCounter(private val context: Context) {
    private val client by lazy { FitnessLocal.getLocalRecordingClient(context) }
    private var subscribed = false

    // Antes de Android 10 basta con declararlo en el manifiesto.
    private val allowed
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /** Los pasos del día en curso. Lanza [IOException] si no se pudieron leer. */
    fun today(now: LocalDateTime = LocalDateTime.now()): Steps {
        val services = GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(context, LocalRecordingClient.LOCAL_RECORDING_CLIENT_MIN_VERSION_CODE)
        if (services != ConnectionResult.SUCCESS) return Steps.Unavailable
        if (!allowed) return Steps.NeedsPermission
        return try {
            val count = try {
                read(now)
            } catch (e: ExecutionException) {
                if (subscribed) throw e
                0
            }
            // Renovar la suscripción puede descartar lo ya contado: solo se hace si hoy no hay nada que perder.
            if (count == 0 && !subscribed) {
                Tasks.await(client.subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA), 10, TimeUnit.SECONDS)
                subscribed = true
            }
            Steps.Count(count)
        } catch (e: ExecutionException) {
            throw IOException(e)
        } catch (e: TimeoutException) {
            throw IOException(e)
        }
    }

    private fun read(now: LocalDateTime): Int {
        val zone = ZoneId.systemDefault()
        val start = nextDayStart(now).minusDays(1).atZone(zone).toEpochSecond()
        val request = LocalDataReadRequest.Builder()
            .aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
            .bucketByTime(1, TimeUnit.DAYS)
            .setTimeRange(start, now.atZone(zone).toEpochSecond().coerceAtLeast(start + 1), TimeUnit.SECONDS)
            .build()
        return Tasks.await(client.readData(request), 10, TimeUnit.SECONDS).buckets
            .flatMap { it.dataSets }
            .flatMap { it.dataPoints }
            .sumOf { it.getValue(LocalField.FIELD_STEPS).asInt() }
    }
}
