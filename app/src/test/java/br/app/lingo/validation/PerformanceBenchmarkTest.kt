package br.app.lingo.validation

import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.nutrition.QuickPortionStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PerformanceBenchmarkTest {

    private inline fun measureNanos(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return System.nanoTime() - start
    }

    private fun ms(nanos: Long): String = String.format(Locale.ROOT, "%.3f ms", nanos / 1_000_000.0)
    private fun us(nanos: Long): String = String.format(Locale.ROOT, "%.3f us", nanos / 1_000.0)

    @Test
    fun benchmarkCorePipelines() {
        // 1. Cold initialization timings (first touch in this JVM process)
        var lessonCount = 0
        var exerciseCount = 0
        val curriculumColdNs = measureNanos {
            lessonCount = learningLessons.size
            exerciseCount = exercisesById.size
            assertEquals(lessonCount, lessonsById.size)
        }
        assertTrue(lessonCount >= 150)
        assertTrue(exerciseCount >= 1800)

        var vocabCount = 0
        val vocabColdNs = measureNanos {
            vocabCount = MemoryVocabulary.entries.size
            assertEquals(vocabCount, MemoryVocabulary.byId.size)
        }
        assertTrue(vocabCount >= 700)

        var foodCount = 0
        var mealCount = 0
        val nutritionCatalogColdNs = measureNanos {
            foodCount = Catalog.foods.size
            mealCount = Catalog.meals.size
        }
        assertTrue(foodCount >= 50)
        assertTrue(mealCount >= 40)

        // 2. Warm curriculum lookup throughput
        val sampleLessonIds = learningLessons.take(30).map { it.id }
        val sampleExerciseIds = learningLessons.take(30).flatMap { it.exercises }.map { it.id }
        var lookupSink = 0
        repeat(500) {
            for (id in sampleLessonIds) if (lessonsById[id] != null) lookupSink++
            for (id in sampleExerciseIds) if (exercisesById[id] != null) lookupSink++
        }
        val lookupIterations = 5_000
        val lookupWarmNs = measureNanos {
            repeat(lookupIterations) {
                for (id in sampleLessonIds) if (lessonsById[id] != null) lookupSink++
                for (id in sampleExerciseIds) if (exercisesById[id] != null) lookupSink++
            }
        }
        assertTrue(lookupSink > 0)

        // 3. PedagogicalGrader.grade throughput
        val typeExercises = learningLessons
            .flatMap { it.exercises }
            .filter { it.kind == Kind.TYPE || it.kind == Kind.DICTATION || it.kind == Kind.CHOICE }
            .take(12)
        val graderCases = typeExercises.mapIndexed { idx, ex ->
            val input = when (idx % 4) {
                0 -> ex.solution()
                1 -> ex.solution().dropLast(1) + "x" // minor typo or near match
                2 -> "wrong answer completely"
                else -> ex.phrase.target.replace(" is ", " are ")
            }
            ex to input
        }
        var gradeSink = 0
        repeat(200) {
            for ((ex, ans) in graderCases) {
                if (PedagogicalGrader.grade(ex, ans).accepted) gradeSink++
            }
        }
        val graderIterations = 1_000
        val graderWarmNs = measureNanos {
            repeat(graderIterations) {
                for ((ex, ans) in graderCases) {
                    if (PedagogicalGrader.grade(ex, ans).accepted) gradeSink++
                }
            }
        }
        val totalGradeCalls = graderIterations * graderCases.size
        assertTrue(gradeSink > 0)

        // 4. MemoryVocabulary lookup throughput
        val sampleVocabIds = MemoryVocabulary.entries.take(50).map { it.id }
        val sampleConcepts = MemoryVocabulary.concepts("en").take(10)
        val sampleUnits = MemoryVocabulary.units("en").take(5)
        val sampleExForVocab = sampleExerciseIds.take(20)
        var vocabSink = 0
        repeat(200) {
            for (id in sampleVocabIds) if (MemoryVocabulary.byId[id] != null) vocabSink++
            for (c in sampleConcepts) vocabSink += MemoryVocabulary.byConcept("en", c).size
            for (u in sampleUnits) vocabSink += MemoryVocabulary.byUnit("en", u).size
            for (exId in sampleExForVocab) if (MemoryVocabulary.forExercise(exId) != null) vocabSink++
        }
        val vocabIterations = 1_000
        val vocabWarmNs = measureNanos {
            repeat(vocabIterations) {
                for (id in sampleVocabIds) if (MemoryVocabulary.byId[id] != null) vocabSink++
                for (c in sampleConcepts) vocabSink += MemoryVocabulary.byConcept("en", c).size
                for (u in sampleUnits) vocabSink += MemoryVocabulary.byUnit("en", u).size
                for (exId in sampleExForVocab) if (MemoryVocabulary.forExercise(exId) != null) vocabSink++
            }
        }
        assertTrue(vocabSink > 0)

        // 5. Nutrition search & totals / extendedTotals recalc throughput
        val foods = Catalog.foods
        val queries = listOf("", "feijao", "pão", "vitamina", "arroz integral", "xyz_none")
        var searchSink = 0
        repeat(200) {
            for (q in queries) searchSink += QuickPortionStore.searchFoods(foods, q).size
        }
        val searchIterations = 2_000
        val searchWarmNs = measureNanos {
            repeat(searchIterations) {
                for (q in queries) searchSink += QuickPortionStore.searchFoods(foods, q).size
            }
        }
        assertTrue(searchSink > 0)

        val dayIngredients = listOfNotNull(
            Catalog.options("breakfast").firstOrNull(),
            Catalog.options("lunch").firstOrNull(),
            Catalog.options("snack").firstOrNull(),
            Catalog.options("dinner").firstOrNull()
        ).flatMap { it.ingredients }
        assertTrue(dayIngredients.isNotEmpty())

        var totalsSink = 0.0
        repeat(200) {
            val t = Nutrition.totals(dayIngredients)
            val ext = Nutrition.extendedTotals(dayIngredients)
            totalsSink += (t[0].known ?: 0.0) + (ext.values.firstOrNull()?.known ?: 0.0)
        }
        val totalsIterations = 2_000
        val totalsWarmNs = measureNanos {
            repeat(totalsIterations) {
                val t = Nutrition.totals(dayIngredients)
                totalsSink += t[0].known ?: 0.0
            }
        }
        val extTotalsWarmNs = measureNanos {
            repeat(totalsIterations) {
                val ext = Nutrition.extendedTotals(dayIngredients)
                totalsSink += ext.values.firstOrNull()?.known ?: 0.0
            }
        }
        assertNotNull(totalsSink)
        assertTrue(totalsSink > 0.0)

        println("=== LINGO 1.2 JVM PERFORMANCE BENCHMARK ===")
        println("curriculum_cold_load ($lessonCount lessons, $exerciseCount exercises): ${ms(curriculumColdNs)}")
        println("memory_vocab_cold_load ($vocabCount entries): ${ms(vocabColdNs)}")
        println("nutrition_catalog_cold_load ($foodCount foods, $mealCount meals): ${ms(nutritionCatalogColdNs)}")
        println("curriculum_lookup_warm ($lookupIterations iters x ${sampleLessonIds.size + sampleExerciseIds.size} lookups): total=${ms(lookupWarmNs)}, per_iter=${us(lookupWarmNs / lookupIterations)}")
        println("pedagogical_grader_warm ($totalGradeCalls calls): total=${ms(graderWarmNs)}, per_call=${us(graderWarmNs / totalGradeCalls)}")
        println("memory_vocab_lookup_warm ($vocabIterations iters): total=${ms(vocabWarmNs)}, per_iter=${us(vocabWarmNs / vocabIterations)}")
        println("quick_search_foods_warm (${searchIterations * queries.size} searches): total=${ms(searchWarmNs)}, per_search=${us(searchWarmNs / (searchIterations * queries.size))}")
        println("nutrition_totals_warm ($totalsIterations calls, ${dayIngredients.size} ingredients): total=${ms(totalsWarmNs)}, per_call=${us(totalsWarmNs / totalsIterations)}")
        println("nutrition_extended_totals_warm ($totalsIterations calls, ${dayIngredients.size} ingredients): total=${ms(extTotalsWarmNs)}, per_call=${us(extTotalsWarmNs / totalsIterations)}")
    }
}
