package com.repwise.app.ml

import android.content.Context
import android.util.Log
import com.repwise.app.data.ProfileEntity
import com.repwise.app.engine.BaseLift
import com.repwise.app.engine.StartingEstimates
import com.repwise.app.engine.StartingWeights
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * On-device starting-weight model (assets/starting_weight.tflite, trained by ml/train_starting_weight.py
 * on OpenPowerlifting). Input [is_male, age, bodyweight_kg, experience 0/1/2] → squat/bench/deadlift max (kg).
 *
 * Returns null (→ the app asks you to pick first weights) when the model file is missing or the
 * profile lacks sex, age or bodyweight.
 */
class StartingWeightModel(context: Context) {

    private val interpreter: Interpreter? = try {
        Interpreter(load(context, "starting_weight.tflite"))
    } catch (e: Exception) {
        Log.i("Ironcue", "Starting-weight model not bundled: ${e.message}")
        null
    }

    val available: Boolean get() = interpreter != null

    fun estimate(p: ProfileEntity): StartingEstimates? {
        val model = interpreter ?: return null
        val sex = p.sex ?: return null
        val age = p.age ?: return null
        val bw = p.bodyweightKg ?: return null
        if (sex != "M" && sex != "F") return null
        val input = arrayOf(
            floatArrayOf(
                if (sex == "M") 1f else 0f,
                age.toFloat().coerceIn(16f, 75f),
                bw.toFloat().coerceIn(40f, 180f),
                StartingWeights.experienceIndex(p.experience),
            ),
        )
        val output = arrayOf(FloatArray(3))
        synchronized(model) { model.run(input, output) }
        val scale = StartingWeights.populationScale(p.experience)
        val kg = output[0]
        return StartingEstimates(
            mapOf(
                BaseLift.SQUAT to kg[0] * scale,
                BaseLift.BENCH to kg[1] * scale,
                BaseLift.DEADLIFT to kg[2] * scale,
            ),
        )
    }

    private fun load(context: Context, name: String): MappedByteBuffer {
        context.assets.openFd(name).use { fd ->
            FileInputStream(fd.fileDescriptor).use { stream ->
                return stream.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }
    }
}
