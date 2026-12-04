package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.domain.nutrition.*
import br.app.lingo.feature.nutrition.FoodMetadata
import br.app.lingo.feature.nutrition.FoodStore
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.RecipeBook
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class Nutrition11StoreTest {
    @Test fun persistsManualFoodAndRecipesWithoutRewritingConsumption() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "nutrition-11-test-" + UUID.randomUUID() + ".db"
        val date = LocalDate.of(2026, 1, 1)
        val id = "label-" + UUID.randomUUID()
        val recipeId = "recipe-" + UUID.randomUUID()
        val label = Food(
            id, "Alimento sintético", "Teste", "Pronto", "Rótulo sintético",
            "SYNTH", "1", "", 62.5, listOf("85", "?", "22.5", "0", "Tr"), carbMethod = "available"
        )
        val metadata = FoodMetadata("Marca sintética", 125.0, "ml", 0.5)
        val manifest = CustomRecipe(recipeId, "Refeição sintética", "lunch", "Misture", 100.0, 2,
            listOf(RecipeComponent("000000000001", Ingredient(label, 62.5))))
        try {
            LingoDb(context, name).use { helper ->
                val db = helper.writableDatabase
                val store = FoodStore(db)
                store.save(label, metadata, editing = false)
                store.favorite(label, true)
                val recipes = RecipeBook(db)
                recipes.save(manifest, editing = false)
                val meal = recipes.options("lunch").single()
                val diary = MealDiary(db)
                diary.choose(date, meal)
                diary.record(date, meal)
                val edit = label.copy(values = listOf("200", "?", "12", "0", "Tr"))
                store.save(edit, metadata.copy(favorite = true), editing = true)
                recipes.save(manifest.copy(components = listOf(RecipeComponent("000000000001", Ingredient(edit, 62.5)))),
                    editing = true)
            }
            LingoDb(context, name).use { helper ->
                val db = helper.writableDatabase
                val diary = MealDiary(db)
                val food = diary.foods().single { it.id == id }
                assertEquals("200", food.values[0])
                assertEquals(metadata.copy(favorite = true), FoodStore(db).metadata(food))
                assertEquals("200", RecipeBook(db).all().single().defaultMeal().ingredients.single().food.values[0])
                val consumed = diary.day(date).single { it.category == "lunch" }.consumed!!
                assertEquals("85", consumed.ingredients.single().food.values[0])
                assertEquals(85.0, Nutrition.totals(consumed.ingredients)[0].known!!, 1e-9)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
