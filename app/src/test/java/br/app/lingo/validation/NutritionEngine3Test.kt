package br.app.lingo.validation

import br.app.lingo.domain.nutrition.*
import br.app.lingo.feature.nutrition.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class NutritionEngine3Test {
    private val byId = Catalog.foods.associateBy(Food::id)
    private val tolerance = 1e-9

    @Test
    fun catalogAndHouseholdMeasuresPassValidatorWithZeroErrors() {
        val audit = NutritionCatalogValidator.audit(Catalog.foods, Catalog.meals, HouseholdMeasures.all)
        assertEquals(emptyList<NutritionFinding>(), audit.errors)
        assertEquals(50, Catalog.foods.size)
        assertEquals(42, Catalog.meals.size)
        assertTrue(HouseholdMeasures.all.size >= 140)

        assertThrows(IllegalArgumentException::class.java) {
            byId.getValue("T3").copy(
                extendedValues = mapOf(ExtendedNutrient.SODIUM to "invalid-token")
            )
        }
        val badMeasure = HouseholdMeasure(
            foodId = "MISSING-ID",
            preparation = "Cru",
            utensil = "Colher",
            unitLabel = "colher",
            gramsPerUnit = 10.0,
            sourceCitation = "Teste"
        )
        val badAudit = NutritionCatalogValidator.audit(Catalog.foods, Catalog.meals, listOf(badMeasure))
        assertTrue(badAudit.errors.any { it.item == "MISSING-ID" })
    }

    @Test
    fun ibgeHouseholdMeasuresAreFoodAndUtensilSpecificAndOmitUnverifiedFoods() {
        // Distinct weights for same utensil name across different foods
        assertEquals(90.0, requireNotNull(HouseholdMeasures.convert("T3", "colher de arroz", 2.0)), tolerance)
        assertEquals(25.0, requireNotNull(HouseholdMeasures.convert("T3", "colher de sopa", 1.0)), tolerance)
        assertEquals(140.0, requireNotNull(HouseholdMeasures.convert("T561", "concha média", 1.0)), tolerance)
        assertEquals(17.0, requireNotNull(HouseholdMeasures.convert("T561", "colher de sopa", 1.0)), tolerance)
        assertEquals(45.0, requireNotNull(HouseholdMeasures.convert("T461", "fatia média", 1.0)), tolerance)
        assertEquals(50.0, requireNotNull(HouseholdMeasures.convert("T53", "unidade", 1.0)), tolerance)
        assertEquals(70.0, requireNotNull(HouseholdMeasures.convert("U172796", "unidade", 1.0)), tolerance)
        assertEquals(75.0, requireNotNull(HouseholdMeasures.convert("T182", "unidade média", 1.0)), tolerance)
        assertEquals(150.0, requireNotNull(HouseholdMeasures.convert("T222", "unidade média", 1.0)), tolerance)
        assertEquals(180.0, requireNotNull(HouseholdMeasures.convert("T214", "unidade média", 1.0)), tolerance)
        assertEquals(170.0, requireNotNull(HouseholdMeasures.convert("T200", "unidade média", 1.0)), tolerance)
        assertEquals(12.0, requireNotNull(HouseholdMeasures.convert("T239", "unidade média", 1.0)), tolerance)
        assertEquals(140.0, requireNotNull(HouseholdMeasures.convert("T229", "unidade média", 1.0)), tolerance)
        assertEquals(8.0, requireNotNull(HouseholdMeasures.convert("T256", "unidade / bago", 1.0)), tolerance)
        assertEquals(240.0, requireNotNull(HouseholdMeasures.convert("U172217", "copo médio", 1.0)), tolerance)
        assertEquals(200.0, requireNotNull(HouseholdMeasures.convert("T475", "xícara de chá", 1.0)), tolerance)
        assertEquals(237.0, requireNotNull(HouseholdMeasures.convert("U173647", "copo (237 mL)", 1.0)), tolerance)
        assertEquals(135.0, requireNotNull(HouseholdMeasures.convert("T533", "fatia / pedaço médio", 1.0)), tolerance)
        assertEquals(15.0, requireNotNull(HouseholdMeasures.convert("T7", "colher de sopa", 1.0)), tolerance)
        assertEquals(45.0, requireNotNull(HouseholdMeasures.convert("T488", "unidade média", 1.0)), tolerance)
        assertEquals(8.0, requireNotNull(HouseholdMeasures.convert("T260", "colher de sopa", 1.0)), tolerance)
        assertEquals(32.0, requireNotNull(HouseholdMeasures.convert("T261", "colher de sopa", 1.0)), tolerance)
        assertEquals(30.0, requireNotNull(HouseholdMeasures.convert("T468", "colher de sopa", 1.0)), tolerance)
        assertEquals(24.0, requireNotNull(HouseholdMeasures.convert("T492", "colher de sopa", 1.0)), tolerance)
        assertEquals(140.0, requireNotNull(HouseholdMeasures.convert("T91", "unidade média", 1.0)), tolerance)
        assertEquals(5.0, requireNotNull(HouseholdMeasures.convert("T13", "unidade", 1.0)), tolerance)
        assertEquals(27.0, requireNotNull(HouseholdMeasures.convert("T524", "colher de sopa", 1.0)), tolerance)

        // Foods without verified household measures stay in g/mL
        assertTrue(HouseholdMeasures.forFood("U170554").isEmpty())
        assertTrue(HouseholdMeasures.forFood("TAPIOCA").isEmpty())
        assertTrue(HouseholdMeasures.forFood("COADO").isEmpty())
        assertTrue(HouseholdMeasures.forFood("GOMA-GUACIRA").isEmpty())
        assertNull(HouseholdMeasures.convert("U170554", "colher de sopa", 1.0))
    }

    @Test
    fun personalMeasureCalibrationIsSeparateFromOfficialTable() {
        val personal = PersonalMeasure(
            id = "pm-1",
            foodId = "T3",
            label = "Minha colher funda",
            unit = "colher funda",
            gramsPerUnit = 52.0,
            note = "Medida em balança doméstica"
        )
        assertEquals(104.0, personal.gramsFor(2.0), tolerance)
        // Official IBGE measure for T3 remains untouched
        assertEquals(45.0, requireNotNull(HouseholdMeasures.convert("T3", "colher de arroz", 1.0)), tolerance)
        assertThrows(IllegalArgumentException::class.java) {
            PersonalMeasure("pm-bad", "T3", "Zero", "unidade", 0.0)
        }
    }

    @Test
    fun extendedNutrientsComputeAllTenWithUnitsDistinguishingZeroTraceMissingAndNeverDerivingAddedSugars() {
        // Milk U172217 has Total Sugars (5.05 g) and Vitamin B12 (0.45 ug), Vitamin C = 0, Added Sugars = "?"
        val milk = byId.getValue("U172217")
        val milkTotals = Nutrition.extendedTotals(listOf(Ingredient(milk, 200.0)))
        assertEquals(86.0, requireNotNull(milkTotals.getValue(ExtendedNutrient.SODIUM).known), tolerance)
        assertEquals(10.1, requireNotNull(milkTotals.getValue(ExtendedNutrient.TOTAL_SUGARS).known), tolerance)
        assertNull(milkTotals.getValue(ExtendedNutrient.ADDED_SUGARS).known)
        assertTrue(milkTotals.getValue(ExtendedNutrient.ADDED_SUGARS).partial)
        assertEquals(0.0, requireNotNull(milkTotals.getValue(ExtendedNutrient.VITAMIN_C).known), tolerance)
        assertEquals(0.9, requireNotNull(milkTotals.getValue(ExtendedNutrient.VITAMIN_B12).known), tolerance)

        assertTrue(Nutrition.formatExtended(milkTotals.getValue(ExtendedNutrient.SODIUM), ExtendedNutrient.SODIUM).endsWith("mg"))
        assertTrue(Nutrition.formatExtended(milkTotals.getValue(ExtendedNutrient.TOTAL_SUGARS), ExtendedNutrient.TOTAL_SUGARS).endsWith("g"))
        assertTrue(Nutrition.formatExtended(milkTotals.getValue(ExtendedNutrient.VITAMIN_B12), ExtendedNutrient.VITAMIN_B12).endsWith("µg"))
        assertEquals("indisponível", Nutrition.formatExtended(milkTotals.getValue(ExtendedNutrient.ADDED_SUGARS), ExtendedNutrient.ADDED_SUGARS))

        // TACO Rice T3 has different provenance for Saturated Fat (AG) vs Minerals (CMV)
        val rice = byId.getValue("T3")
        assertTrue(rice.extendedProvenance.getValue(ExtendedNutrient.SATURATED_FAT).contains("Ácidos Graxos"))
        assertTrue(rice.extendedProvenance.getValue(ExtendedNutrient.SODIUM).contains("Composição Centesimal"))

        // Mixing numeric, Tr, NA, ~estimate, and ? preserves flags without turning ? into 0
        val synthA = Food(
            id = "SA", name = "A", category = "Teste", preparation = "Pronto",
            source = "Teste", code = "A", version = "1", url = "", referenceGrams = 100.0,
            values = listOf("100", "5", "10", "2", "1"),
            extendedValues = mapOf(
                ExtendedNutrient.SODIUM to "0",
                ExtendedNutrient.TOTAL_SUGARS to "Tr",
                ExtendedNutrient.ADDED_SUGARS to "?",
                ExtendedNutrient.SATURATED_FAT to "~1.5",
                ExtendedNutrient.CALCIUM to "NA",
                ExtendedNutrient.IRON to "1.2",
                ExtendedNutrient.POTASSIUM to "100",
                ExtendedNutrient.MAGNESIUM to "10",
                ExtendedNutrient.VITAMIN_C to "5",
                ExtendedNutrient.VITAMIN_B12 to "0.5"
            )
        )
        val synthB = synthA.copy(
            id = "SB",
            extendedValues = synthA.extendedValues + mapOf(
                ExtendedNutrient.SODIUM to "50",
                ExtendedNutrient.TOTAL_SUGARS to "4.0",
                ExtendedNutrient.IRON to "?"
            )
        )
        val mixed = Nutrition.extendedTotals(listOf(Ingredient(synthA, 100.0), Ingredient(synthB, 50.0)))
        assertEquals(25.0, requireNotNull(mixed.getValue(ExtendedNutrient.SODIUM).known), tolerance)
        assertFalse(mixed.getValue(ExtendedNutrient.SODIUM).partial)
        assertEquals(2.0, requireNotNull(mixed.getValue(ExtendedNutrient.TOTAL_SUGARS).known), tolerance)
        assertTrue(mixed.getValue(ExtendedNutrient.TOTAL_SUGARS).trace)
        assertNull(mixed.getValue(ExtendedNutrient.ADDED_SUGARS).known)
        assertTrue(mixed.getValue(ExtendedNutrient.ADDED_SUGARS).partial)
        assertTrue(mixed.getValue(ExtendedNutrient.SATURATED_FAT).estimated)
        assertEquals(2.25, requireNotNull(mixed.getValue(ExtendedNutrient.SATURATED_FAT).known), tolerance)
        assertTrue(mixed.getValue(ExtendedNutrient.CALCIUM).notApplicable)
        assertNull(mixed.getValue(ExtendedNutrient.CALCIUM).known)
        assertEquals("n/a", Nutrition.formatExtended(mixed.getValue(ExtendedNutrient.CALCIUM), ExtendedNutrient.CALCIUM))
        assertEquals(1.2, requireNotNull(mixed.getValue(ExtendedNutrient.IRON).known), tolerance)
        assertTrue(mixed.getValue(ExtendedNutrient.IRON).partial)
    }

    @Test
    fun totalAndAvailableCarbsRemainSeparateWhenExtendedNutrientsArePresent() {
        val gum = byId.getValue("GOMA-GUACIRA")
        val rice = byId.getValue("T3")
        val mix = listOf(Ingredient(gum, 50.0), Ingredient(rice, 100.0))
        val core = Nutrition.totals(mix)
        assertEquals(28.059849999999994, requireNotNull(core[2].known), 1e-6) // only T3 has total carbMethod
        assertTrue(core[2].partial)
        assertEquals(29.5, requireNotNull(Nutrition.availableCarbs(mix).known), tolerance)
        val ext = Nutrition.extendedTotals(mix)
        assertTrue(ext.getValue(ExtendedNutrient.SODIUM).partial)
        assertEquals(1.2006666666666665, requireNotNull(ext.getValue(ExtendedNutrient.SODIUM).known), 1e-6)
    }

    @Test
    fun foodComparisonSupportsPortionEnergyAndProteinEquivalenceWithNotice() {
        val rice = byId.getValue("T3")
        val oats = byId.getValue("T7")
        val water = byId.getValue("U173647")

        val byPortion = FoodComparison.compare(listOf(rice, oats), ComparisonBasis.ReferencePortion)
        assertEquals(FoodComparison.EQUIVALENCE_NOTICE, byPortion.notice)
        assertEquals(100.0, requireNotNull(byPortion.columns[0].grams), tolerance)
        assertTrue(byPortion.columns[0].badges.contains("?")) // TACO lacks sugars/B12

        val byKcal = FoodComparison.compare(listOf(rice, oats, water), ComparisonBasis.EnergyEquivalence(200.0))
        assertEquals(200.0, requireNotNull(byKcal.columns[0].macros[0].known), 1e-6)
        assertEquals(200.0, requireNotNull(byKcal.columns[1].macros[0].known), 1e-6)
        assertNull(byKcal.columns[2].grams) // Water has 0 kcal -> cannot scale to 200 kcal
        assertNotNull(byKcal.columns[2].unavailableReason)

        val chicken = byId.getValue("U171477")
        val tilapia = byId.getValue("U175177")
        val byProtein = FoodComparison.compare(listOf(chicken, tilapia), ComparisonBasis.ProteinEquivalence(20.0))
        assertEquals(20.0, requireNotNull(byProtein.columns[0].macros[1].known), 1e-6)
        assertEquals(20.0, requireNotNull(byProtein.columns[1].macros[1].known), 1e-6)
        assertTrue(requireNotNull(byProtein.columns[1].grams) > requireNotNull(byProtein.columns[0].grams))
    }

    @Test
    fun quickPortionHelpersAndCsvExportFormatAccurately() {
        assertEquals(160.0, QuickPortionStore.adjustMass(180.0, -20.0), tolerance)
        assertEquals(1.0, QuickPortionStore.adjustMass(5.0, -20.0, minGrams = 1.0), tolerance)

        val searched = QuickPortionStore.searchFoods(Catalog.foods, "feijao")
        assertTrue(searched.any { it.id == "T561" })
        val pao = QuickPortionStore.searchFoods(Catalog.foods, "pao de sal")
        assertTrue(pao.any { it.id == "T53" })

        val lunch = Catalog.meals.first { it.id == "AL00-AC01-PR01" }
        val day = HistoryDay(
            date = LocalDate.of(2026, 12, 4),
            meals = listOf(
                DayMeal(
                    category = "lunch",
                    planned = lunch,
                    customized = false,
                    consumed = lunch,
                    recordedAt = "2026-12-04T12:30:00-03:00",
                    savedTotals = Nutrition.totals(lunch.ingredients),
                    savedExtendedTotals = Nutrition.extendedTotals(lunch.ingredients)
                )
            ),
            complete = true
        )
        val csv = NutritionCsvExport.buildCsv(listOf(day))
        val lines = csv.trim().lines()
        assertEquals(3, lines.size) // header + planned + consumed
        assertTrue(lines[0].contains("sodio_mg"))
        assertTrue(lines[0].contains("acucares_adicionados_g"))
        assertTrue(lines[0].contains("vitamina_b12_ug"))
        assertTrue(lines[1].startsWith("2026-12-04,Almoço,planejado,"))
        assertTrue(lines[2].startsWith("2026-12-04,Almoço,consumido,"))
    }
}
