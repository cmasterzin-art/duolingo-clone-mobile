package br.app.lingo.domain.nutrition

/**
 * Extended nutritional dimensions supported by Nutrition Engine 3.0.
 *
 * Units are fixed per nutrient (`mg`, `g`, or `µg`) and never converted implicitly.
 * [ADDED_SUGARS] is stored independently and never derived automatically from [TOTAL_SUGARS].
 */
enum class ExtendedNutrient(
    val labelPt: String,
    val unit: String,
    val scale: Int,
    val highPriority: Boolean = false
) {
    SODIUM("Sódio", "mg", 1, highPriority = true),
    TOTAL_SUGARS("Açúcares totais", "g", 1, highPriority = true),
    ADDED_SUGARS("Açúcares adicionados", "g", 1, highPriority = true),
    SATURATED_FAT("Gorduras saturadas", "g", 1, highPriority = true),
    CALCIUM("Cálcio", "mg", 1),
    IRON("Ferro", "mg", 2),
    POTASSIUM("Potássio", "mg", 1),
    MAGNESIUM("Magnésio", "mg", 1),
    VITAMIN_C("Vitamina C", "mg", 1),
    VITAMIN_B12("Vitamina B12", "µg", 2);

    companion object {
        val highPriority: List<ExtendedNutrient> = entries.filter { it.highPriority }
        val complementary: List<ExtendedNutrient> = entries.filterNot { it.highPriority }
    }
}
