package com.repwise.app.data

import android.content.Context
import com.repwise.app.engine.ProgramBlock
import com.repwise.app.engine.StrengthGoal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Small settings that don't need the database: the current program block, strength goals and Pro. */
class TrainingStore(context: Context) {
    private val prefs = context.getSharedPreferences("training", Context.MODE_PRIVATE)

    private val _block = MutableStateFlow(readBlock())
    val block: StateFlow<ProgramBlock?> = _block.asStateFlow()

    private val _goals = MutableStateFlow(readGoals())
    val goals: StateFlow<List<StrengthGoal>> = _goals.asStateFlow()

    private val _pro = MutableStateFlow(prefs.getBoolean("pro", false))
    /** RepWise Pro. Until store billing is connected this is a testing switch on the Pro screen. */
    val pro: StateFlow<Boolean> = _pro.asStateFlow()

    fun startBlock(weeks: Int, now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("block_start", now).putInt("block_weeks", weeks).apply()
        _block.value = ProgramBlock(now, weeks)
    }

    fun endBlock() {
        prefs.edit().remove("block_start").remove("block_weeks").apply()
        _block.value = null
    }

    fun addGoal(goal: StrengthGoal) {
        val list = _goals.value.filter { it.exerciseId != goal.exerciseId } + goal
        writeGoals(list)
    }

    fun removeGoal(exerciseId: Long) = writeGoals(_goals.value.filter { it.exerciseId != exerciseId })

    fun setPro(on: Boolean) {
        prefs.edit().putBoolean("pro", on).apply()
        _pro.value = on
    }

    /** Part of "Delete account and all data". */
    fun clear() {
        prefs.edit().clear().apply()
        _block.value = null
        _goals.value = emptyList()
        _pro.value = false
    }

    private fun readBlock(): ProgramBlock? {
        val start = prefs.getLong("block_start", -1)
        val weeks = prefs.getInt("block_weeks", 0)
        return if (start >= 0 && weeks in 4..8) ProgramBlock(start, weeks) else null
    }

    private fun readGoals(): List<StrengthGoal> = runCatching {
        val arr = JSONArray(prefs.getString("goals", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            StrengthGoal(o.getLong("exerciseId"), o.getDouble("targetKg"), o.getLong("deadline"), o.getLong("createdAt"))
        }
    }.getOrDefault(emptyList())

    private fun writeGoals(list: List<StrengthGoal>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("exerciseId", it.exerciseId).put("targetKg", it.targetKg)
                .put("deadline", it.deadline).put("createdAt", it.createdAt))
        }
        prefs.edit().putString("goals", arr.toString()).apply()
        _goals.value = list
    }
}
