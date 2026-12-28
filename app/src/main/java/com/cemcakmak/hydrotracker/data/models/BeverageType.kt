package com.cemcakmak.hydrotracker.data.models

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.cemcakmak.hydrotracker.R

/**
 * Preset beverages. Every one counts by volume: see assets/sources.md ("Bebidas") for the evidence.
 * "Hydrates" (the multiplier) is kept apart from "good everyday choice" (the description).
 */
enum class BeverageType(
    // NOTE: displayName/description are the STABLE English identity used for DB lookup
    // (fromDisplayName), legacy matching and sorting. They are NOT for UI display anymore —
    // use labelResId/descriptionResId with stringResource() in Compose.
    val displayName: String,
    val hydrationMultiplier: Double,
    @param:DrawableRes val iconRes: Int,
    @param:DrawableRes val iconResFilled: Int,
    val description: String,
    @param:StringRes val labelResId: Int,
    @param:StringRes val descriptionResId: Int
) {
    WATER(
        displayName = "Water",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.water,
        iconResFilled = R.drawable.water_filled,
        description = "The best choice all day long.",
        labelResId = R.string.beverage_water,
        descriptionResId = R.string.beverage_desc_water
    ),

    SPARKLING_WATER(
        displayName = "Sparkling Water",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.water,
        iconResFilled = R.drawable.water_filled,
        description = "Hydrates the same as still water.",
        labelResId = R.string.beverage_sparkling_water,
        descriptionResId = R.string.beverage_desc_sparkling_water
    ),

    COFFEE(
        displayName = "Coffee",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.coffee,
        iconResFilled = R.drawable.coffee_filled,
        description = "Hydrates; mind the caffeine if you have many cups.",
        labelResId = R.string.beverage_coffee,
        descriptionResId = R.string.beverage_desc_coffee
    ),

    TEA(
        displayName = "Tea",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.tea,
        iconResFilled = R.drawable.tea_filled,
        description = "Hydrates; black, green and mate tea contain caffeine.",
        labelResId = R.string.beverage_tea,
        descriptionResId = R.string.beverage_desc_tea
    ),

    SOFT_DRINK(
        displayName = "Soft Drink",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.soft_drink,
        iconResFilled = R.drawable.soft_drink_filled,
        description = "Hydrates, but has a lot of sugar; prefer water day to day.",
        labelResId = R.string.beverage_soft_drink,
        descriptionResId = R.string.beverage_desc_soft_drink
    ),

    ZERO_SOFT_DRINK(
        displayName = "Zero Soft Drink",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.soft_drink,
        iconResFilled = R.drawable.soft_drink_filled,
        description = "Hydrates without sugar, but water is still the best everyday choice.",
        labelResId = R.string.beverage_zero_soft_drink,
        descriptionResId = R.string.beverage_desc_zero_soft_drink
    ),

    ENERGY_DRINK(
        displayName = "Energy Drink",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.energy_drink,
        iconResFilled = R.drawable.energy_drink_filled,
        description = "Hydrates, but has caffeine and often sugar; go easy.",
        labelResId = R.string.beverage_energy_drink,
        descriptionResId = R.string.beverage_desc_energy_drink
    ),

    SPORTS_DRINK(
        displayName = "Sports Drink",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.sports_drink,
        iconResFilled = R.drawable.sports_drink_filled,
        description = "Hydrates; has sugar and salt, useful for long exercise.",
        labelResId = R.string.beverage_sports_drink,
        descriptionResId = R.string.beverage_desc_sports_drink
    ),

    ORAL_REHYDRATION_SOLUTION(
        displayName = "ORS",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.oral_rehydration_solution,
        iconResFilled = R.drawable.oral_rehydration_solution_filled,
        description = "Meant for diarrhoea, vomiting or medical advice.",
        labelResId = R.string.beverage_ors,
        descriptionResId = R.string.beverage_desc_ors
    ),

    MILK(
        displayName = "Milk",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.milk,
        iconResFilled = R.drawable.milk_filled,
        description = "Hydrates and is also food.",
        labelResId = R.string.beverage_milk,
        descriptionResId = R.string.beverage_desc_milk
    ),

    FRUIT_JUICE(
        displayName = "Fruit Juice",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.fruit_juice,
        iconResFilled = R.drawable.fruit_juice_filled,
        description = "Hydrates, but has a lot of sugar; whole fruit is better.",
        labelResId = R.string.beverage_fruit_juice,
        descriptionResId = R.string.beverage_desc_fruit_juice
    ),

    COCONUT_WATER(
        displayName = "Coconut Water",
        hydrationMultiplier = 1.0,
        iconRes = R.drawable.fruit_juice,
        iconResFilled = R.drawable.fruit_juice_filled,
        description = "Hydrates; in cartons, check for added sugar.",
        labelResId = R.string.beverage_coconut_water,
        descriptionResId = R.string.beverage_desc_coconut_water
    );

    companion object {
        /**
         * Get the default beverage type (Water)
         */
        fun getDefault(): BeverageType = WATER

        /**
         * Get all beverage types with Water first, then sorted by name
         */
        fun getAllSorted(): List<BeverageType> {
            val water = listOf(WATER)
            val others = entries.filter { it != WATER }.sortedBy { it.displayName }
            return water + others
        }

        /**
         * Find beverage type by display name (case-insensitive)
         */
        fun fromDisplayName(name: String): BeverageType? =
            entries.find { it.displayName.equals(name, ignoreCase = true) }

        /**
         * Get beverage type from string, defaulting to WATER if not found
         * First tries to match by enum name, then by display name
         */
        fun fromStringOrDefault(name: String?): BeverageType {
            if (name == null) return WATER

            // First try to find by enum name (for database compatibility)
            entries.find { it.name == name }?.let { return it }

            // Then try by display name (for UI compatibility)
            fromDisplayName(name)?.let { return it }

            // Handle legacy enum names for backwards compatibility
            return when (name) {
                "MILK_WHOLE", "MILK_SKIM" -> MILK
                "COFFEE_REGULAR", "COFFEE_DECAF" -> COFFEE
                "TEA_BLACK", "TEA_GREEN", "TEA_OOLONG", "TEA_HERBAL" -> TEA
                "SODA_COLA", "SODA_REGULAR", "SODA_CAFFEINE_FREE" -> SOFT_DRINK
                "SODA_DIET_COLA", "SODA_DIET", "SODA_ZERO" -> ZERO_SOFT_DRINK
                "JUICE_ORANGE", "JUICE_APPLE", "JUICE_FRUIT" -> FRUIT_JUICE
                else -> WATER
            }
        }
    }
}