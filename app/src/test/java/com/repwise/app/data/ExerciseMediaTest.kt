package com.repwise.app.data

import com.repwise.app.ui.exerciseClipName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every built-in exercise has our own video and small picture, dark and light. */
class ExerciseMediaTest {
    private val dir = listOf("src/main/assets/exercise", "app/src/main/assets/exercise").map(::File).first { it.isDirectory }

    @Test fun everyExerciseHasItsMedia() {
        val names = SeedExercises.all.map { exerciseClipName(it.name) }
        val wanted = names.flatMap { n -> listOf("d", "l").flatMap { listOf("${n}_$it.mp4", "${n}_$it.webp") } }.toSet()
        val have = dir.list().orEmpty().toSet()
        assertEquals(emptySet<String>(), wanted - have)
        assertEquals("nothing left over", emptySet<String>(), have - wanted)
        assertTrue(dir.listFiles().orEmpty().all { it.length() > 500 })
    }
}
